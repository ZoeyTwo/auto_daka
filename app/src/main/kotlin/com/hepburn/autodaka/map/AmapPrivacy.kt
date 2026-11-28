package com.hepburn.autodaka.map

import android.content.Context
import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer

/** 高德 SDK 要求的隐私合规声明，必须在任何地图/定位调用之前执行。 */
object AmapPrivacy {

  fun init(context: Context) {
    runCatching {
      MapsInitializer.updatePrivacyShow(context, true, true)
      MapsInitializer.updatePrivacyAgree(context, true)
    }
    runCatching {
      AMapLocationClient.updatePrivacyShow(context, true, true)
      AMapLocationClient.updatePrivacyAgree(context, true)
    }
  }
}