package com.hepburn.autodaka.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationTiersTest {

  @Test
  fun `远距 60 秒低功耗并关闭 WiFi 扫描`() {
    val p = LocationTiers.forDistance(6_000.0, inside = false, prewarm = false)
    assertEquals(LocationTiers.FAR, p)
    assertEquals(60_000L, p.intervalMs)
    assertFalse(p.highAccuracy)
    assertFalse(p.wifiScan)
  }

  @Test
  fun `中距 30 秒低功耗`() {
    val p = LocationTiers.forDistance(3_000.0, inside = false, prewarm = false)
    assertEquals(LocationTiers.MID, p)
    assertEquals(30_000L, p.intervalMs)
    assertFalse(p.highAccuracy)
    assertTrue(p.wifiScan)
  }

  @Test
  fun `近距 10 秒高精度`() {
    val p = LocationTiers.forDistance(1_000.0, inside = false, prewarm = false)
    assertEquals(LocationTiers.NEAR, p)
    assertEquals(10_000L, p.intervalMs)
    assertTrue(p.highAccuracy)
  }

  @Test
  fun `围栏内 60 秒低功耗`() {
    val p = LocationTiers.forDistance(0.0, inside = true, prewarm = false)
    assertEquals(LocationTiers.INSIDE, p)
    assertEquals(60_000L, p.intervalMs)
    assertFalse(p.highAccuracy)
  }

  @Test
  fun `固定时间预热优先于距离档位`() {
    val far = LocationTiers.forDistance(8_000.0, inside = false, prewarm = true)
    val inside = LocationTiers.forDistance(0.0, inside = true, prewarm = true)
    assertEquals(LocationTiers.PREWARM, far)
    assertEquals(LocationTiers.PREWARM, inside)
    assertEquals(10_000L, far.intervalMs)
  }

  @Test
  fun `阈值边界`() {
    assertEquals(LocationTiers.NEAR, LocationTiers.forDistance(2_000.0, false, false))
    assertEquals(LocationTiers.MID, LocationTiers.forDistance(2_000.1, false, false))
    assertEquals(LocationTiers.MID, LocationTiers.forDistance(5_000.0, false, false))
    assertEquals(LocationTiers.FAR, LocationTiers.forDistance(5_000.1, false, false))
  }
}
