package com.hepburn.autodaka.geofence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeofenceEvaluatorTest {

  private val fence = Geofence(
    id = "f1",
    name = "公司",
    latitude = 39.9000,
    longitude = 116.4000,
    radiusMeters = 200.0,
  )

  @Test
  fun `进入围栏只上报一次`() {
    val evaluator = GeofenceEvaluator()
    val first = evaluator.update(listOf(fence), 39.9000, 116.4000)
    assertEquals(listOf("f1"), first.entered.map { it.id })
    assertTrue(first.exited.isEmpty())

    val second = evaluator.update(listOf(fence), 39.9001, 116.4001)
    assertTrue(second.entered.isEmpty())
    assertTrue(second.exited.isEmpty())
  }

  @Test
  fun `离开围栏上报退出`() {
    val evaluator = GeofenceEvaluator()
    evaluator.update(listOf(fence), 39.9000, 116.4000)
    val events = evaluator.update(listOf(fence), 39.9100, 116.4000)
    assertTrue(events.entered.isEmpty())
    assertEquals(listOf("f1"), events.exited.map { it.id })
  }

  @Test
  fun `关闭的围栏不参与判定`() {
    val evaluator = GeofenceEvaluator()
    val events = evaluator.update(listOf(fence.copy(enabled = false)), 39.9000, 116.4000)
    assertTrue(events.entered.isEmpty())
    assertTrue(events.exited.isEmpty())
  }

  @Test
  fun `距离计算在合理误差内`() {
    val d = distanceMeters(39.9000, 116.4000, 39.9000, 116.4010)
    assertTrue(d in 80.0..100.0)
  }

  private val polygonFence = Geofence(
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
  fun `多边形内部判定为进入`() {
    val evaluator = GeofenceEvaluator()
    val events = evaluator.update(listOf(polygonFence), 39.9010, 116.4000)
    assertEquals(listOf("p1"), events.entered.map { it.id })
  }

  @Test
  fun `凹多边形凹口内的点判定在外部`() {
    // L 形：右下角被挖空（纬度 39.9000–39.9010、经度 116.4000–116.4010）
    val concave = listOf(
      GeoPoint(39.9000, 116.3990),
      GeoPoint(39.9020, 116.3990),
      GeoPoint(39.9020, 116.4010),
      GeoPoint(39.9010, 116.4010),
      GeoPoint(39.9010, 116.4000),
      GeoPoint(39.9000, 116.4000),
    )
    assertTrue(pointInPolygon(39.9005, 116.3995, concave))
    assertTrue(!pointInPolygon(39.9005, 116.4005, concave))
    assertTrue(pointInPolygon(39.9015, 116.4005, concave))
    assertTrue(!pointInPolygon(39.9030, 116.4005, concave))
  }

  @Test
  fun `多边形外部的点判定为在外部`() {
    val evaluator = GeofenceEvaluator()
    val events = evaluator.update(listOf(polygonFence), 39.9100, 116.4100)
    assertTrue(events.entered.isEmpty())
  }

  @Test
  fun `三角形围栏也能判定`() {
    val triangle = listOf(
      GeoPoint(39.9000, 116.4000),
      GeoPoint(39.9020, 116.4000),
      GeoPoint(39.9000, 116.4020),
    )
    assertTrue(pointInPolygon(39.9005, 116.4005, triangle))
    assertTrue(!pointInPolygon(39.9018, 116.4018, triangle))
  }
}