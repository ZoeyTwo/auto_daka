package com.hepburn.autodaka.location

import android.content.Context
import android.util.Log
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.hepburn.autodaka.map.AmapPrivacy

/**
 * 高德定位封装：持续定位并把结果交给调用方。
 *
 * 支持按 [LocationProfile] 动态调整采样间隔、定位模式与 WiFi 扫描，
 * 避免「人离公司 30 公里也每 5 秒高精度定位一次」的常驻耗电。
 */
class LocationTracker(
  context: Context,
  private val onLocation: (lat: Double, lng: Double, accuracy: Float) -> Unit,
  private val onError: (code: Int, message: String) -> Unit,
) {

  private val appContext = context.applicationContext
  private var client: AMapLocationClient? = null

  /** 当前生效档位；null 表示未启动。 */
  @Volatile
  var profile: LocationProfile? = null
    private set

  fun start(profile: LocationProfile = LocationTiers.UNKNOWN) {
    if (client != null) {
      applyProfile(profile)
      return
    }
    AmapPrivacy.init(appContext)
    try {
      val c = AMapLocationClient(appContext)
      c.setLocationListener { location ->
        if (location == null) {
          onError(-1, "null location")
          return@setLocationListener
        }
        if (location.errorCode == 0) {
          onLocation(location.latitude, location.longitude, location.accuracy)
        } else {
          onError(location.errorCode, location.errorInfo ?: "unknown")
        }
      }
      c.setLocationOption(optionFor(profile))
      c.startLocation()
      client = c
      this.profile = profile
      Log.i(TAG, "location started profile=${profile.name} interval=${profile.intervalMs}")
    } catch (e: Exception) {
      Log.e(TAG, "start failed", e)
      onError(-2, e.message ?: "start failed")
    }
  }

  /** 切换档位；档位没变时什么都不做，避免无谓地重启定位。 */
  fun applyProfile(next: LocationProfile) {
    if (profile == next) return
    val c = client
    if (c == null) {
      start(next)
      return
    }
    Log.i(
      TAG,
      "profile ${profile?.name} -> ${next.name} interval=${next.intervalMs} " +
        "highAccuracy=${next.highAccuracy} wifiScan=${next.wifiScan}"
    )
    profile = next
    runCatching {
      c.setLocationOption(optionFor(next))
      c.startLocation()
    }.onFailure { Log.w(TAG, "apply profile failed", it) }
  }

  fun stop() {
    client?.let {
      runCatching { it.stopLocation() }
      runCatching { it.onDestroy() }
    }
    client = null
    profile = null
    Log.i(TAG, "location stopped")
  }

  private fun optionFor(p: LocationProfile) = AMapLocationClientOption().apply {
    locationMode = if (p.highAccuracy) {
      AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
    } else {
      AMapLocationClientOption.AMapLocationMode.Battery_Saving
    }
    interval = p.intervalMs
    isOnceLocation = false
    isNeedAddress = false
    isMockEnable = false
    isLocationCacheEnable = false
    setWifiScan(p.wifiScan)
  }

  private companion object {
    const val TAG = "AutodakaLocation"
  }
}
