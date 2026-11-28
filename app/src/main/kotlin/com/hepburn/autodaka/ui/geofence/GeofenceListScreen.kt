package com.hepburn.autodaka.ui.geofence

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.geofence.Geofence
import com.hepburn.autodaka.geofence.GeofenceStore
import com.hepburn.autodaka.service.AutodakaForegroundService
import com.hepburn.autodaka.ui.AnimatedPageHost
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceListScreen() {
  val context = LocalContext.current
  val store = remember { GeofenceStore(context) }
  var fences by remember { mutableStateOf(store.load()) }
  var editing by remember { mutableStateOf<Geofence?>(null) }
  var showEditor by remember { mutableStateOf(false) }
  var hintVersion by remember { mutableIntStateOf(0) }

  fun notifyService() {
    runCatching {
      ContextCompat.startForegroundService(
        context,
        Intent(context, AutodakaForegroundService::class.java)
          .setAction(AutodakaForegroundService.ACTION_RELOAD_CONFIG)
      )
    }
  }

  fun persist(next: List<Geofence>) {
    store.save(next)
    fences = next
    // 围栏启停会影响「要不要持续定位」和外扩范围，通知服务立刻重算
    notifyService()
  }

  // 从设置页改了外扩距离再切回来时，提示文字要跟着变
  val owner = LocalLifecycleOwner.current
  DisposableEffect(owner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        fences = store.load()
        hintVersion++
      }
    }
    owner.lifecycle.addObserver(observer)
    onDispose { owner.lifecycle.removeObserver(observer) }
  }

  // 列表和地图编辑页之间做整页推入 / 滑出
  AnimatedPageHost(
    targetState = showEditor || editing != null,
    depth = { if (it) 1 else 0 },
  ) { editorOpen ->
    if (editorOpen) {
      androidx.activity.compose.BackHandler {
        showEditor = false
        editing = null
      }
      GeofenceEditorScreen(
        initial = editing,
        onBack = { showEditor = false; editing = null },
        onSaved = {
          fences = store.load()
          showEditor = false
          editing = null
          notifyService()
        },
      )
    } else {
      Box(Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        ImmersivePage(
          scrollProgress = { headerProgressForList(listState) },
          header = {
            ImmersiveHeader(
              title = "围栏",
              subtitle = "公司范围与打卡判定范围",
            )
          },
        ) { topInset ->
          Column(Modifier.fillMaxSize().padding(top = topInset)) {
            val fixedTimes = remember(hintVersion, fences) { AppSettings.fixedTimes(context) }
            val expand = remember(hintVersion, fences) { AppSettings.fixedTimeExpandMeters(context) }
            if (fences.isNotEmpty() && fixedTimes.any { it.enabled }) {
              FixedTimeRangeHint(expandMeters = expand, modifier = Modifier.padding(16.dp))
            }
            if (fences.isEmpty()) {
              Column(
                modifier = Modifier.fillMaxWidth().weight(1f)
                  .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text("还没有围栏", style = MaterialTheme.typography.titleMedium)
                Text("点右下角 + 在地图上圈出公司范围", style = MaterialTheme.typography.bodyMedium)
              }
            } else {
              LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                  start = 16.dp, top = 4.dp, end = 16.dp, bottom = 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                items(fences, key = { it.id }) { fence ->
                  GlassCard(Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Row(
                      modifier = Modifier.fillMaxWidth().padding(16.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(Modifier.weight(1f)) {
                        Text(fence.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                          if (fence.isPolygon) {
                            "多边形 · ${fence.polygon.size} 个顶点"
                          } else {
                            "圆形 · 半径 ${fence.radiusMeters.toInt()} 米"
                          },
                          style = MaterialTheme.typography.bodySmall,
                        )
                      }
                      Switch(
                        checked = fence.enabled,
                        onCheckedChange = { checked ->
                          persist(fences.map {
                            if (it.id == fence.id) it.copy(enabled = checked) else it
                          })
                        },
                      )
                      // 开关是一级操作，编辑/删除是另一组：中间用细分割线隔开，
                      // 开关到图标组的距离也比两个图标之间大一档，读起来是两个层级。
                      Spacer(Modifier.width(14.dp))
                      VerticalDivider(
                        modifier = Modifier.height(24.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                      )
                      Spacer(Modifier.width(2.dp))
                      IconButton(onClick = { editing = fence }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑")
                      }
                      IconButton(onClick = {
                        persist(fences.filterNot { it.id == fence.id })
                      }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除")
                      }
                    }
                  }
                }
              }
            }
          }
        }
        if (fences.size < MAX_FENCES) {
          FloatingActionButton(
            onClick = { showEditor = true },
            // 让出底部悬浮胶囊的位置
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 104.dp),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "新增围栏")
          }
        }
      }
    }
  }
}

/** 围栏页的固定时间打卡范围说明（只有启用了固定时间时显示）。 */
@Composable
private fun FixedTimeRangeHint(expandMeters: Int, modifier: Modifier = Modifier) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
    ),
  ) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("固定时间打卡，不用站在围栏里", style = MaterialTheme.typography.titleSmall)
      Text(
        "到固定时间时，只要你在围栏往外 $expandMeters 米以内，就会自动打卡。",
        style = MaterialTheme.typography.bodyMedium,
      )
      Text(
        "· 这个距离在「设置 → 固定时间打卡 → 围栏外扩展」里可以改。\n" +
          "· welink 自己也有一个能打卡的范围。如果你不在它的范围内，这次会打不上（记录里会写「打卡失败」）；" +
          "等你走进它的范围后，进出围栏或连上公司 WiFi 时会再自动打一次。\n" +
          "· 围栏只用来判断「到没到公司」；固定时间打卡看的是围栏 + 外扩范围。\n" +
          "· 编辑围栏时，地图上那圈淡色范围就是这个范围（缩小地图能看到完整一圈）。",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}

private const val MAX_FENCES = 5
