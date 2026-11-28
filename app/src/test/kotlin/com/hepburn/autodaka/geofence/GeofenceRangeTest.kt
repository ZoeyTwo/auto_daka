package com.hepburn.autodaka.geofence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 固定时间打卡范围（围栏 + 外扩）用到的距离判定。 */
class GeofenceRangeTest {

  private val circle = Geofence(
    id = "c1",
    name = "圆形",
    latitude = 39.9000,
    longitude = 116.4000,
    radiusMeters = 200.0,
  )

  private val polygon = Geofence(
    id = "p1",
    name = "多边形",
    latitude = 39.9000,
    longitude = 116.4000,
    radiusMeters = 0.0,
    polygon = listOf(
      GeoPoint(39.9000, 116.3990),
      GeoPoint(39.9000, 116.4010),
      GeoPoint(39.9020, 116.4010),
      GeoPoint(39.9020, 116.3990),
    ),
  )

  @Test
  fun `圆形围栏内边界距离为 0`() {
    assertEquals(0.0, circle.distanceToBoundaryMeters(39.9000, 116.4000), 0.001)
    assertEquals(0.0, circle.distanceToBoundaryMeters(39.9005, 116.4005), 0.001)
  }

  @Test
  fun `圆形围栏外距离扣除半径`() {
    // 正东约 0.001 度经度 ≈ 85 米，减去 200 米半径已在内部
    assertTrue(circle.distanceToBoundaryMeters(39.9000, 116.4010) == 0.0)
    // 正北 0.01 度 ≈ 1105 米，减去 200 米 ≈ 905 米
    val d = circle.distanceToBoundaryMeters(39.9100, 116.4000)
    assertTrue("d=$d", d in 880.0..940.0)
  }

  @Test
  fun `多边形内部边界距离为 0`() {
    assertEquals(0.0, polygon.distanceToBoundaryMeters(39.9010, 116.4000), 0.001)
  }

  @Test
  fun `多边形外部取到边的最近距离`() {
    // 顶点区域西侧约 0.001 度经度 ≈ 85 米
    val west = polygon.distanceToBoundaryMeters(39.9010, 116.3980)
    assertTrue("west=$west", west in 75.0..95.0)
    // 东侧
    val east = polygon.distanceToBoundaryMeters(39.9010, 116.4020)
    assertTrue("east=$east", east in 75.0..95.0)
    // 远离时应该大于外扩距离
    assertTrue(polygon.distanceToBoundaryMeters(39.9500, 116.4000) > 3000.0)
  }

  @Test
  fun `外扩范围判定`() {
    // 围栏外约 85 米：外扩 3000 米内算命中
    assertTrue(polygon.withinExpanded(39.9010, 116.3980, 3000.0))
    // 外扩 50 米时就不算了
    assertFalse(polygon.withinExpanded(39.9010, 116.3980, 50.0))
    // 围栏内无论外扩多少都算命中
    assertTrue(circle.withinExpanded(39.9000, 116.4000, 0.0))
  }
}
