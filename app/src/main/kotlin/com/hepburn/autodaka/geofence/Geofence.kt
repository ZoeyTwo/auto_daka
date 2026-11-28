package com.hepburn.autodaka.geofence

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * 触发围栏。圆形围栏用 [latitude]/[longitude]/[radiusMeters]；
 * 多边形围栏用 [polygon]（至少 3 个顶点，按顺序首尾相连），此时忽略圆心与半径。
 */
data class Geofence(
  val id: String,
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val radiusMeters: Double,
  val enabled: Boolean = true,
  val polygon: List<GeoPoint> = emptyList(),
) {
  val isPolygon: Boolean get() = polygon.size >= 3

  fun contains(latitude: Double, longitude: Double): Boolean =
    if (isPolygon) pointInPolygon(latitude, longitude, polygon)
    else distanceMeters(latitude, longitude, this.latitude, this.longitude) <= radiusMeters

  /**
   * 到围栏边界的距离（米）。在围栏内返回 0。
   * 固定时间打卡用它判断「围栏外扩 N 米」的范围，也用于选择定位频率档位。
   */
  fun distanceToBoundaryMeters(latitude: Double, longitude: Double): Double =
    if (isPolygon) polygonBoundaryDistanceMeters(latitude, longitude, polygon)
    else (distanceMeters(latitude, longitude, this.latitude, this.longitude) - radiusMeters)
      .coerceAtLeast(0.0)

  /** 点是否在围栏向外扩展 [expandMeters] 米的范围内（围栏内恒为 true）。 */
  fun withinExpanded(latitude: Double, longitude: Double, expandMeters: Double): Boolean =
    distanceToBoundaryMeters(latitude, longitude) <= expandMeters
}

/** 点到多边形边界的最近距离（米）；点在多边形内返回 0。 */
fun polygonBoundaryDistanceMeters(
  latitude: Double,
  longitude: Double,
  polygon: List<GeoPoint>,
): Double {
  if (polygon.size < 3) return Double.MAX_VALUE
  if (pointInPolygon(latitude, longitude, polygon)) return 0.0
  var best = Double.MAX_VALUE
  for (i in polygon.indices) {
    val a = polygon[i]
    val b = polygon[(i + 1) % polygon.size]
    best = minOf(best, pointToSegmentDistanceMeters(latitude, longitude, a, b))
  }
  return best
}

/**
 * 点到线段的距离（米）。围栏尺度（公里级）下用等距圆柱投影做平面近似，
 * 误差远小于定位本身几十米的误差。
 */
fun pointToSegmentDistanceMeters(
  latitude: Double,
  longitude: Double,
  a: GeoPoint,
  b: GeoPoint,
): Double {
  val mPerLat = 110_540.0
  val mPerLon = 111_320.0 * cos(Math.toRadians(latitude))
  val ax = (a.longitude - longitude) * mPerLon
  val ay = (a.latitude - latitude) * mPerLat
  val bx = (b.longitude - longitude) * mPerLon
  val by = (b.latitude - latitude) * mPerLat
  val dx = bx - ax
  val dy = by - ay
  val len2 = dx * dx + dy * dy
  val t = if (len2 <= 1e-9) 0.0 else ((-ax * dx) + (-ay * dy)) / len2
  val clamped = t.coerceIn(0.0, 1.0)
  val px = ax + clamped * dx
  val py = ay + clamped * dy
  return sqrt(px * px + py * py)
}

/** 射线法判断点是否在多边形内（经纬度平面近似，围栏尺度下误差可忽略）。 */
fun pointInPolygon(latitude: Double, longitude: Double, polygon: List<GeoPoint>): Boolean {
  if (polygon.size < 3) return false
  var inside = false
  var j = polygon.lastIndex
  for (i in polygon.indices) {
    val yi = polygon[i].latitude
    val xi = polygon[i].longitude
    val yj = polygon[j].latitude
    val xj = polygon[j].longitude
    val crosses = (yi > latitude) != (yj > latitude) &&
      longitude < (xj - xi) * (latitude - yi) / (yj - yi) + xi
    if (crosses) inside = !inside
    j = i
  }
  return inside
}

/** 根据连续定位结果判断进入/离开。纯逻辑，可单元测试。 */
class GeofenceEvaluator {

  private var insideIds: Set<String> = emptySet()

  data class Events(val entered: List<Geofence>, val exited: List<Geofence>)

  fun update(geofences: List<Geofence>, latitude: Double, longitude: Double): Events {
    val active = geofences.filter { it.enabled }
    val nowInside = active
      .filter { it.contains(latitude, longitude) }
      .map { it.id }
      .toSet()
    val entered = active.filter { it.id in nowInside && it.id !in insideIds }
    val exited = active.filter { it.id !in nowInside && it.id in insideIds }
    insideIds = nowInside
    return Events(entered, exited)
  }

  fun reset() {
    insideIds = emptySet()
  }

  fun inside(): Set<String> = insideIds
}

fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val earthRadius = 6_371_000.0
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val a = sin(dLat / 2) * sin(dLat / 2) +
    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
    sin(dLon / 2) * sin(dLon / 2)
  return earthRadius * 2 * atan2(sqrt(a), sqrt(1 - a))
}

/** 围栏的本地存储（v1 上限 5 个）。 */
class GeofenceStore(context: Context) {

  private val prefs = context.getSharedPreferences("geofences", Context.MODE_PRIVATE)

  fun load(): List<Geofence> {
    val raw = prefs.getString(KEY, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        Geofence(
          id = o.getString("id"),
          name = o.getString("name"),
          latitude = o.getDouble("lat"),
          longitude = o.getDouble("lng"),
          radiusMeters = o.getDouble("radius"),
          enabled = o.optBoolean("enabled", true),
          polygon = o.optJSONArray("polygon")?.let { arr ->
            (0 until arr.length()).map { i ->
              val p = arr.getJSONArray(i)
              GeoPoint(p.getDouble(0), p.getDouble(1))
            }
          } ?: emptyList(),
        )
      }
    }.getOrDefault(emptyList())
  }

  fun save(geofences: List<Geofence>) {
    val array = JSONArray()
    geofences.forEach { g ->
      array.put(
        JSONObject().apply {
          put("id", g.id)
          put("name", g.name)
          put("lat", g.latitude)
          put("lng", g.longitude)
          put("radius", g.radiusMeters)
          put("enabled", g.enabled)
          if (g.polygon.isNotEmpty()) {
            put("polygon", JSONArray().apply {
              g.polygon.forEach { p -> put(JSONArray().put(p.latitude).put(p.longitude)) }
            })
          }
        }
      )
    }
    prefs.edit().putString(KEY, array.toString()).apply()
  }

  private companion object {
    const val KEY = "list"
  }
}