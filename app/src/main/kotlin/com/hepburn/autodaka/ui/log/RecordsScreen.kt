package com.hepburn.autodaka.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hepburn.autodaka.log.LogEntry
import com.hepburn.autodaka.log.TriggerLogStore
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.LedgerAccent
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForList
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dayFormat = SimpleDateFormat("MM-dd", Locale.CHINA)
private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.CHINA)
private val fileStamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.CHINA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen() {
  val context = LocalContext.current
  val store = remember { TriggerLogStore(context) }
  var entries by remember { mutableStateOf(store.recent(200)) }
  var refresh by remember { mutableStateOf(0) }
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        entries = store.recent(200)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  @Suppress("UNUSED_EXPRESSION") refresh

  LaunchedEffect(refresh) { entries = store.recent(200) }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(snackbar) },
  ) { pad ->
    val listState = rememberLazyListState()
    ImmersivePage(
      modifier = Modifier.padding(pad),
      scrollProgress = { headerProgressForList(listState) },
      header = {
        ImmersiveHeader(
          title = "记录",
          subtitle = "每一次触发的完整过程",
          actions = {
            TextButton(onClick = {
              val name = "autodaka-log-${fileStamp.format(Date())}.json"
              val msg = store.saveToDownloads(name, "application/json", store.exportJson())
              scope.launch { snackbar.showSnackbar(msg) }
            }) { Text("JSON") }
            TextButton(onClick = {
              val name = "autodaka-log-${fileStamp.format(Date())}.csv"
              val msg = store.saveToDownloads(name, "text/csv", store.exportCsv())
              scope.launch { snackbar.showSnackbar(msg) }
            }) { Text("CSV") }
            TextButton(onClick = {
              store.clear()
              refresh++
            }) { Text("清空") }
          },
        )
      },
    ) { topInset ->
      if (entries.isEmpty()) {
        Column(
          Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = topInset),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text("还没有触发记录", style = MaterialTheme.typography.titleMedium)
          Text("满足触发条件后，这里会显示每一步结果", style = MaterialTheme.typography.bodyMedium)
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, top = topInset, end = 16.dp, bottom = 16.dp
          ),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(entries, key = { it.id }) { entry -> LogRow(entry) }
        }
      }
    }
  }
}

@Composable
private fun LogRow(entry: LogEntry) {
  GlassCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          "${dayFormat.format(Date(entry.time))} ${timeFormat.format(Date(entry.time))}",
          style = MaterialTheme.typography.labelMedium,
          modifier = Modifier.weight(1f),
        )
        Text(
          sourceLabel(entry.source),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        "${entry.stage} · ${entry.result}",
        style = MaterialTheme.typography.bodyMedium,
        color = if (entry.result == "成功") LedgerAccent
        else MaterialTheme.colorScheme.onSurface,
      )
      if (entry.detail.isNotBlank()) {
        Text(entry.detail, style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}

private fun sourceLabel(source: String): String = when (source) {
  "WIFI_CONNECT" -> "WiFi 连接"
  "WIFI_DISCONNECT" -> "WiFi 断开"
  "GEOFENCE_ENTER" -> "进入围栏"
  "GEOFENCE_EXIT" -> "离开围栏"
  "FIXED_TIME" -> "固定时间"
  "TEST" -> "手动测试"
  else -> source
}