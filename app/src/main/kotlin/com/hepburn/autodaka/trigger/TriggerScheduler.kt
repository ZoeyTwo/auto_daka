package com.hepburn.autodaka.trigger

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/**
 * 触发决策器。不依赖 Android，可在 JVM 单元测试中完整验证。
 *
 * 四个事件型触发源（进入/离开/连接/断开）一视同仁：条件成立后先登记为 pending，
 * 必须持续 [TriggerConfig.debounceSeconds] 秒才触发；期间条件恢复（回到围栏内、
 * WiFi 又连上）则取消，避免在边界来回走动、反复断连时反复触发。
 *
 * 固定时间触发由 [onFixedTime] 直接放行，不受时间窗口、冷却与去重限制。
 */
class TriggerScheduler(initial: TriggerConfig = TriggerConfig()) {

  private var config: TriggerConfig = initial
  private val pendingSince = mutableMapOf<TriggerSource, Instant>()
  private val lastTriggered = mutableMapOf<TriggerSource, Instant>()
  private var lastAnyTrigger: Instant? = null

  fun updateConfig(newConfig: TriggerConfig) {
    config = newConfig
  }

  /** 当前的防抖秒数，服务写记录时显示「需持续 N 秒」。 */
  val debounceSeconds: Long get() = config.debounceSeconds

  /** 某个来源的条件从什么时候开始成立；没在防抖期则为 null。 */
  fun pendingSince(source: TriggerSource): Instant? = pendingSince[source]

  /**
   * 条件成立（进入围栏 / 连上 WiFi / 离开围栏 / 断开 WiFi）。
   * 返回当前判定，通常是 DEBOUNCING。
   */
  fun onActive(source: TriggerSource, at: ZonedDateTime): Decision {
    val sourceConfig = config.of(source)
    if (!sourceConfig.enabled) {
      pendingSince.remove(source)
      return Decision.Skipped(source, Decision.SkipReason.DISABLED)
    }
    if (!sourceConfig.allows(at)) {
      pendingSince.remove(source)
      return Decision.Skipped(source, Decision.SkipReason.OUTSIDE_WINDOW)
    }
    // 已登记过就保留最早的起点（比如窗口复查时重复调用）
    pendingSince.putIfAbsent(source, at.toInstant())
    return Decision.Skipped(source, Decision.SkipReason.DEBOUNCING)
  }

  /**
   * 条件恢复（回到围栏内 / WiFi 重新连上）。
   * 若此前在防抖期内，则取消并返回 CANCELLED；没有待触发项时返回 null。
   */
  fun onInactive(source: TriggerSource, at: ZonedDateTime): Decision? {
    val had = pendingSince.remove(source) != null
    return if (had) Decision.Skipped(source, Decision.SkipReason.CANCELLED) else null
  }

  /** 周期性调用：把已满足防抖时长的条件转换成触发。 */
  fun tick(at: ZonedDateTime): Decision? {
    val now = at.toInstant()
    val due = pendingSince.entries
      .filter { (_, since) -> Duration.between(since, now).seconds >= config.debounceSeconds }
      .minByOrNull { it.value }
      ?: return null
    pendingSince.remove(due.key)
    val waitedSeconds = Duration.between(due.value, now).seconds
    val sourceConfig = config.of(due.key)
    if (!sourceConfig.enabled) return Decision.Skipped(due.key, Decision.SkipReason.DISABLED)
    if (!sourceConfig.allows(at)) {
      return Decision.Skipped(due.key, Decision.SkipReason.OUTSIDE_WINDOW)
    }
    return fire(due.key, at, waitedSeconds)
  }

  /**
   * 时间窗口开启时复查：窗口开始前已经满足条件的来源，补登记防抖起点。
   * 返回每个来源的判定，便于记录。
   */
  fun onWindowOpened(now: ZonedDateTime, activeSources: Collection<TriggerSource>): List<Decision> =
    activeSources.map { onActive(it, now) }

  /**
   * 固定时间到点：直接触发，跳过时间窗口、冷却与去重。
   * 调用方负责确认人在围栏内，并保证同一分钟只调用一次。
   */
  fun onFixedTime(at: ZonedDateTime): Decision {
    val now = at.toInstant()
    lastTriggered[TriggerSource.FIXED_TIME] = now
    lastAnyTrigger = now
    return Decision.Trigger(TriggerSource.FIXED_TIME)
  }

  /** 供记录页展示：某来源最近一次触发时间。 */
  fun lastTriggeredAt(source: TriggerSource): Instant? = lastTriggered[source]

  private fun fire(source: TriggerSource, at: ZonedDateTime, waitedSeconds: Long): Decision {
    val now = at.toInstant()
    lastTriggered[source]?.let { last ->
      val elapsed = Duration.between(last, now).seconds
      if (elapsed < config.cooldownSeconds) {
        val left = config.cooldownSeconds - elapsed
        return Decision.Skipped(source, Decision.SkipReason.COOLDOWN, "同一来源还要再过 $left 秒")
      }
    }
    lastAnyTrigger?.let { last ->
      val elapsed = Duration.between(last, now).seconds
      if (elapsed < config.dedupSeconds) {
        val left = config.dedupSeconds - elapsed
        return Decision.Skipped(source, Decision.SkipReason.DEDUP, "其他来源刚触发过，$left 秒后再试")
      }
    }
    lastTriggered[source] = now
    lastAnyTrigger = now
    return Decision.Trigger(source, waitedSeconds)
  }
}
