package com.hepburn.autodaka.location

/**
 * 一个定位档位：[intervalMs] 采样间隔、[highAccuracy] 是否允许 GPS（高德 Hight_Accuracy）、
 * [wifiScan] 是否允许高德用 WiFi 扫描辅助定位。
 *
 * 功耗从低到高：FAR < MID ≈ INSIDE < NEAR/PREWARM。
 */
data class LocationProfile(
  val name: String,
  val intervalMs: Long,
  val highAccuracy: Boolean,
  val wifiScan: Boolean,
)

/**
 * 按「到最近围栏边界的距离」选择定位频率。
 *
 * - 围栏内：60 秒低功耗（离开判定最坏 60 秒 + 30 秒防抖，且有 WiFi 断开兜底）
 * - < 2 公里：10 秒高精度（即将进出围栏，需要踩得准）
 * - 2–5 公里：30 秒低功耗
 * - > 5 公里：60 秒低功耗，并关掉 WiFi 扫描（最省）
 * - 固定时间前 10 分钟：临时切到 10 秒高精度（预热）
 */
object LocationTiers {

  const val MID_DISTANCE_METERS = 2_000.0
  const val FAR_DISTANCE_METERS = 5_000.0

  val INSIDE = LocationProfile("围栏内", 60_000L, highAccuracy = false, wifiScan = true)
  val NEAR = LocationProfile("近距", 10_000L, highAccuracy = true, wifiScan = true)
  val MID = LocationProfile("中距", 30_000L, highAccuracy = false, wifiScan = true)
  val FAR = LocationProfile("远距", 60_000L, highAccuracy = false, wifiScan = false)
  val PREWARM = LocationProfile("固定时间预热", 10_000L, highAccuracy = true, wifiScan = true)

  /** 刚启动还不知道位置时，先用中档尽快拿到第一个点。 */
  val UNKNOWN = MID

  /** 围栏编辑页的跟随定位：要跟手，用地图档（不属于后台调度）。 */
  val MAP = LocationProfile("地图", 5_000L, highAccuracy = true, wifiScan = true)

  fun forDistance(distanceMeters: Double, inside: Boolean, prewarm: Boolean): LocationProfile = when {
    prewarm -> PREWARM
    inside -> INSIDE
    distanceMeters <= MID_DISTANCE_METERS -> NEAR
    distanceMeters <= FAR_DISTANCE_METERS -> MID
    else -> FAR
  }
}
