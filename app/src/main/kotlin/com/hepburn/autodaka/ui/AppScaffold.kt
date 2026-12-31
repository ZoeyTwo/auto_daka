package com.hepburn.autodaka.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.geofence.GeofenceListScreen
import com.hepburn.autodaka.ui.help.HelpScreen
import com.hepburn.autodaka.ui.log.RecordsScreen
import com.hepburn.autodaka.ui.permissions.PermissionScreen
import com.hepburn.autodaka.ui.settings.SettingsScreen
import com.hepburn.autodaka.ui.theme.CardLook
import com.hepburn.autodaka.ui.theme.LocalStyle
import com.hepburn.autodaka.ui.theme.NavMark
import com.hepburn.autodaka.ui.theme.accentSoft
import com.hepburn.autodaka.ui.wifi.WifiScreen

/** 二级全屏页（如围栏编辑）可以把底部导航栏收起来。 */
val LocalNavBarVisible = compositionLocalOf { mutableStateOf(true) }

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
  NavItem("状态", Icons.Filled.Home),
  NavItem("围栏", Icons.Filled.LocationOn),
  NavItem("WiFi", Icons.Filled.Wifi),
  NavItem("记录", Icons.Filled.List),
  NavItem("设置", Icons.Filled.Settings),
)

@Composable
fun AppScaffold(onStyleChanged: () -> Unit) {
  var tab by rememberSaveable { mutableIntStateOf(0) }
  var showHelp by rememberSaveable { mutableStateOf(false) }

  // 使用说明是三级页面：整屏推入，主界面（连同底部导航栏）一起向左让出来
  AnimatedPageHost(targetState = showHelp, depth = { if (it) 1 else 0 }) { help ->
    if (help) {
      HelpScreen(onBack = { showHelp = false })
    } else {
      TabScaffold(
        tab = tab,
        onTabSelected = { tab = it },
        onStyleChanged = onStyleChanged,
        onOpenHelp = { showHelp = true },
      )
    }
  }
}

@Composable
private fun TabScaffold(
  tab: Int,
  onTabSelected: (Int) -> Unit,
  onStyleChanged: () -> Unit,
  onOpenHelp: () -> Unit,
) {
  val navVisible = remember { mutableStateOf(true) }
  CompositionLocalProvider(LocalNavBarVisible provides navVisible) {
    Column(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxWidth().weight(1f)) {
        when (tab) {
          0 -> PermissionScreen()
          1 -> GeofenceListScreen()
          2 -> WifiScreen()
          3 -> RecordsScreen()
          else -> SettingsScreen(
            onOpenHelp = onOpenHelp,
            onStyleChanged = onStyleChanged,
          )
        }
      }
      // 地图编辑页收起导航栏；收起后这块高度归内容，地图铺满整屏
      if (navVisible.value) BottomNav(selected = tab, onSelect = onTabSelected)
    }
  }
}

/**
 * 底部导航栏。底色和选中标记都随风格走：
 * 短线 / 下划线 / 文字变白 / 一条强调色细线，或者一个浅色底块。
 */
@Composable
private fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
  val cs = MaterialTheme.colorScheme
  val style = LocalStyle.current
  val accent = cs.tertiary
  // 导航栏底色：卡片是「比底色深」的风格（数据终端）用底色，其余用卡片色
  val bar = if (style.card == CardLook.SUNK) cs.background else cs.surface
  val line = if (style.card == CardLook.LIFTED) cs.background else cs.outlineVariant
  Column(Modifier.background(bar).navigationBarsPadding()) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(line))
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
      navItems.forEachIndexed { index, item ->
        val active = index == selected
        val mark = style.nav
        val tint = when {
          !active -> cs.onSurfaceVariant
          mark == NavMark.INK -> Color.White
          else -> cs.onSurface
        }
        // 选中项的底块：只有「浅色底块」这一种标记有
        val pill = if (active && mark == NavMark.TINTED) accentSoft(accent, style.dark) else Color.Transparent
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(horizontal = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .background(pill)
            .clickable(role = Role.Tab) { onSelect(index) }
            .padding(top = 8.dp, bottom = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          // 选中标记在上方：短线（无彩色账本）、强调色细线（数据终端）。占固定高度，切换时图标不跳
          val topMark = when {
            !active -> Color.Transparent
            mark == NavMark.SHORT_LINE -> cs.onSurface
            mark == NavMark.ACCENT_LINE -> accent
            else -> Color.Transparent
          }
          Box(
            Modifier
              .widthIn(min = 20.dp)
              .height(2.dp)
              .background(topMark, MaterialTheme.shapes.extraSmall),
          )
          Spacer(Modifier.height(6.dp))
          Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = if (active && mark == NavMark.TINTED) accent else tint,
            modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active && mark == NavMark.TINTED) accent else tint,
          )
          // 选中标记在下方：下划线（套框白纸）
          Box(
            Modifier
              .padding(top = 4.dp)
              .widthIn(min = 20.dp)
              .height(if (active && mark == NavMark.UNDERLINE) 2.dp else 0.dp)
              .background(if (active) cs.onSurface else Color.Transparent),
          )
        }
      }
    }
  }
}

