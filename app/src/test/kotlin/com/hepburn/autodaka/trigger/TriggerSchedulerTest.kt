package com.hepburn.autodaka.trigger

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerSchedulerTest {

  private val zone = ZoneId.of("Asia/Shanghai")
  private val monday = LocalDate.of(2026, 11, 23)

  private fun at(hour: Int, minute: Int = 0, second: Int = 0): ZonedDateTime =
    monday.atTime(LocalTime.of(hour, minute, second)).atZone(zone)

  private val window = TimeWindow(setOf(DayOfWeek.MONDAY), 8 * 60, 9 * 60)

  private fun config(
    debounce: Long = 30,
    cooldownSeconds: Long = 300,
    dedupSeconds: Long = 60,
    windows: List<TimeWindow> = listOf(window),
  ) = TriggerConfig(
    sources = TriggerSource.values().associateWith { SourceConfig(true, windows) },
    debounceSeconds = debounce,
    cooldownSeconds = cooldownSeconds,
    dedupSeconds = dedupSeconds,
  )

  /** 只比较「触发了哪个来源」：等待秒数取决于调用时机，不参与相等判断。 */
  private fun assertTrigger(source: TriggerSource, decision: Decision?) {
    assertTrue("期望触发 $source，实际 $decision", decision is Decision.Trigger)
    assertEquals(source, (decision as Decision.Trigger).source)
  }

  /** 只比较跳过原因：note 里是给人看的参数说明。 */
  private fun assertSkipped(reason: Decision.SkipReason, decision: Decision?) {
    assertTrue("期望未执行 $reason，实际 $decision", decision is Decision.Skipped)
    assertEquals(reason, (decision as Decision.Skipped).reason)
  }

  @Test
  fun `窗口外不触发`() {
    val scheduler = TriggerScheduler(config())
    val decision = scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(7, 59))
    assertTrue(decision is Decision.Skipped)
    assertEquals(Decision.SkipReason.OUTSIDE_WINDOW, (decision as Decision.Skipped).reason)
    assertNull(scheduler.tick(at(8, 10)))
  }

  @Test
  fun `防抖期间不触发_满 30 秒后触发`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertNull(scheduler.tick(at(8, 0, 20)))
    val decision = scheduler.tick(at(8, 0, 31))
    assertTrigger(TriggerSource.WIFI_CONNECT, decision)
  }

  @Test
  fun `防抖期内条件恢复则取消`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(8, 0))
    val cancelled = scheduler.onInactive(TriggerSource.GEOFENCE_ENTER, at(8, 0, 10))
    assertSkipped(Decision.SkipReason.CANCELLED, cancelled)
    assertNull(scheduler.tick(at(8, 0, 40)))
  }

  @Test
  fun `离开围栏同样需要满足防抖`() {
    val scheduler = TriggerScheduler(config())
    val decision = scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(8, 30))
    assertSkipped(Decision.SkipReason.DEBOUNCING, decision)
    assertNull(scheduler.tick(at(8, 30, 20)))
    assertTrigger(TriggerSource.GEOFENCE_EXIT, scheduler.tick(at(8, 30, 31)))
  }

  @Test
  fun `离开后很快又回来则不触发`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(8, 30))
    assertSkipped(
      Decision.SkipReason.CANCELLED,
      scheduler.onInactive(TriggerSource.GEOFENCE_EXIT, at(8, 30, 10)),
    )
    assertNull(scheduler.tick(at(8, 31)))
  }

  @Test
  fun `断开 WiFi 同样需要满足防抖`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_DISCONNECT, at(8, 0))
    assertNull(scheduler.tick(at(8, 0, 25)))
    assertTrigger(TriggerSource.WIFI_DISCONNECT, scheduler.tick(at(8, 0, 31)))
  }

  @Test
  fun `同一来源冷却期内不重复触发`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(8, 0, 31)))

    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 2))
    val decision = scheduler.tick(at(8, 2, 31))
    assertSkipped(Decision.SkipReason.COOLDOWN, decision)
  }

  @Test
  fun `不同来源在去重窗口内不重复触发`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(8, 0, 31)))

    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(8, 0, 40))
    val decision = scheduler.tick(at(8, 1, 11))
    assertSkipped(Decision.SkipReason.DEDUP, decision)
  }

  @Test
  fun `窗口开启时对已满足条件补触发`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onWindowOpened(at(8, 0), listOf(TriggerSource.GEOFENCE_ENTER, TriggerSource.WIFI_CONNECT))
    val decision = scheduler.tick(at(8, 0, 35))
    assertTrue(decision is Decision.Trigger)
  }

  @Test
  fun `关闭的来源不触发`() {
    val cfg = config().copy(
      sources = TriggerSource.values().associateWith { SourceConfig(false, listOf(window)) }
    )
    val scheduler = TriggerScheduler(cfg)
    val decision = scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertEquals(
      Decision.Skipped(TriggerSource.WIFI_CONNECT, Decision.SkipReason.DISABLED),
      decision,
    )
  }

  @Test
  fun `多个时间窗口取并集`() {
    val evening = TimeWindow(setOf(DayOfWeek.MONDAY), 20 * 60, 21 * 60)
    val scheduler = TriggerScheduler(config(windows = listOf(window, evening)))
    assertSkipped(
      Decision.SkipReason.DEBOUNCING,
      scheduler.onActive(TriggerSource.WIFI_CONNECT, at(20, 0)),
    )
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(20, 0, 31)))
  }

  @Test
  fun `固定时间不受时间窗口与冷却限制`() {
    val scheduler = TriggerScheduler(config())
    // 先触发一次，使冷却与去重都处于生效期
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(8, 0, 31)))

    // 窗口外（20:00）的固定时间仍然直接触发
    assertTrigger(TriggerSource.FIXED_TIME, scheduler.onFixedTime(at(20, 0)))
  }

  @Test
  fun `触发时带上等待了多少秒`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    val decision = scheduler.tick(at(8, 0, 35)) as Decision.Trigger
    assertEquals(TriggerSource.WIFI_CONNECT, decision.source)
    assertEquals(35L, decision.waitedSeconds)
  }

  @Test
  fun `跳过时带上具体参数`() {
    val scheduler = TriggerScheduler(config())
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 0))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(8, 0, 31)))

    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 2))
    val cooldown = scheduler.tick(at(8, 2, 31)) as Decision.Skipped
    assertTrue(cooldown.describe().contains("冷却"))
    assertTrue(cooldown.describe().contains("还要再过"))
  }

  @Test
  fun `固定时间规则按星期与分钟匹配`() {
    val ft = FixedTime(id = "f", minuteOfDay = 8 * 60 + 30, days = setOf(DayOfWeek.MONDAY))
    assertTrue(ft.matches(at(8, 30)))
    assertTrue(!ft.matches(at(8, 31)))
    assertTrue(!ft.matches(at(8, 30).plusDays(1)))
    assertTrue(!ft.copy(enabled = false).matches(at(8, 30)))
  }

  @Test
  fun `跨零点窗口判断正确`() {
    val crossWindow = TimeWindow(setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), 22 * 60, 2 * 60)
    val lateMonday = monday.atTime(23, 0).atZone(zone)
    val earlyMonday = monday.atTime(1, 0).atZone(zone)
    val noon = monday.atTime(12, 0).atZone(zone)
    assertTrue(crossWindow.contains(lateMonday))
    assertTrue(crossWindow.contains(earlyMonday))
    assertTrue(!crossWindow.contains(noon))
  }

  // ---------- 打卡次数限制（按时间段） ----------

  /** 一条 09:00–20:00 最多 N 次的规则。 */
  private fun rateRule(max: Int) = RateLimitRule(
    id = "r1", startMinute = 9 * 60, endMinute = 20 * 60, maxCount = max,
  )

  private fun ruleConfig(vararg rules: RateLimitRule) = config(
    windows = listOf(TimeWindow.always()),
  ).copy(rateLimits = rules.toList())

  @Test
  fun `时段内达到上限后不再触发`() {
    val scheduler = TriggerScheduler(ruleConfig(rateRule(max = 2)))
    // 9:10 与 9:20 各触发一次（不同来源避免冷却/去重）
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(9, 10))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(9, 10, 31)))
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 20))
    assertTrigger(TriggerSource.GEOFENCE_ENTER, scheduler.tick(at(9, 20, 31)))

    // 第三次（9:30）被次数限制拦截
    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(9, 30))
    val decision = scheduler.tick(at(9, 30, 31))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, decision)
    assertTrue((decision as Decision.Skipped).describe().contains("上限"))
  }

  @Test
  fun `时段外不计数也不拦截`() {
    val scheduler = TriggerScheduler(ruleConfig(rateRule(max = 1)))
    // 8:30 在时段（09:00–20:00）外，正常触发
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(8, 30))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(8, 30, 31)))
    // 9:10 在时段内，第一次触发不受之前时段外的次数影响
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 10))
    assertTrigger(TriggerSource.GEOFENCE_ENTER, scheduler.tick(at(9, 10, 31)))
    // 9:20 时段内第二次：被拦截
    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(9, 20))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, scheduler.tick(at(9, 20, 31)))
  }

  @Test
  fun `次日计数清零`() {
    val scheduler = TriggerScheduler(ruleConfig(rateRule(max = 1)))
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(9, 10))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(9, 10, 31)))
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 30))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, scheduler.tick(at(9, 30, 31)))
    // 周二同一时刻：新的一天，配额恢复
    val tuesday = monday.plusDays(1).atTime(9, 10).atZone(zone)
    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, tuesday)
    val decision = scheduler.tick(tuesday.plusSeconds(31))
    assertTrue("期望次日恢复触发，实际 $decision", decision is Decision.Trigger)
  }

  @Test
  fun `停用的规则不拦截`() {
    val disabled = rateRule(max = 1).copy(enabled = false)
    val scheduler = TriggerScheduler(ruleConfig(disabled))
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(9, 10))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(9, 10, 31)))
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 20))
    val cfg = ruleConfig(disabled).copy(cooldownSeconds = 0, dedupSeconds = 0)
    scheduler.updateConfig(cfg)
    assertTrigger(TriggerSource.GEOFENCE_ENTER, scheduler.tick(at(9, 20, 31)))
  }

  @Test
  fun `多条规则任一命中即拦截`() {
    val morning = RateLimitRule("m", 8 * 60, 10 * 60, maxCount = 2)
    val evening = RateLimitRule("e", 18 * 60, 21 * 60, maxCount = 1)
    val scheduler = TriggerScheduler(ruleConfig(morning, evening))
    // 上午两次触发
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(9, 0))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(9, 0, 31)))
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 10))
    val cfg = ruleConfig(morning, evening).copy(cooldownSeconds = 0, dedupSeconds = 0)
    scheduler.updateConfig(cfg)
    assertTrigger(TriggerSource.GEOFENCE_ENTER, scheduler.tick(at(9, 10, 31)))
    // 上午第三次：被上午规则拦截（尽管晚上规则还没用）
    scheduler.onActive(TriggerSource.GEOFENCE_EXIT, at(9, 30))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, scheduler.tick(at(9, 30, 31)))
    // 晚上 19:00：晚上规则第一次，正常触发
    scheduler.onActive(TriggerSource.WIFI_DISCONNECT, at(19, 0))
    assertTrigger(TriggerSource.WIFI_DISCONNECT, scheduler.tick(at(19, 0, 31)))
    // 晚上 19:10：晚上规则达到上限
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(19, 10))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, scheduler.tick(at(19, 10, 31)))
  }

  @Test
  fun `跨零点时段判断正确`() {
    val rule = RateLimitRule("n", 22 * 60, 2 * 60, maxCount = 1)
    assertTrue(rule.contains(monday.atTime(23, 0).atZone(zone)))
    assertTrue(rule.contains(monday.atTime(1, 0).atZone(zone)))
    assertTrue(!rule.contains(monday.atTime(12, 0).atZone(zone)))
  }

  @Test
  fun `固定时间不受次数限制`() {
    val scheduler = TriggerScheduler(ruleConfig(rateRule(max = 1)))
    scheduler.onActive(TriggerSource.WIFI_CONNECT, at(9, 10))
    assertTrigger(TriggerSource.WIFI_CONNECT, scheduler.tick(at(9, 10, 31)))
    // 事件触发第二次被拦，但固定时间到点仍直接触发
    scheduler.onActive(TriggerSource.GEOFENCE_ENTER, at(9, 20))
    assertSkipped(Decision.SkipReason.RATE_LIMITED, scheduler.tick(at(9, 20, 31)))
    assertTrigger(TriggerSource.FIXED_TIME, scheduler.onFixedTime(at(9, 30)))
  }
}
