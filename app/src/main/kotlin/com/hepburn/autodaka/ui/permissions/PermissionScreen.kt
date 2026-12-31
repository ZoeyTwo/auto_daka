package com.hepburn.autodaka.ui.permissions

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hepburn.autodaka.permissions.PermState
import com.hepburn.autodaka.permissions.PermissionChecker
import com.hepburn.autodaka.permissions.PermissionItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.LedgerAccent
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionScreen() {
  val context = LocalContext.current
  val prefs = remember { context.getSharedPreferences("manual_perms", Context.MODE_PRIVATE) }
  var manualPopup by remember { mutableStateOf(prefs.getBoolean("bg_popup", false)) }
  var manualAutostart by remember { mutableStateOf(prefs.getBoolean("autostart", false)) }
  var refresh by remember { mutableIntStateOf(0) }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) refresh++
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val launcher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { refresh++ }

  @Suppress("UNUSED_EXPRESSION")
  refresh

  val items = PermissionChecker.snapshot(context, manualPopup, manualAutostart)
  val missingCritical = items.filter { it.critical && it.state != PermState.GRANTED }

  val wifiSsid = remember(refresh) {
    runCatching {
      @Suppress("DEPRECATION")
      context.getSystemService(android.net.wifi.WifiManager::class.java)
        ?.connectionInfo?.ssid?.trim('"')
    }.getOrNull()?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "未连接"
  }
  val fenceCount = remember(refresh) {
    com.hepburn.autodaka.geofence.GeofenceStore(context).load().count { it.enabled }
  }
  val recentLogs = remember(refresh) {
    com.hepburn.autodaka.log.TriggerLogStore(context).recent(5)
  }
  var testMessage by remember { mutableStateOf<String?>(null) }
  var quickMessage by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  ImmersivePage(
    scrollProgress = { headerProgressForList(listState) },
    header = {
      ImmersiveHeader(
        title = "状态",
        subtitle = "后台服务、权限与最近触发",
        actions = {
          androidx.compose.material3.TextButton(onClick = { refresh++ }) { Text("刷新") }
        },
      )
    },
  ) { topInset ->
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp, top = topInset, end = 16.dp, bottom = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        GlassCard(Modifier.fillMaxWidth()) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              // 守候中是这页唯一带颜色的东西：一枚强调色圆点
              androidx.compose.foundation.layout.Box(
                Modifier
                  .size(10.dp)
                  .background(
                    if (missingCritical.isEmpty()) LedgerAccent else MaterialTheme.colorScheme.error,
                    CircleShape,
                  ),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                if (missingCritical.isEmpty()) "全勤正在守候" else "全勤只能提醒，不能自动打卡",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
              )
            }
            if (missingCritical.isEmpty()) {
              Text("后台服务、权限都已就绪", style = MaterialTheme.typography.bodySmall)
            } else {
              Text(
                "还缺少：" + missingCritical.joinToString("、") { it.title },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth()) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("当前状态", style = MaterialTheme.typography.titleMedium)
            Text("WiFi：$wifiSsid", style = MaterialTheme.typography.bodyMedium)
            Text("已启用围栏：$fenceCount 个", style = MaterialTheme.typography.bodyMedium)
            Text(
              if (com.hepburn.autodaka.security.PinStore.hasPin(context)) "锁屏 PIN：已设置"
              else "锁屏 PIN：未设置（无法自动解锁）",
              style = MaterialTheme.typography.bodyMedium,
            )
            Button(
              shape = MaterialTheme.shapes.extraLarge,
              onClick = {
                androidx.core.content.ContextCompat.startForegroundService(
                  context,
                  Intent(context, com.hepburn.autodaka.service.AutodakaForegroundService::class.java)
                    .setAction(com.hepburn.autodaka.service.AutodakaForegroundService.ACTION_TEST_TRIGGER)
                )
                val delay = com.hepburn.autodaka.config.AppSettings.testDelaySeconds(context)
                testMessage = if (delay == 0) "已发送测试触发，请稍候查看记录"
                else "已发送测试触发，$delay 秒后执行（延迟在设置页调整）"
              },
              modifier = Modifier.fillMaxWidth(),
            ) { Text("测试一次") }
            testMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth()) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("welink 快捷入口", style = MaterialTheme.typography.titleMedium)
            Text(
              "和桌面快捷方式参数一致，点一下直接打开对应页面（不用先找到 welink 再找入口）。",
              style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              com.hepburn.autodaka.launch.AttendanceLauncher.welinkEntries.forEach { entry ->
                OutlinedButton(
                  onClick = {
                    val ok = com.hepburn.autodaka.launch.AttendanceLauncher
                      .launchWelinkEntry(context, entry)
                    quickMessage = if (ok) null else "打开失败：welink 可能已升级，参数变了。可在桌面快捷方式里重试。"
                  },
                  contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                  Text(entry.title, maxLines = 1)
                }
              }
            }
            quickMessage?.let {
              Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      item {
        GlassCard(Modifier.fillMaxWidth()) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("最近触发", style = MaterialTheme.typography.titleMedium)
            if (recentLogs.isEmpty()) {
              Text("暂无记录", style = MaterialTheme.typography.bodySmall)
            } else {
              val fmt = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.CHINA) }
              recentLogs.forEach { e ->
                Text(
                  "${fmt.format(java.util.Date(e.time))}  ${e.stage} · ${e.result}" +
                    if (e.detail.isNotBlank()) "（${e.detail}）" else "",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }
      }

      items(items) { item ->
        PermissionRow(
          item = item,
          manualChecked = when (item.id) {
            "bg_popup" -> manualPopup
            "autostart" -> manualAutostart
            else -> null
          },
          onManualChange = { checked ->
            when (item.id) {
              "bg_popup" -> {
                manualPopup = checked
                prefs.edit().putBoolean("bg_popup", checked).apply()
              }
              "autostart" -> {
                manualAutostart = checked
                prefs.edit().putBoolean("autostart", checked).apply()
              }
            }
            refresh++
          },
          onAction = {
            when (item.id) {
              "accessibility" -> open(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
              "overlay" -> open(
                context,
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
              )
              "battery" -> open(
                context,
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
              )
              "bg_popup", "autostart", "background_location" -> open(context, appDetails(context))
              "location" -> launcher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
              )
              "notification" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                } else {
                  open(context, appDetails(context))
                }
              }
            }
          },
        )
      }
    }
  }
}

@Composable
private fun PermissionRow(
  item: PermissionItem,
  manualChecked: Boolean?,
  onManualChange: (Boolean) -> Unit,
  onAction: () -> Unit,
) {
  GlassCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(item.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
          when {
            item.state == PermState.GRANTED -> "已开启"
            item.state == PermState.MANUAL -> "待确认"
            else -> "未开启"
          },
          color = when (item.state) {
            PermState.GRANTED -> MaterialTheme.colorScheme.onSurfaceVariant
            PermState.MANUAL -> MaterialTheme.colorScheme.onSurface
            PermState.MISSING -> MaterialTheme.colorScheme.error
          },
          style = MaterialTheme.typography.labelLarge,
        )
      }
      Text(item.description, style = MaterialTheme.typography.bodySmall)
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (manualChecked != null) {
          Switch(checked = manualChecked, onCheckedChange = onManualChange)
          // 开关和说明文字之间留出空隙，否则紧贴着、看着像一坨
          Spacer(Modifier.width(12.dp))
          Text("我已在系统设置中开启", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onAction) { Text("去设置") }
      }
    }
  }
}

private const val FLAG_NEW_TASK = Intent.FLAG_ACTIVITY_NEW_TASK

private fun open(context: Context, intent: Intent) {
  try {
    context.startActivity(intent.addFlags(FLAG_NEW_TASK))
  } catch (_: Exception) {
    try {
      context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
          .addFlags(FLAG_NEW_TASK)
      )
    } catch (_: Exception) {
    }
  }
}

private fun appDetails(context: Context): Intent {
  val miui = Intent().apply {
    component = ComponentName("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity")
    putExtra("package_name", context.packageName)
    putExtra("extra_pkg_name", context.packageName)
  }
  val miuiResolves = context.packageManager.resolveActivity(miui, 0) != null
  return if (miuiResolves) miui
  else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}