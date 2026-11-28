package com.hepburn.autodaka.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.log.TriggerLogStore
import com.hepburn.autodaka.unlock.UnlockCoordinator
import com.hepburn.autodaka.unlock.UnlockTrampolineActivity

/**
 * 解锁用的无障碍服务：
 * 1. 在 UnlockCoordinator 被武装后，读取锁屏数字键盘并点击 PIN；
 * 2. 打开 welink 打卡页后，盯着页面中央的打卡状态并补点/重试（[DakaWatch]）。
 */
class AutodakaAccessibilityService : AccessibilityService() {

  private val handler = Handler(Looper.getMainLooper())
  private var typing = false
  private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

  @Volatile
  private var dakaWatch: DakaWatch? = null

  override fun onServiceConnected() {
    super.onServiceConnected()
    serviceInfo = serviceInfo.also { info ->
      info.flags = info.flags or
        AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
        AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
    }
    instance = this
    Log.i(TAG, "connected")
    handler.post(poll)
  }

  override fun onDestroy() {
    dakaWatch?.stop("无障碍服务已断开")
    dakaWatch = null
    if (instance === this) instance = null
    handler.removeCallbacksAndMessages(null)
    super.onDestroy()
  }

  /** 由无障碍服务自己启动跳板页——MIUI 对无障碍服务启动的锁屏 Activity 更宽容。 */
  fun startUnlockTrampoline() {
    runCatching {
      startActivity(
        android.content.Intent(this, UnlockTrampolineActivity::class.java)
          .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      Log.i(TAG, "trampoline started from a11y")
    }.onFailure { Log.w(TAG, "trampoline start failed", it) }
  }

  /** 打卡页打开后开始盯状态。重复调用会由新的 watch 接管旧的。 */
  fun beginDakaWatch(source: String) {
    handler.post {
      dakaWatch?.stop("被新的触发接管")
      val watch = DakaWatch(source)
      dakaWatch = watch
      watch.start()
    }
  }

  private val poll = object : Runnable {
    override fun run() {
      if (UnlockCoordinator.isArmed() && !typing) {
        runCatching { checkAndUnlock() }.onFailure {
          Log.e(TAG, "unlock failed", it)
        }
      }
      handler.postDelayed(this, 800)
    }
  }

  private fun checkAndUnlock() {
    if (!keyguard.isKeyguardLocked) {
      Log.i(TAG, "already unlocked")
      UnlockCoordinator.finish(true)
      return
    }
    // 跳板页可能遮挡 keyguard，rootInActiveWindow 不一定是 bouncer；
    // 遍历所有可交互窗口，取包含数字键的那一个。
    val roots = buildList {
      rootInActiveWindow?.let { add(it) }
      windows?.forEach { w -> w.root?.let { add(it) } }
    }
    val keys = roots
      .map { collectKeys(it) }
      .maxByOrNull { it.size }
      ?: emptyMap()
    val digits = keys.filterKeys { it.length == 1 && it[0].isDigit() }
    if (digits.size < 10) {
      val dump = windows?.mapIndexed { i, w ->
        "win[$i] type=${w.type} active=${w.isActive} root=${w.root?.packageName} nodes=${w.root?.let { countNodes(it) }}"
      }
      Log.i(TAG, "keypad not ready: digits=${digits.size} windows=${windows?.size} $dump")
      return
    }
    val pin = UnlockCoordinator.pinOrNull() ?: return
    typing = true
    Log.i(TAG, "typing pin, digits=${pin.length}")
    var delay = 0L
    pin.forEach { ch ->
      val node = digits[ch.toString()]
      handler.postDelayed({
        if (!typing) return@postDelayed
        // 用户可能在这期间自己用 PIN/人脸/指纹解锁了：立即停止输入，交给执行器直接跳转
        if (!keyguard.isKeyguardLocked) {
          Log.i(TAG, "unlocked by user while typing, abort pin entry")
          typing = false
          UnlockCoordinator.finish(true)
          return@postDelayed
        }
        val ok = node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        Log.i(TAG, "click '$ch' = $ok")
      }, delay)
      delay += 450
    }
    handler.postDelayed({
      if (!typing) return@postDelayed
      typing = false
      val unlocked = !keyguard.isKeyguardLocked
      Log.i(TAG, "after pin: unlocked=$unlocked")
      UnlockCoordinator.finish(unlocked)
    }, delay + 1500)
  }

  private fun collectKeys(root: AccessibilityNodeInfo): Map<String, AccessibilityNodeInfo> {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    val out = mutableMapOf<String, AccessibilityNodeInfo>()
    var visited = 0
    while (queue.isNotEmpty() && visited < 800) {
      val node = queue.removeFirst()
      visited++
      val desc = node.contentDescription?.toString() ?: ""
      val cls = node.className?.toString() ?: ""
      if (desc.matches(Regex("[0-9]"))) out.putIfAbsent(desc, node)
      else if (cls.contains("PasswordTextView") || desc.contains("PIN")) {
        out.putIfAbsent("PIN", node)
      }
      for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
      if (out.size >= 12) break
    }
    return out
  }

  private fun countNodes(root: AccessibilityNodeInfo): Int {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var count = 0
    while (queue.isNotEmpty() && count < 2000) {
      val node = queue.removeFirst()
      count++
      for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
    }
    return count
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      event.packageName?.toString()?.let { pkg ->
        lastForegroundPackage = pkg
        lastWindowAt = System.currentTimeMillis()
      }
    }
  }

  override fun onInterrupt() = Unit

  // ---------------- 打卡页状态监视 ----------------

  private enum class DakaState { IDLE, RUNNING, FAILED, SUCCESS }

  private class DakaScan(
    val welinkRootPresent: Boolean,
    val state: DakaState?,
    val node: AccessibilityNodeInfo?,
  )

  /**
   * 盯住 welink 打卡页：
   * - 显示「点击打卡」→ 点它；
   * - 「正在打卡」持续 2 秒 → 认为卡住了，再点一次；
   * - 「重新打卡」→ 再点一次；
   * - 出现完成标识，或点击后打卡按钮消失 → 视为成功；
   * - welink 不在前台（用户接管）或超过 3 分钟 → 放弃；
   * - 重试次数超过用户设置 → 记录失败并发通知。
   */
  private inner class DakaWatch(private val source: String) {

    private val logs = TriggerLogStore(this@AutodakaAccessibilityService)
    private val startedAt = System.currentTimeMillis()
    private val maxRetries = AppSettings.dakaRetryCount(this@AutodakaAccessibilityService)

    private var active = true
    private var clickCount = 0
    private var retryCount = 0
    private var lastClickAt = 0L
    private var runningSince = 0L
    private var noActionSince = 0L
    private var welinkAwaySince = 0L

    private val tick = object : Runnable {
      override fun run() {
        if (!active) return
        try {
          step()
        } catch (e: Exception) {
          Log.e(TAG, "daka watch error", e)
        }
        if (active) handler.postDelayed(this, WATCH_INTERVAL_MS)
      }
    }

    fun start() {
      logs.add(source, "打卡", "开始", "等待打卡页状态")
      handler.post(tick)
    }

    fun stop(detail: String) {
      finish("放弃", detail)
    }

    private fun step() {
      val now = System.currentTimeMillis()
      if (now - startedAt > WATCH_TIMEOUT_MS) {
        finish("失败", "超过 3 分钟仍未确认打卡成功")
        return
      }

      if (lastForegroundPackage != appPackage()) {
        if (welinkAwaySince == 0L) welinkAwaySince = now
        // 还没点过：可能是 welink 正在冷启动，多等一会儿
        val grace = if (clickCount == 0) START_GRACE_MS else AWAY_GRACE_MS
        if (now - welinkAwaySince >= grace) {
          finish("放弃", "welink 已不在前台，用户接管")
          return
        }
      } else {
        welinkAwaySince = 0L
      }

      val scan = scanDaka()
      if (!scan.welinkRootPresent) return

      when (scan.state) {
        DakaState.FAILED -> {
          noActionSince = 0L
          runningSince = 0L
          if (now - lastClickAt >= CLICK_INTERVAL_MS) click(scan.node, "显示「重新打卡」")
        }

        DakaState.RUNNING -> {
          noActionSince = 0L
          if (runningSince == 0L) runningSince = now
          if (now - runningSince >= RUNNING_STUCK_MS && now - lastClickAt >= CLICK_INTERVAL_MS) {
            click(scan.node, "「正在打卡」超过 2 秒")
          }
        }

        DakaState.IDLE -> {
          noActionSince = 0L
          runningSince = 0L
          if (now - lastClickAt >= CLICK_INTERVAL_MS) {
            click(scan.node, if (clickCount == 0) "点击打卡" else "仍显示「点击打卡」")
          }
        }

        DakaState.SUCCESS -> {
          finish("成功", "检测到打卡完成标识")
          return
        }

        null -> {
          // 点了以后按钮消失，且持续一段时间没有任何打卡状态 —— 多半已成功（中央变成时钟）
          if (clickCount > 0) {
            if (noActionSince == 0L) noActionSince = now
            if (now - noActionSince >= DISAPPEARED_SUCCESS_MS) {
              finish("成功", "打卡按钮已消失（推测已完成）")
              return
            }
          }
        }
      }
    }

    private fun click(node: AccessibilityNodeInfo?, why: String) {
      if (node == null) return
      if (clickCount > 0) {
        if (retryCount >= maxRetries) {
          finish("失败", "已重新点击 $retryCount 次仍未成功")
          return
        }
        retryCount++
      }
      clickCount++
      lastClickAt = System.currentTimeMillis()
      runningSince = 0L
      noActionSince = 0L
      val ok = clickNode(node)
      val suffix = if (retryCount > 0) "，重试 $retryCount/$maxRetries" else ""
      logs.add(source, "打卡", "点击", "$why（第 $clickCount 次$suffix）")
      Log.i(TAG, "daka click #$clickCount ok=$ok why=$why retry=$retryCount/$maxRetries")
    }

    private fun finish(result: String, detail: String) {
      if (!active) return
      active = false
      handler.removeCallbacks(tick)
      logs.add(source, "打卡", result, detail)
      Log.i(TAG, "daka watch finish: result=$result detail=$detail")
      if (result == "失败") {
        com.hepburn.autodaka.launch.Notifier.postDakaNotConfirmed(
          this@AutodakaAccessibilityService, detail
        )
      }
      if (dakaWatch === this) dakaWatch = null
    }
  }

  /** welink 的包名可配置（升级换入口时用户可改）。 */
  private fun appPackage(): String = AppSettings.launchTarget(this).packageName

  private fun scanDaka(): DakaScan {
    val pkg = appPackage()
    val roots = buildList {
      rootInActiveWindow?.takeIf { it.packageName?.toString() == pkg }?.let { add(it) }
      windows?.forEach { w ->
        w.root?.takeIf { it.packageName?.toString() == pkg }?.let { add(it) }
      }
    }
    if (roots.isEmpty()) return DakaScan(welinkRootPresent = false, state = null, node = null)

    var idle: AccessibilityNodeInfo? = null
    var running: AccessibilityNodeInfo? = null
    var failed: AccessibilityNodeInfo? = null
    var success: AccessibilityNodeInfo? = null

    for (root in roots) {
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)
      var visited = 0
      while (queue.isNotEmpty() && visited < 900) {
        val node = queue.removeFirst()
        visited++
        // 点击节点时用文本节点本身；先记录可点击祖先
        val label = (node.text?.toString() ?: node.contentDescription?.toString() ?: "")
          .replace(" ", "")
          .replace(" ", "")
        if (label.contains("重新打卡")) {
          failed = failed ?: node
        } else if (label.contains("正在打卡")) {
          running = running ?: node
        } else if (label.contains("点击打卡")) {
          idle = idle ?: node
        } else if (label.contains("打卡成功") || label.contains("已打卡")) {
          success = success ?: node
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
      }
    }

    val state = when {
      failed != null -> DakaState.FAILED
      running != null -> DakaState.RUNNING
      idle != null -> DakaState.IDLE
      success != null -> DakaState.SUCCESS
      else -> null
    }
    val node = when (state) {
      DakaState.FAILED -> failed
      DakaState.RUNNING -> running
      DakaState.IDLE -> idle
      DakaState.SUCCESS -> success
      null -> null
    }
    return DakaScan(welinkRootPresent = true, state = state, node = node)
  }

  /** 先点自己，再沿父链找可点击节点；都失败则在节点中心做一次手势点击。 */
  private fun clickNode(node: AccessibilityNodeInfo): Boolean {
    var current: AccessibilityNodeInfo? = node
    repeat(6) {
      val n = current ?: return@repeat
      if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
      current = n.parent
    }
    if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
    val rect = Rect()
    node.getBoundsInScreen(rect)
    if (rect.width() <= 0 || rect.height() <= 0) return false
    val path = Path().apply { moveTo(rect.exactCenterX(), rect.exactCenterY()) }
    val gesture = GestureDescription.Builder()
      .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
      .build()
    return dispatchGesture(gesture, null, null)
  }

  companion object {
    private const val TAG = "AutodakaA11y"

    private const val WATCH_INTERVAL_MS = 1_000L
    private const val CLICK_INTERVAL_MS = 1_500L
    private const val RUNNING_STUCK_MS = 2_000L
    private const val AWAY_GRACE_MS = 3_000L
    private const val START_GRACE_MS = 15_000L
    private const val DISAPPEARED_SUCCESS_MS = 5_000L
    private const val WATCH_TIMEOUT_MS = 180_000L

    @Volatile
    var instance: AutodakaAccessibilityService? = null

    @Volatile
    var lastForegroundPackage: String? = null

    @Volatile
    var lastWindowAt: Long = 0L
  }
}
