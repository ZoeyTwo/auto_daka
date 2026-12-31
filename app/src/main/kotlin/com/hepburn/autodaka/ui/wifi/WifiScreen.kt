package com.hepburn.autodaka.ui.wifi

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForList
import com.hepburn.autodaka.wifi.WifiSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiScreen() {
  val context = LocalContext.current
  val settings = remember { WifiSettings(context) }
  var targets by remember { mutableStateOf(settings.targets()) }
  // 开关状态必须放进 Compose state：SharedPreferences 不是可观察数据源，
  // 只靠 refresh 计数时 LazyColumn 里的 item 会被跳过，导致开关不刷新。
  var onConnect by remember { mutableStateOf(settings.onConnectSet()) }
  var onDisconnect by remember { mutableStateOf(settings.onDisconnectSet()) }
  var refresh by remember { mutableIntStateOf(0) }
  var message by remember { mutableStateOf<String?>(null) }

  fun reload() {
    targets = settings.targets()
    onConnect = settings.onConnectSet()
    onDisconnect = settings.onDisconnectSet()
    refresh++
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) reload()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val current = remember(refresh) { currentSsid(context) }

  val listState = rememberLazyListState()
  ImmersivePage(
    scrollProgress = { headerProgressForList(listState) },
    header = {
      ImmersiveHeader(
        title = "WiFi",
        subtitle = "连接 / 断开时自动打卡",
        actions = {
          TextButton(onClick = { reload() }) { Text("刷新") }
        },
      )
    },
  ) { topInset ->
    Column(Modifier.fillMaxSize()) {
      // 外边距只留左右和底部：到标题栏的距离由 topInset 统一决定，各页面一致
      GlassCard(
        Modifier
          .fillMaxWidth()
          .padding(top = topInset, start = 16.dp, end = 16.dp, bottom = 16.dp),
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("当前 WiFi", style = MaterialTheme.typography.titleMedium)
          Text(current, style = MaterialTheme.typography.bodyMedium)
          Text(
            "Android 10 起应用无法读取系统里已保存的 WiFi 列表。请先连上公司 WiFi，再点「添加当前 WiFi」。",
            style = MaterialTheme.typography.bodySmall,
          )
          Button(
            shape = MaterialTheme.shapes.extraLarge,
            enabled = current != "未连接" && current !in targets,
            onClick = {
              if (current !in targets) {
                settings.addTarget(current)
                settings.setTriggerOnConnect(current, true)
                settings.setTriggerOnDisconnect(current, true)
                reload()
                message = "已添加 $current，连接与断开默认都会触发"
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("添加当前 WiFi") }
          message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
      }

      if (targets.isEmpty()) {
        Column(
          Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text("还没有目标 WiFi", style = MaterialTheme.typography.titleMedium)
          Text("连上公司 WiFi 后点上方按钮添加", style = MaterialTheme.typography.bodyMedium)
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp
          ),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(targets.toList(), key = { it }) { ssid ->
            GlassCard(Modifier.fillMaxWidth()) {
              Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(ssid, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                  IconButton(onClick = {
                    settings.removeTarget(ssid)
                    reload()
                  }) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除")
                  }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text("连接时触发", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                  Switch(
                    checked = ssid in onConnect,
                    onCheckedChange = { checked ->
                      settings.setTriggerOnConnect(ssid, checked)
                      onConnect = settings.onConnectSet()
                    },
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text("断开时触发", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                  Switch(
                    checked = ssid in onDisconnect,
                    onCheckedChange = { checked ->
                      settings.setTriggerOnDisconnect(ssid, checked)
                      onDisconnect = settings.onDisconnectSet()
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Suppress("DEPRECATION")
private fun currentSsid(context: Context): String {
  return runCatching {
    context.getSystemService(WifiManager::class.java)
      ?.connectionInfo?.ssid?.trim('"')
  }.getOrNull()?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "未连接"
}