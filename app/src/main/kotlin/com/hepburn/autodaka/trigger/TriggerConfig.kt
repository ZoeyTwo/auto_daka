package com.hepburn.autodaka.trigger

import java.time.DayOfWeek
import java.time.ZonedDateTime

/**
 * 触发源。
 *
 * 前四个由事件驱动（进入/离开、连接/断开），[FIXED_TIME] 由时钟驱动：
 * 到点且人在围栏内就打一次，不受时间窗口与冷却/去重限制。
 */
enum class TriggerSource {
  GEOFENCE_ENTER,
  GEOFENCE_EXIT,
  WIFI_CONNECT,
  WIFI_DISCONNECT,
  FIXED_TIME,

  /** 设置页「测试」手动触发：不经过防抖/冷却/窗口，只用于验证整条链路。 */
  TEST,
}

/** 允许触发的时间窗口。跨零点的窗口（start > end）也能正确判断。 */
data class TimeWindow(
  val days: Set<DayOfWeek>,
  val startMinute: Int,
  val endMinute: Int,
) {
  fun contains(now: ZonedDateTime): Boolean {
    if (now.dayOfWeek !in days) return false
    val minute = now.hour * 60 + now.minute
    return if (startMinute <= endMinute) {
      minute in startMinute..endMinute
    } else {
      minute >= startMinute || minute <= endMinute
    }
  }

  companion object {
    fun always(): TimeWindow = TimeWindow(DayOfWeek.values().toSet(), 0, 24 * 60 - 1)
  }
}

/** 某个触发源的配置。多个时间窗口取并集：命中任意一个即可触发。 */
data class SourceConfig(
  val enabled: Boolean = true,
  val windows: List<TimeWindow> = emptyList(),
) {
  fun allows(at: ZonedDateTime): Boolean =
    windows.isEmpty() || windows.any { it.contains(at) }
}

/**
 * 固定时间打卡：到点且人在围栏内就打卡。
 * [days] 默认每天；[minuteOfDay] 为 0..1439。
 */
data class FixedTime(
  val id: String,
  val minuteOfDay: Int,
  val days: Set<DayOfWeek> = DayOfWeek.values().toSet(),
  val enabled: Boolean = true,
) {
  fun matches(at: ZonedDateTime): Boolean =
    enabled && at.dayOfWeek in days && at.hour * 60 + at.minute == minuteOfDay

  fun timeText(): String =
    String.format(java.util.Locale.CHINA, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)
}

data class TriggerConfig(
  val sources: Map<TriggerSource, SourceConfig> =
    TriggerSource.values().associateWith { SourceConfig() },
  /** 进入/连接/离开/断开都需要持续多少秒才触发（防抖）。 */
  val debounceSeconds: Long = 30,
  /** 同一触发源触发后的冷却时间（秒）。 */
  val cooldownSeconds: Long = 300,
  /** 任意来源触发后，短时间内的其它来源不再重复触发（秒）。 */
  val dedupSeconds: Long = 30,
  /** 固定时间打卡规则。 */
  val fixedTimes: List<FixedTime> = emptyList(),
  /** 打开打卡页后，检测到未完成时的最大重试次数。 */
  val dakaRetryCount: Int = 3,
  /**
   * 打卡次数限制：每个规则是一个「每日时间段 + 次数上限」，时段内事件触发
   * （进出围栏、WiFi 连断）最多真实打开打卡页 N 次。
   * 上下楼导致 WiFi 反复断连时，防抖/冷却/去重都拦不住一天几十次，
   * 这道限制保证时段内只打开 N 次。固定时间打卡不受限制。
   */
  val rateLimits: List<RateLimitRule> = emptyList(),
) {
  fun of(source: TriggerSource): SourceConfig = sources[source] ?: SourceConfig()
}

/**
 * 一条打卡次数限制：每天 [startMinute]..[endMinute] 时间段内最多触发 [maxCount] 次。
 * 与固定时间一样按天生效，跨零点的时段（start > end）也能正确判断。
 */
data class RateLimitRule(
  val id: String,
  val startMinute: Int,
  val endMinute: Int,
  val maxCount: Int,
  val enabled: Boolean = true,
) {
  /** 当前时刻是否落在这条限制的时段内（支持跨零点）。 */
  fun contains(at: ZonedDateTime): Boolean {
    val minute = at.hour * 60 + at.minute
    return if (startMinute <= endMinute) {
      minute in startMinute..endMinute
    } else {
      minute >= startMinute || minute <= endMinute
    }
  }

  fun timeText(): String =
    String.format(java.util.Locale.CHINA, "%02d:%02d–%02d:%02d",
      startMinute / 60, startMinute % 60, endMinute / 60, endMinute % 60)
}
