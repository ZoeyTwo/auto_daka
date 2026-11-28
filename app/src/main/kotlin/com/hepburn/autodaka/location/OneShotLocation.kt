package com.hepburn.autodaka.location

import android.content.Context
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.hepburn.autodaka.map.AmapPrivacy

/** 单次定位，用于地图页把镜头对准当前位置。 */
object OneShotLocation {

  fun request(
    context: Context,
    onResult: (lat: Double, lng: Double) -> Unit,
    onFail: (String) -> Unit,
  ) {
    AmapPrivacy.init(context)
    try {
      val client = AMapLocationClient(context.applicationContext)
      client.setLocationOption(
        AMapLocationClientOption().apply {
          isOnceLocation = true
          // 取“最近一次真实定位”，不读缓存，避免刚打开页面时拿到旧位置造成偏差
          isOnceLocationLatest = true
          isLocationCacheEnable = false
          locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
          isNeedAddress = false
        }
      )
      client.setLocationListener { location ->
        if (location != null && location.errorCode == 0) {
          onResult(location.latitude, location.longitude)
        } else {
          onFail(location?.errorInfo ?: "定位失败")
        }
        client.onDestroy()
      }
      client.startLocation()
    } catch (e: Exception) {
      onFail(e.message ?: "定位初始化失败")
    }
  }
}