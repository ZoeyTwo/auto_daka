package com.hepburn.autodaka.map

import android.content.Context
import com.amap.api.maps.model.LatLng
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 高德 Web 服务地理编码。需要在高德开放平台额外创建一个「Web服务」类型的 key，
 * 写入 local.properties 的 AMAP_WEB_KEY。
 */
object AmapWebGeocoder {

  sealed interface Result {
    data class Found(val latLng: LatLng, val address: String) : Result
    data class Failed(val reason: String) : Result
  }

  fun search(context: Context, address: String): Result {
    val key = webKey(context)
    if (key.isBlank()) {
      return Result.Failed("未配置高德 Web 服务 key（local.properties 的 AMAP_WEB_KEY），请先在地图上点击选择")
    }
    return try {
      val encoded = URLEncoder.encode(address, "UTF-8")
      val url = URL("https://restapi.amap.com/v3/geocode/geo?key=$key&address=$encoded")
      val connection = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        requestMethod = "GET"
      }
      val body = connection.inputStream.bufferedReader().use { it.readText() }
      connection.disconnect()
      val json = JSONObject(body)
      if (json.optString("status") != "1") {
        return Result.Failed("搜索失败：${json.optString("info")}")
      }
      val geocodes = json.optJSONArray("geocodes")
        ?: return Result.Failed("没有找到该地点")
      if (geocodes.length() == 0) return Result.Failed("没有找到该地点")
      val first = geocodes.getJSONObject(0)
      val location = first.optString("location")
      val parts = location.split(",")
      if (parts.size != 2) return Result.Failed("搜索结果格式异常")
      val lng = parts[0].toDoubleOrNull() ?: return Result.Failed("搜索结果格式异常")
      val lat = parts[1].toDoubleOrNull() ?: return Result.Failed("搜索结果格式异常")
      Result.Found(LatLng(lat, lng), first.optString("formatted_address", address))
    } catch (e: Exception) {
      Result.Failed("搜索失败：${e.message}")
    }
  }

  private fun webKey(context: Context): String = runCatching {
    context.packageManager
      .getApplicationInfo(context.packageName, android.content.pm.PackageManager.GET_META_DATA)
      .metaData
      ?.getString("com.autodaka.amap.webkey")
      ?: ""
  }.getOrDefault("")
}