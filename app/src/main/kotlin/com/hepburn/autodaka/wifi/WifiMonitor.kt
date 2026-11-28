package com.hepburn.autodaka.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.util.Log

sealed class WifiEvent {
  data class Connected(val ssid: String) : WifiEvent()
  data class Disconnected(val ssid: String) : WifiEvent()
}

/**
 * 监听 WiFi 连接/断开。只上报当前连接的 SSID 变化，不做过滤——
 * 是否为目标 WiFi、是否触发由调用方决定。
 */
class WifiMonitor(
  private val context: Context,
  private val onEvent: (WifiEvent) -> Unit,
) {

  private val connectivity by lazy {
    context.getSystemService(ConnectivityManager::class.java)
  }
  private var registered = false
  private var currentSsid: String? = null

  private val callback = object : ConnectivityManager.NetworkCallback() {
    override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
      if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return
      val info = capabilities.transportInfo as? WifiInfo ?: return
      // Android 17 上 NetworkCapabilities 里的 SSID 会被打码（<unknown ssid>），
      // 旧接口 WifiManager.connectionInfo 仍返回真实 SSID，作为回退。
      @Suppress("DEPRECATION")
      val legacy = runCatching {
        context.getSystemService(android.net.wifi.WifiManager::class.java)?.connectionInfo?.ssid
      }.getOrNull()
      val ssid = (info.ssid?.takeIf { it != UNKNOWN_SSID } ?: legacy)
        ?.trim('"')?.takeIf { it.isNotBlank() && it != UNKNOWN_SSID } ?: return
      if (ssid == currentSsid) return
      currentSsid?.let { onEvent(WifiEvent.Disconnected(it)) }
      currentSsid = ssid
      Log.i(TAG, "connected: $ssid")
      onEvent(WifiEvent.Connected(ssid))
    }

    override fun onLost(network: Network) {
      val ssid = currentSsid ?: return
      currentSsid = null
      Log.i(TAG, "disconnected: $ssid")
      onEvent(WifiEvent.Disconnected(ssid))
    }
  }

  fun start() {
    if (registered) return
    val request = NetworkRequest.Builder()
      .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
      .build()
    try {
      connectivity.registerNetworkCallback(request, callback)
      registered = true
    } catch (e: Exception) {
      Log.e(TAG, "register failed", e)
    }
  }

  fun stop() {
    if (!registered) return
    try {
      connectivity.unregisterNetworkCallback(callback)
    } catch (_: Exception) {
    }
    registered = false
  }

  fun currentSsid(): String? = currentSsid

  private companion object {
    const val TAG = "AutodakaWifi"
    const val UNKNOWN_SSID = "<unknown ssid>"
  }
}