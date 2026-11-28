package com.hepburn.autodaka.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class PermState { GRANTED, MISSING, MANUAL }

data class PermissionItem(
  val id: String,
  val title: String,
  val description: String,
  val state: PermState,
  val critical: Boolean,
)

object PermissionChecker {

  fun snapshot(context: Context, manualPopup: Boolean, manualAutostart: Boolean): List<PermissionItem> =
    listOf(
      PermissionItem(
        id = "accessibility",
        title = "无障碍服务",
        description = "用于锁屏时点击数字键完成解锁，是本应用的核心能力。",
        state = if (accessibilityEnabled(context)) PermState.GRANTED else PermState.MISSING,
        critical = true,
      ),
      PermissionItem(
        id = "overlay",
        title = "悬浮窗",
        description = "Android 后台启动应用界面的必要条件。",
        state = if (Settings.canDrawOverlays(context)) PermState.GRANTED else PermState.MISSING,
        critical = true,
      ),
      PermissionItem(
        id = "bg_popup",
        title = "后台弹出界面（小米）",
        description = "小米安全中心 → 权限管理 → 其他权限 → 后台弹出界面 → 始终允许。",
        state = if (manualPopup) PermState.GRANTED else PermState.MANUAL,
        critical = true,
      ),
      PermissionItem(
        id = "autostart",
        title = "自启动（小米）",
        description = "小米安全中心 → 应用信息 → 自启动。避免进程被系统回收。",
        state = if (manualAutostart) PermState.GRANTED else PermState.MANUAL,
        critical = false,
      ),
      PermissionItem(
        id = "battery",
        title = "电池优化白名单",
        description = "允许应用在后台持续运行，参与围栏与 WiFi 监听。",
        state = if (ignoringBattery(context)) PermState.GRANTED else PermState.MISSING,
        critical = false,
      ),
      PermissionItem(
        id = "location",
        title = "精确位置（始终允许）",
        description = "用于判断是否进入/离开围栏。",
        state = if (fineLocation(context)) PermState.GRANTED else PermState.MISSING,
        critical = true,
      ),
      PermissionItem(
        id = "background_location",
        title = "后台位置",
        description = "锁屏时仍能定位。需要在系统设置中选“始终允许”。",
        state = if (backgroundLocation(context)) PermState.GRANTED else PermState.MISSING,
        critical = true,
      ),
      PermissionItem(
        id = "notification",
        title = "通知",
        description = "前台服务常驻通知，以及失败时的兜底提醒。",
        state = if (notifications(context)) PermState.GRANTED else PermState.MISSING,
        critical = false,
      ),
    )

  fun accessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
      context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val on = Settings.Secure.getInt(
      context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0
    ) == 1
    return on && enabled.split(':').any { it.startsWith(context.packageName + "/") }
  }

  fun ignoringBattery(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun notifications(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else true

  fun fineLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  fun backgroundLocation(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    } else fineLocation(context)
}