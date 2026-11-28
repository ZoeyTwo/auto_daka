package com.hepburn.autodaka.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.AnimatedPageHost
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForPx

/** 设置入口页的二级页面。 */
private object Page {
  const val TRIGGER = "trigger"
  const val SCHEDULE = "schedule"
  const val SECURITY = "security"
  const val LAUNCH = "launch"
  const val APPEARANCE = "appearance"
  const val TEST = "test"
  const val ABOUT = "about"
}

@Composable
fun SettingsScreen(onOpenHelp: () -> Unit, onStyleChanged: () -> Unit) {
  var page by rememberSaveable { mutableStateOf("hub") }

  BackHandler(enabled = page != "hub") { page = "hub" }

  // hub ↔ 二级页做整页推入 / 滑出，不再瞬间切换
  AnimatedPageHost(targetState = page, depth = { if (it == "hub") 0 else 1 }) { current ->
    when (current) {
      Page.TRIGGER -> TriggerParamsPage(onBack = { page = "hub" })
      Page.SCHEDULE -> SchedulePage(onBack = { page = "hub" })
      Page.SECURITY -> SecurityPage(onBack = { page = "hub" })
      Page.LAUNCH -> LaunchIntentPage(onBack = { page = "hub" })
      Page.APPEARANCE -> AppearancePage(
        onBack = { page = "hub" },
        onStyleChanged = onStyleChanged,
      )
      Page.TEST -> TestPage(onBack = { page = "hub" })
      Page.ABOUT -> AboutPage(onBack = { page = "hub" }, onOpenHelp = onOpenHelp)
      else -> SettingsHub(onOpenHelp = onOpenHelp, onNavigate = { page = it })
    }
  }
}

private data class HubItem(
  val key: String,
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
)

private data class HubGroup(val title: String, val items: List<HubItem>)

private val hubGroups = listOf(
  HubGroup(
    title = "自动打卡",
    items = listOf(
      HubItem(Page.TRIGGER, "触发参数", "防抖、冷却、去重与打卡重试", Icons.Filled.Tune),
      HubItem(Page.SCHEDULE, "时间与固定打卡", "时间窗口、固定时间、围栏外范围", Icons.Filled.Schedule),
      HubItem(Page.LAUNCH, "打卡入口", "welink 启动参数、测试启动", Icons.Filled.OpenInNew),
    ),
  ),
  HubGroup(
    title = "解锁与安全",
    items = listOf(
      HubItem(Page.SECURITY, "锁屏 PIN", "自动点亮并解锁屏幕所需的 PIN", Icons.Filled.Lock),
    ),
  ),
  HubGroup(
    title = "个性化",
    items = listOf(
      HubItem(Page.APPEARANCE, "外观", "8 套主题、壁纸与液态玻璃", Icons.Filled.Palette),
    ),
  ),
  HubGroup(
    title = "其他",
    items = listOf(
      HubItem(Page.TEST, "测试", "完整走一次点亮 → 解锁 → 打卡", Icons.Filled.PlayCircle),
      HubItem(Page.ABOUT, "关于", "版本、更新与 GitHub", Icons.Filled.Info),
    ),
  ),
)

@Composable
private fun SettingsHub(onOpenHelp: () -> Unit, onNavigate: (String) -> Unit) {
  val scrollState = rememberScrollState()
  ImmersivePage(
    scrollProgress = { headerProgressForPx(scrollState.value) },
    header = {
      ImmersiveHeader(
        title = "设置",
        subtitle = "自动打卡、外观与帮助",
        actions = {
          TextButton(onClick = onOpenHelp) {
            Icon(
              Icons.Filled.HelpOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text("使用说明")
          }
        },
      )
    },
  ) { topInset ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(scrollState)
        .padding(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      hubGroups.forEach { group ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = group.title,
            modifier = Modifier.padding(start = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          GlassCard(Modifier.fillMaxWidth()) {
            Column {
              group.items.forEachIndexed { index, item ->
                HubRow(
                  item = item,
                  showDivider = index != group.items.lastIndex,
                  onClick = { onNavigate(item.key) },
                )
              }
            }
          }
        }
      }
      Text(
        text = "全勤 1.3.1 · 数据仅保存在本机，不上传、不接入统计或崩溃上报。",
        modifier = Modifier.padding(start = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(2.dp))
    }
  }
}

@Composable
private fun HubRow(item: HubItem, showDivider: Boolean, onClick: () -> Unit) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    androidx.compose.foundation.layout.Box(
      modifier = Modifier
        .size(36.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = item.icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(19.dp),
      )
    }
    Spacer(Modifier.size(12.dp))
    Column(Modifier.weight(1f)) {
      Text(item.title, style = MaterialTheme.typography.titleMedium)
      Text(
        item.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      Icons.Filled.ChevronRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
  if (showDivider) {
    HorizontalDivider(
      modifier = Modifier.padding(start = 62.dp, end = 12.dp),
      thickness = 0.5.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
  }
}

/** 所有二级设置页共用的壳：透明顶栏 + 返回键 + 可滚动内容。 */
@Composable
internal fun SettingsPageScaffold(
  title: String,
  onBack: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  BackHandler(onBack = onBack)
  val scrollState = rememberScrollState()
  ImmersivePage(
    scrollProgress = { headerProgressForPx(scrollState.value) },
    header = { ImmersiveHeader(title = title, onBack = onBack) },
  ) { topInset ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(scrollState)
        .padding(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      content()
      Spacer(Modifier.height(2.dp))
    }
  }
}

/** 二级页里的玻璃卡片，统一标题与内边距。 */
@Composable
internal fun SettingsCard(
  title: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  GlassCard(Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      content()
    }
  }
}
