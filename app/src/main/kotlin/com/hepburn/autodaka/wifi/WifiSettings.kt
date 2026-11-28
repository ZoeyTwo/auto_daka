package com.hepburn.autodaka.wifi

import android.content.Context

/** 目标 WiFi 及其触发开关的本地存储。 */
class WifiSettings(context: Context) {

  private val prefs = context.getSharedPreferences("wifi_settings", Context.MODE_PRIVATE)

  fun targets(): Set<String> = prefs.getStringSet(KEY_TARGETS, emptySet())?.toSet() ?: emptySet()

  fun addTarget(ssid: String) {
    val next = targets() + ssid
    prefs.edit().putStringSet(KEY_TARGETS, next).apply()
  }

  fun removeTarget(ssid: String) {
    val next = targets() - ssid
    prefs.edit()
      .putStringSet(KEY_TARGETS, next)
      .putStringSet(KEY_ON_CONNECT, onConnectSet() - ssid)
      .putStringSet(KEY_ON_DISCONNECT, onDisconnectSet() - ssid)
      .apply()
  }

  fun onConnectSet(): Set<String> = prefs.getStringSet(KEY_ON_CONNECT, emptySet())?.toSet() ?: emptySet()

  fun onDisconnectSet(): Set<String> =
    prefs.getStringSet(KEY_ON_DISCONNECT, emptySet())?.toSet() ?: emptySet()

  fun setTriggerOnConnect(ssid: String, enabled: Boolean) {
    val next = if (enabled) onConnectSet() + ssid else onConnectSet() - ssid
    prefs.edit().putStringSet(KEY_ON_CONNECT, next).apply()
  }

  fun setTriggerOnDisconnect(ssid: String, enabled: Boolean) {
    val next = if (enabled) onDisconnectSet() + ssid else onDisconnectSet() - ssid
    prefs.edit().putStringSet(KEY_ON_DISCONNECT, next).apply()
  }

  private companion object {
    const val KEY_TARGETS = "targets"
    const val KEY_ON_CONNECT = "trigger_on_connect"
    const val KEY_ON_DISCONNECT = "trigger_on_disconnect"
  }
}