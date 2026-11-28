package com.hepburn.autodaka.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.MainActivity
import com.hepburn.autodaka.R
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.geofence.Geofence
import com.hepburn.autodaka.geofence.GeofenceEvaluator
import com.hepburn.autodaka.geofence.GeofenceStore
import com.hepburn.autodaka.location.LocationTiers
import com.hepburn.autodaka.location.LocationTracker
import com.hepburn.autodaka.trigger.Decision
import com.hepburn.autodaka.trigger.TriggerExecutor
import com.hepburn.autodaka.trigger.describe
import com.hepburn.autodaka.trigger.TriggerScheduler
import com.hepburn.autodaka.trigger.TriggerSource
import com.hepburn.autodaka.wifi.WifiEvent
import com.hepburn.autodaka.wifi.WifiMonitor
import com.hepburn.autodaka.wifi.WifiSettings

/**
 * 常驻前台服务：承载 WiFi 监听（后续还有定位/围栏），避免进程被 MIUI 冻结。
 */
class AutodakaForegroundService : Service() {

  private lateinit var monitor: WifiMonitor
  private lateinit var wifiSettings: WifiSettings
  private lateinit var geofenceStore: GeofenceStore
  private val geofenceEvaluator = GeofenceEvaluator()
  private var locationTracker: LocationTracker? = null
  private val scheduler = TriggerScheduler()
  private val executor by lazy { TriggerExecutor(this) }
  private val logs by lazy { com.hepburn.autodaka.log.TriggerLogStore(this) }
  private val handler = android.os.Handler(android.os.Looper.getMainLooper())
  private val resumeRunnable = Runnable { resumeMonitoring() }
  private var lastLocation: Pair<Double, Double>? = null
  private var lastLocationAt = 0L
  private var lastFixedMinuteKey: String? = null
  /** 是否处于固定时间前 10 分钟的定位预热窗口。 */
  private var prewarmActive = false
  private var testWakeLock: PowerManager.WakeLock? = null
  private var testDelaySeconds = 0
  /** 条件成立时的说明（哪扇围栏 / 哪个 WiFi），防抖到点真正触发时一起写进记录。 */
  private val pendingNotes = mutableMapOf<TriggerSource, String>()
  private val testRunnable = Runnable {
    runCatching { testWakeLock?.takeIf { it.isHeld }?.release() }
    testWakeLock = null
    Log.i(TAG, "test trigger executing")
    val waited = testDelaySeconds
    executor.execute(
      TriggerSource.TEST,
      if (waited > 0) "手动测试 · 延迟参数 $waited 秒已到，开始执行"
      else "手动测试 · 延迟参数 0 秒，立即执行",
    )
    updateNotification("正在监听围栏与 WiFi")
  }
  private val tickRunnable = object : Runnable {
    override fun run() {
      val decision = scheduler.tick(java.time.ZonedDateTime.now())
      if (decision is Decision.Trigger) {
        val waited = decision.waitedSeconds
        val note = pendingNotes.remove(decision.source)
        val detail = listOfNotNull(
          note,
          "条件已持续 $waited 秒（防抖 ${scheduler.debounceSeconds} 秒）",
        ).joinToString(" · ")
        Log.i(TAG, "debounce trigger source=${decision.source} waited=${waited}s")
        executor.execute(decision.source, detail)
      } else if (decision is Decision.Skipped &&
        decision.reason != Decision.SkipReason.DEBOUNCING
      ) {
        pendingNotes.remove(decision.source)
        logSkipped(decision)
      }
      checkFixedTimes()
      handler.postDelayed(this, 1000)
    }
  }

  override fun onCreate() {
    super.onCreate()
    createChannel()
    startAsForeground()
    wifiSettings = WifiSettings(this)
    geofenceStore = GeofenceStore(this)
    monitor = WifiMonitor(this) { event -> handle(event) }
    locationTracker = LocationTracker(
      context = this,
      onLocation = { lat, lng, accuracy -> handleLocation(lat, lng, accuracy) },
      onError = { code, message -> Log.w(TAG, "location error code=$code msg=$message") },
    )
    if (pauseUntil() > System.currentTimeMillis()) {
      scheduleResume(pauseUntil() - System.currentTimeMillis())
      updateNotification("已暂停，将于 ${formatTime(pauseUntil())} 恢复")
    } else {
      startMonitoring()
    }
    Log.i(TAG, "service created")
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE -> pauseForOneHour()
      ACTION_RELOAD_CONFIG -> {
        scheduler.updateConfig(AppSettings.triggerConfig(this))
        prewarmActive = inFixedTimePrewarm(java.time.ZonedDateTime.now())
        refreshLocationTracking()
        Log.i(TAG, "scheduler config reloaded, prewarm=$prewarmActive")
      }
      ACTION_TEST_TRIGGER -> {
        val delay = AppSettings.testDelaySeconds(this)
        Log.i(TAG, "test trigger requested, delay=${delay}s")
        scheduleTestTrigger(delay)
      }
    }
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    handler.removeCallbacks(resumeRunnable)
    handler.removeCallbacks(testRunnable)
    runCatching { testWakeLock?.takeIf { it.isHeld }?.release() }
    testWakeLock = null
    stopMonitoring()
    Log.i(TAG, "service destroyed")
    super.onDestroy()
  }

  private fun startMonitoring() {
    scheduler.updateConfig(AppSettings.triggerConfig(this))
    monitor.start()
    prewarmActive = inFixedTimePrewarm(java.time.ZonedDateTime.now())
    refreshLocationTracking()
    handler.removeCallbacks(tickRunnable)
    handler.postDelayed(tickRunnable, 1000)
  }

  private fun stopMonitoring() {
    handler.removeCallbacks(tickRunnable)
    monitor.stop()
    locationTracker?.stop()
  }

  private fun handleLocation(lat: Double, lng: Double, accuracy: Float) {
    Log.i(TAG, "location lat=$lat lng=$lng acc=$accuracy")
    lastLocation = lat to lng
    lastLocationAt = System.currentTimeMillis()
    val enabledFences = geofenceStore.load().filter { it.enabled }
    if (enabledFences.isEmpty()) {
      // 没有启用围栏：围栏事件、固定时间都用不上，没必要继续定位
      refreshLocationTracking(enabledFences)
      return
    }
    val now = java.time.ZonedDateTime.now()
    val events = geofenceEvaluator.update(enabledFences, lat, lng)
    events.entered.forEach {
      Log.i(TAG, "geofence entered id=${it.id} name=${it.name}")
      // 进入：进入源条件成立；同时“离开”的条件被打破（防抖期内回到围栏则取消）
      handleActive(
        TriggerSource.GEOFENCE_ENTER,
        "进入围栏「${it.name}」（定位精度 ±${accuracy.toInt()} 米）",
      )
      handleCancellation(
        scheduler.onInactive(TriggerSource.GEOFENCE_EXIT, now),
        "已回到围栏「${it.name}」内",
      )
    }
    events.exited.forEach {
      Log.i(TAG, "geofence exited id=${it.id} name=${it.name}")
      val distance = it.distanceToBoundaryMeters(lat, lng).toInt()
      handleActive(
        TriggerSource.GEOFENCE_EXIT,
        "离开围栏「${it.name}」，距边界约 $distance 米（定位精度 ±${accuracy.toInt()} 米）",
      )
      handleCancellation(
        scheduler.onInactive(TriggerSource.GEOFENCE_ENTER, now),
        "已进入围栏「${it.name}」",
      )
    }
    // 位置变了，可能跨了功耗档位（近/中/远/围栏内）
    refreshLocationTracking(enabledFences)
  }

  /**
   * 按「到最近围栏边界的距离」选择定位档位：
   * 远距 60s 低功耗（关 WiFi 扫描）、中距 30s 低功耗、近距 10s 高精度、
   * 围栏内 60s 低功耗；固定时间前 10 分钟切到 10s 高精度。
   * 没有启用的围栏时直接停掉定位。
   */
  private fun refreshLocationTracking(
    enabledFences: List<Geofence> = geofenceStore.load().filter { it.enabled },
  ) {
    val tracker = locationTracker ?: return
    if (enabledFences.isEmpty()) {
      if (tracker.profile != null) {
        Log.i(TAG, "no enabled fence, stop location")
        tracker.stop()
      }
      return
    }
    if (ContextCompat.checkSelfPermission(
        this, Manifest.permission.ACCESS_FINE_LOCATION
      ) != PackageManager.PERMISSION_GRANTED
    ) return
    if (pauseUntil() > System.currentTimeMillis()) return

    val loc = lastLocation
    val fresh = loc != null && System.currentTimeMillis() - lastLocationAt <= LOCATION_TIER_FRESH_MS
    val target = if (!fresh) {
      if (prewarmActive) LocationTiers.PREWARM else LocationTiers.UNKNOWN
    } else {
      val inside = enabledFences.any { it.contains(loc!!.first, loc.second) }
      val distance = enabledFences.minOf { it.distanceToBoundaryMeters(loc.first, loc.second) }
      LocationTiers.forDistance(distance, inside, prewarm = prewarmActive)
    }
    if (tracker.profile == null) tracker.start(target) else tracker.applyProfile(target)
  }

  /**
   * 条件成立（进入/离开围栏、连上/断开 WiFi）：登记防抖，并在「记录」里留下一条
   * 说明是什么事件、要持续多少秒。之后每秒的 tick 不重复记录。
   */
  private fun handleActive(source: TriggerSource, note: String) {
    val already = scheduler.pendingSince(source) != null
    val decision = scheduler.onActive(source, java.time.ZonedDateTime.now())
    when (decision) {
      is Decision.Trigger -> executor.execute(source, note)
      is Decision.Skipped -> when (decision.reason) {
        Decision.SkipReason.DEBOUNCING -> if (!already) {
          pendingNotes[source] = note
          logs.add(
            source.name, "触发", "条件成立",
            "$note · 需持续 ${scheduler.debounceSeconds} 秒才触发",
          )
        }
        else -> {
          pendingNotes.remove(source)
          logSkipped(decision, note)
        }
      }
    }
  }

  private fun handleCancellation(decision: Decision?, note: String = "") {
    if (decision is Decision.Skipped) {
      pendingNotes.remove(decision.source)
      logSkipped(decision, note)
    }
  }

  private fun logSkipped(decision: Decision.Skipped, note: String = "") {
    val detail = listOf(note, decision.describe()).filter { it.isNotBlank() }.joinToString(" · ")
    logs.add(decision.source.name, "触发", "未执行", detail)
  }

  // ---------- 固定时间打卡 ----------

  /**
   * 每分钟最多检查一次。到点且人在「围栏 + 外扩范围」内就触发，不受时间窗口/冷却/去重限制。
   * 同时维护固定时间前 10 分钟的定位预热状态（预热时切到 10 秒高精度）。
   */
  private fun checkFixedTimes() {
    val now = java.time.ZonedDateTime.now()
    val prewarm = inFixedTimePrewarm(now)
    if (prewarm != prewarmActive) {
      prewarmActive = prewarm
      Log.i(TAG, "fixed time prewarm=$prewarm")
      refreshLocationTracking()
    }
    val minuteKey = "%04d%02d%02d%02d%02d".format(
      now.year, now.monthValue, now.dayOfMonth, now.hour, now.minute
    )
    if (minuteKey == lastFixedMinuteKey) return
    lastFixedMinuteKey = minuteKey
    val due = AppSettings.fixedTimes(this)
      .filter { it.matches(now) }
      .distinctBy { it.minuteOfDay }
    due.forEach { checkFixedTime(it) }
  }

  private fun checkFixedTime(ft: com.hepburn.autodaka.trigger.FixedTime) {
    val label = "固定时间 ${ft.timeText()}"
    // 没有启用的围栏时，固定时间一定打不了，不用浪费一次定位
    if (geofenceStore.load().none { it.enabled }) {
      logs.add("FIXED_TIME", label, "未执行", "没有启用的围栏")
      return
    }
    val age = System.currentTimeMillis() - lastLocationAt
    val known = lastLocation
    if (known != null && age <= LOCATION_FRESH_MS) {
      evaluateFixedTime(label, known.first, known.second)
      return
    }
    // 没有新鲜定位时补一次单次定位，避免用几分钟前的位置误判
    logs.add(
      "FIXED_TIME", label, "定位",
      "最近一次定位已过去 ${age / 1000} 秒，先补一次定位再判断是否在范围内",
    )
    com.hepburn.autodaka.location.OneShotLocation.request(
      this,
      onResult = { lat, lng ->
        lastLocation = lat to lng
        lastLocationAt = System.currentTimeMillis()
        handler.post {
          refreshLocationTracking()
          evaluateFixedTime(label, lat, lng)
        }
      },
      onFail = { reason ->
        handler.post { logs.add("FIXED_TIME", label, "未执行", "定位失败：$reason") }
      },
    )
  }

  /** 固定时间前 [PREWARM_MINUTES] 分钟内（严格早于到点分钟，支持跨零点）。 */
  private fun inFixedTimePrewarm(now: java.time.ZonedDateTime): Boolean {
    val minute = now.hour * 60 + now.minute
    return AppSettings.fixedTimes(this).any { ft ->
      if (!ft.enabled || now.dayOfWeek !in ft.days) return@any false
      val diff = ((ft.minuteOfDay - minute) % 1440 + 1440) % 1440
      diff in 1..PREWARM_MINUTES
    }
  }

  private fun evaluateFixedTime(label: String, lat: Double, lng: Double) {
    val fences = geofenceStore.load().filter { it.enabled }
    if (fences.isEmpty()) {
      logs.add("FIXED_TIME", label, "未执行", "没有启用的围栏")
      return
    }
    // 范围是「围栏向外扩展 N 米」，不要求站在围栏里面
    val expand = AppSettings.fixedTimeExpandMeters(this)
    val nearest = fences.minOf { it.distanceToBoundaryMeters(lat, lng) }
    if (nearest > expand) {
      logs.add(
        "FIXED_TIME", label, "未执行",
        "不在打卡范围：距围栏边界 ${nearest.toInt()} 米，外扩范围 $expand 米",
      )
      return
    }
    // 近期已经成功打过卡就不再重复打（避免到公司触发 + 固定时间又打一次）
    val lastSuccess = logs.lastDakaSuccessAt()
    if (lastSuccess != null && System.currentTimeMillis() - lastSuccess <= FIXED_TIME_DEDUPE_MS) {
      logs.add("FIXED_TIME", label, "未执行", "10 分钟内已成功打卡，跳过")
      return
    }
    val decision = scheduler.onFixedTime(java.time.ZonedDateTime.now())
    if (decision is Decision.Trigger) {
      val ageSec = (System.currentTimeMillis() - lastLocationAt).coerceAtLeast(0) / 1000
      Log.i(TAG, "fixed time trigger $label")
      executor.execute(
        TriggerSource.FIXED_TIME,
        "$label · 距围栏边界 ${nearest.toInt()} 米（外扩 $expand 米）· 定位 ${ageSec} 秒前",
      )
    }
  }

  /**
   * 手动测试可以延迟 N 秒执行：留出时间按电源键熄屏/锁屏，
   * 这样才有机会验证「点亮屏幕 → 解锁 → 打卡」这一段。
   * 延迟期间持一个带超时的 partial wake lock，熄屏后计时也不会被冻结。
   */
  private fun scheduleTestTrigger(delaySeconds: Int) {
    handler.removeCallbacks(testRunnable)
    val delay = delaySeconds.coerceIn(0, 300)
    testDelaySeconds = delay
    if (delay == 0) {
      testRunnable.run()
      return
    }
    runCatching {
      val power = getSystemService(PowerManager::class.java)
      testWakeLock?.takeIf { it.isHeld }?.release()
      testWakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autodaka:test-delay")
        .apply { acquire(delay * 1000L + 60_000L) }
    }.onFailure { Log.w(TAG, "test delay wake lock failed", it) }
    logs.add(
      "TEST", "测试触发", "等待中",
      "延迟参数 $delay 秒，到点后自动点亮屏幕并打开 welink（期间熄屏也不会被推迟）",
    )
    updateNotification("测试将在 $delay 秒后执行，现在可以熄屏")
    handler.postDelayed(testRunnable, delay * 1000L)
  }

  private fun pauseForOneHour() {
    val until = System.currentTimeMillis() + 60 * 60 * 1000
    prefs().edit().putLong(KEY_PAUSE_UNTIL, until).apply()
    stopMonitoring()
    scheduleResume(60 * 60 * 1000)
    updateNotification("已暂停，将于 ${formatTime(until)} 恢复")
    Log.i(TAG, "paused until $until")
  }

  private fun resumeMonitoring() {
    prefs().edit().putLong(KEY_PAUSE_UNTIL, 0).apply()
    startMonitoring()
    updateNotification("正在监听围栏与 WiFi")
    Log.i(TAG, "resumed")
  }

  private fun scheduleResume(delayMs: Long) {
    handler.removeCallbacks(resumeRunnable)
    handler.postDelayed(resumeRunnable, delayMs)
  }

  private fun pauseUntil(): Long = prefs().getLong(KEY_PAUSE_UNTIL, 0)

  private fun prefs() = getSharedPreferences("service_state", MODE_PRIVATE)

  private fun formatTime(millis: Long): String {
    val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA)
    return fmt.format(java.util.Date(millis))
  }

  private fun updateNotification(text: String) {
    getSystemService(NotificationManager::class.java)
      .notify(NOTIFICATION_ID, buildNotification(text))
  }

  private fun handle(event: WifiEvent) {
    val ssid = when (event) {
      is WifiEvent.Connected -> event.ssid
      is WifiEvent.Disconnected -> event.ssid
    }
    val isTarget = ssid in wifiSettings.targets()
    val trigger = when (event) {
      is WifiEvent.Connected -> ssid in wifiSettings.onConnectSet()
      is WifiEvent.Disconnected -> ssid in wifiSettings.onDisconnectSet()
    }
    val kind = if (event is WifiEvent.Connected) "connected" else "disconnected"
    Log.i(TAG, "wifi $kind ssid=$ssid target=$isTarget trigger=$trigger")
    // 非目标 WiFi 与本应用无关；是目标 WiFi 时，即使对应触发开关关闭，
    // 也要取消另一边尚未满足防抖的待触发项（连接↔断开互为“条件恢复”）。
    if (!isTarget) return
    val now = java.time.ZonedDateTime.now()
    when (event) {
      is WifiEvent.Connected -> {
        handleCancellation(
          scheduler.onInactive(TriggerSource.WIFI_DISCONNECT, now),
          "WiFi「$ssid」已连上",
        )
        if (trigger) {
          handleActive(TriggerSource.WIFI_CONNECT, "连上 WiFi「$ssid」")
        } else {
          logs.add(
            TriggerSource.WIFI_CONNECT.name, "触发", "未执行",
            "WiFi「$ssid」已连上，但这个 WiFi 的「连接时触发」未开启",
          )
        }
      }
      is WifiEvent.Disconnected -> {
        handleCancellation(
          scheduler.onInactive(TriggerSource.WIFI_CONNECT, now),
          "WiFi「$ssid」已断开",
        )
        if (trigger) {
          handleActive(TriggerSource.WIFI_DISCONNECT, "断开 WiFi「$ssid」")
        } else {
          logs.add(
            TriggerSource.WIFI_DISCONNECT.name, "触发", "未执行",
            "WiFi「$ssid」已断开，但这个 WiFi 的「断开时触发」未开启",
          )
        }
      }
    }
  }

  private fun startAsForeground() {
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val locationGranted = ContextCompat.checkSelfPermission(
        this, Manifest.permission.ACCESS_FINE_LOCATION
      ) == PackageManager.PERMISSION_GRANTED
      val type = if (locationGranted) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
      } else {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      }
      startForeground(NOTIFICATION_ID, notification, type)
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun createChannel() {
    val manager = getSystemService(NotificationManager::class.java)
    val channel = NotificationChannel(
      CHANNEL_ID, "运行状态", NotificationManager.IMPORTANCE_LOW
    ).apply { description = "全勤后台监听状态" }
    manager.createNotificationChannel(channel)
  }

  private fun buildNotification(text: String = "正在监听围栏与 WiFi"): Notification {
    val contentIntent = PendingIntent.getActivity(
      this, 0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val pauseIntent = PendingIntent.getService(
      this, 1,
      Intent(this, AutodakaForegroundService::class.java).setAction(ACTION_PAUSE),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    return Notification.Builder(this, CHANNEL_ID)
      .setContentTitle("全勤正在运行")
      .setContentText(text)
      .setSmallIcon(R.drawable.ic_notification)
      .setOngoing(true)
      .setContentIntent(contentIntent)
      .addAction(
        Notification.Action.Builder(
          android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_recent_history),
          "暂停 1 小时",
          pauseIntent
        ).build()
      )
      .build()
  }

  companion object {
    private const val TAG = "AutodakaService"
    private const val CHANNEL_ID = "autodaka_service"
    private const val NOTIFICATION_ID = 1
    private const val ACTION_PAUSE = "com.hepburn.autodaka.action.PAUSE"
    private const val KEY_PAUSE_UNTIL = "pause_until"
    const val ACTION_TEST_TRIGGER = "com.hepburn.autodaka.action.TEST_TRIGGER"
    const val ACTION_RELOAD_CONFIG = "com.hepburn.autodaka.action.RELOAD_CONFIG"
    private const val LOCATION_FRESH_MS = 90_000L
    /** 最近一次定位多久内算“知道自己在哪”，用来选功耗档位。 */
    private const val LOCATION_TIER_FRESH_MS = 5 * 60_000L
    /** 固定时间前多少分钟开始定位预热。 */
    private const val PREWARM_MINUTES = 10
    /** 固定时间与“近期成功打卡”的去重窗口。 */
    private const val FIXED_TIME_DEDUPE_MS = 10 * 60_000L
  }
}