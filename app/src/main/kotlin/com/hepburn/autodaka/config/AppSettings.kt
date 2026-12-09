package com.hepburn.autodaka.config

import android.content.Context
import com.hepburn.autodaka.trigger.FixedTime
import com.hepburn.autodaka.trigger.RateLimitRule
import com.hepburn.autodaka.trigger.SourceConfig
import com.hepburn.autodaka.trigger.TimeWindow
import com.hepburn.autodaka.trigger.TriggerConfig
import com.hepburn.autodaka.trigger.TriggerSource
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.util.UUID

/** 应用级可调参数。 */
object AppSettings {

  private const val PREFS = "app_settings"

  private fun prefs(context: Context) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  fun debounceSeconds(context: Context): Long =
    prefs(context).getLong("debounce_seconds", DEFAULT_DEBOUNCE_SECONDS).coerceIn(0, 600)

  fun cooldownSeconds(context: Context): Long {
    val p = prefs(context)
    if (p.contains("cooldown_seconds")) {
      return p.getLong("cooldown_seconds", DEFAULT_COOLDOWN_SECONDS).coerceIn(0, 24 * 60 * 60)
    }
    val legacyMinutes = p.getLong("cooldown_minutes", 5)
    return (legacyMinutes * 60).coerceIn(0, 24 * 60 * 60)
  }

  fun dedupSeconds(context: Context): Long =
    prefs(context).getLong("dedup_seconds", 30).coerceIn(0, 24 * 60 * 60)

  fun dakaRetryCount(context: Context): Int =
    prefs(context).getInt("daka_retry_count", DEFAULT_DAKA_RETRY).coerceIn(0, 10)

  fun saveDakaRetryCount(context: Context, count: Int) {
    prefs(context).edit().putInt("daka_retry_count", count.coerceIn(0, 10)).apply()
  }

  const val DEFAULT_DAKA_RETRY = 3

  /**
   * 打卡次数限制：多个「每日时间段 + 次数上限」规则，可添加/编辑/删除/启停。
   * 时段内事件触发最多打卡 N 次；固定时间打卡不受限制。
   */
  private const val RATE_LIMIT_KEY = "rate_limits"

  fun rateLimits(context: Context): List<RateLimitRule> {
    val raw = prefs(context).getString(RATE_LIMIT_KEY, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        RateLimitRule(
          id = o.getString("id"),
          startMinute = o.getInt("startMinute"),
          endMinute = o.getInt("endMinute"),
          maxCount = o.getInt("maxCount"),
          enabled = o.optBoolean("enabled", true),
        )
      }
    }.getOrDefault(emptyList())
  }

  fun saveRateLimits(context: Context, list: List<RateLimitRule>) {
    val array = JSONArray()
    list.forEach { r ->
      array.put(
        JSONObject().apply {
          put("id", r.id)
          put("startMinute", r.startMinute)
          put("endMinute", r.endMinute)
          put("maxCount", r.maxCount)
          put("enabled", r.enabled)
        }
      )
    }
    prefs(context).edit().putString(RATE_LIMIT_KEY, array.toString()).apply()
  }

  /** 设置页「测试」的延迟秒数：留出按电源键熄屏/锁屏的时间，好验证点亮屏幕与解锁。 */
  fun testDelaySeconds(context: Context): Int =
    prefs(context).getInt("test_delay_seconds", DEFAULT_TEST_DELAY).coerceIn(0, 300)

  fun saveTestDelaySeconds(context: Context, seconds: Int) {
    prefs(context).edit().putInt("test_delay_seconds", seconds.coerceIn(0, 300)).apply()
  }

  const val DEFAULT_TEST_DELAY = 10

  /**
   * 固定时间打卡的范围：围栏向外扩展多少米（围栏内恒满足）。
   * 默认 3 公里——实际可打卡区域通常比围栏大，不必要求人站在围栏里。
   */
  fun fixedTimeExpandMeters(context: Context): Int =
    prefs(context).getInt("fixed_time_expand_meters", DEFAULT_FIXED_EXPAND_METERS)
      .coerceIn(0, 20_000)

  fun saveFixedTimeExpandMeters(context: Context, meters: Int) {
    prefs(context).edit()
      .putInt("fixed_time_expand_meters", meters.coerceIn(0, 20_000))
      .apply()
  }

  const val DEFAULT_FIXED_EXPAND_METERS = 3000

  fun saveTriggerParams(
    context: Context,
    debounceSeconds: Long,
    cooldownSeconds: Long,
    dedupSeconds: Long,
  ) {
    prefs(context).edit()
      .putLong("debounce_seconds", debounceSeconds)
      .putLong("cooldown_seconds", cooldownSeconds)
      .putLong("dedup_seconds", dedupSeconds)
      .remove("cooldown_minutes")
      .apply()
  }

  fun resetTriggerParams(context: Context) {
    prefs(context).edit()
      .putLong("debounce_seconds", DEFAULT_DEBOUNCE_SECONDS)
      .putLong("cooldown_seconds", DEFAULT_COOLDOWN_SECONDS)
      .putLong("dedup_seconds", DEFAULT_DEDUP_SECONDS)
      .remove("cooldown_minutes")
      .apply()
  }

  const val DEFAULT_DEBOUNCE_SECONDS = 30L
  const val DEFAULT_COOLDOWN_SECONDS = 300L
  const val DEFAULT_DEDUP_SECONDS = 30L

  data class WindowRule(
    val id: String,
    val startDay: DayOfWeek,
    val endDay: DayOfWeek,
    val startMinute: Int,
    val endMinute: Int,
  ) {
    fun days(): Set<DayOfWeek> {
      val start = startDay.value
      val end = endDay.value
      val values = (1..7).map { DayOfWeek.of(it) }
      return if (start <= end) {
        values.filter { it.value in start..end }.toSet()
      } else {
        values.filter { it.value >= start || it.value <= end }.toSet()
      }
    }

    fun label(): String {
      fun d(day: DayOfWeek) = when (day) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
      }
      return "${d(startDay)}至${d(endDay)} ${minuteToHm(startMinute)}–${minuteToHm(endMinute)}"
    }
  }

  private fun defaultRules(): List<WindowRule> = emptyList()

  fun windows(context: Context): List<WindowRule> {
    val raw = prefs(context).getString("windows", null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        WindowRule(
          id = o.getString("id"),
          startDay = DayOfWeek.of(o.getInt("startDay")),
          endDay = DayOfWeek.of(o.getInt("endDay")),
          startMinute = o.getInt("startMinute"),
          endMinute = o.getInt("endMinute"),
        )
      }
    }.getOrDefault(emptyList())
  }

  /**
   * 当前启用（参与“并集”）的时间窗口 id。
   * 多选题：可以同时启用多条；空集合表示不限制（全天生效）。
   */
  fun enabledWindowIds(context: Context): Set<String> {
    val p = prefs(context)
    val raw = p.getString("enabled_windows", null)
    if (raw != null) {
      return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { array.getString(it) }.toSet()
      }.getOrDefault(emptySet())
    }
    // 旧版单选迁移：原来的 active_window 视为唯一启用项；从未设置过则启用第一条
    val legacy = p.getString("active_window", null)
    return if (!legacy.isNullOrBlank()) setOf(legacy)
    else setOfNotNull(windows(context).firstOrNull()?.id)
  }

  fun saveWindowRules(context: Context, rules: List<WindowRule>, enabledIds: Set<String>) {
    val array = JSONArray()
    rules.forEach { r ->
      array.put(
        JSONObject().apply {
          put("id", r.id)
          put("startDay", r.startDay.value)
          put("endDay", r.endDay.value)
          put("startMinute", r.startMinute)
          put("endMinute", r.endMinute)
        }
      )
    }
    val enabled = enabledIds.filter { id -> rules.any { it.id == id } }
    val enabledArray = JSONArray().apply { enabled.forEach { put(it) } }
    prefs(context).edit()
      .putString("windows", array.toString())
      .putString("enabled_windows", enabledArray.toString())
      .putString("active_window", enabled.firstOrNull() ?: "")
      .apply()
  }

  private const val FIXED_KEY = "fixed_times"

  fun fixedTimes(context: Context): List<FixedTime> {
    val raw = prefs(context).getString(FIXED_KEY, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        val days = o.optJSONArray("days")?.let { arr ->
          (0 until arr.length()).map { DayOfWeek.of(arr.getInt(it)) }.toSet()
        } ?: DayOfWeek.values().toSet()
        FixedTime(
          id = o.getString("id"),
          minuteOfDay = o.getInt("minute"),
          days = days,
          enabled = o.optBoolean("enabled", true),
        )
      }
    }.getOrDefault(emptyList())
  }

  fun saveFixedTimes(context: Context, list: List<FixedTime>) {
    val array = JSONArray()
    list.forEach { f ->
      array.put(
        JSONObject().apply {
          put("id", f.id)
          put("minute", f.minuteOfDay)
          put("days", JSONArray().apply { f.days.sortedBy { it.value }.forEach { put(it.value) } })
          put("enabled", f.enabled)
        }
      )
    }
    prefs(context).edit().putString(FIXED_KEY, array.toString()).apply()
  }

  fun newWindowRule(
    startDay: DayOfWeek = DayOfWeek.MONDAY,
    endDay: DayOfWeek = DayOfWeek.FRIDAY,
    startMinute: Int = 0,
    endMinute: Int = 24 * 60 - 1,
  ): WindowRule = WindowRule(UUID.randomUUID().toString(), startDay, endDay, startMinute, endMinute)

  fun triggerConfig(context: Context): TriggerConfig {
    val enabledIds = enabledWindowIds(context)
    val enabledRules = windows(context).filter { it.id in enabledIds }
    // 多个窗口取并集；一条都没启用时视为不限制
    val timeWindows = if (enabledRules.isEmpty()) listOf(TimeWindow.always())
    else enabledRules.map { TimeWindow(it.days(), it.startMinute, it.endMinute) }
    return TriggerConfig(
      sources = TriggerSource.values().associateWith { SourceConfig(true, timeWindows) },
      debounceSeconds = debounceSeconds(context),
      cooldownSeconds = cooldownSeconds(context),
      dedupSeconds = dedupSeconds(context),
      fixedTimes = fixedTimes(context),
      dakaRetryCount = dakaRetryCount(context),
      rateLimits = rateLimits(context),
    )
  }

  data class LaunchTarget(
    val action: String,
    val packageName: String,
    val className: String,
    val target: Int,
    val src: Int,
    val uri: String,
  )

  fun launchTarget(context: Context): LaunchTarget {
    val p = prefs(context)
    return LaunchTarget(
      action = p.getString("launch_action", DEFAULT_ACTION) ?: DEFAULT_ACTION,
      packageName = p.getString("launch_package", DEFAULT_PACKAGE) ?: DEFAULT_PACKAGE,
      className = p.getString("launch_class", DEFAULT_CLASS) ?: DEFAULT_CLASS,
      target = p.getInt("launch_target", 103),
      src = p.getInt("launch_src", 202),
      uri = p.getString("launch_uri", DEFAULT_URI) ?: DEFAULT_URI,
    )
  }

  fun saveLaunchTarget(context: Context, t: LaunchTarget) {
    prefs(context).edit()
      .putString("launch_action", t.action)
      .putString("launch_package", t.packageName)
      .putString("launch_class", t.className)
      .putInt("launch_target", t.target)
      .putInt("launch_src", t.src)
      .putString("launch_uri", t.uri)
      .apply()
  }

  fun resetLaunchTarget(context: Context) {
    prefs(context).edit()
      .remove("launch_action")
      .remove("launch_package")
      .remove("launch_class")
      .remove("launch_target")
      .remove("launch_src")
      .remove("launch_uri")
      .apply()
  }

  fun minuteToHm(minute: Int): String =
    String.format(java.util.Locale.CHINA, "%02d:%02d", minute / 60, minute % 60)

  fun hmToMinute(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
  }

  const val DEFAULT_ACTION = "android.intent.action.VIEW"
  const val DEFAULT_PACKAGE = "com.huawei.works"
  const val DEFAULT_CLASS = "huawei.w3.ui.welcome.W3SplashScreenActivity"
  const val DEFAULT_URI = "ui://welink.attendance/mainActivity?from=shortcut"
}