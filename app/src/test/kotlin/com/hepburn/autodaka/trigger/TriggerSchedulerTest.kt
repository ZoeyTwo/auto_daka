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
}
