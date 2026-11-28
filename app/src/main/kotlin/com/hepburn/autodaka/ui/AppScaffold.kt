package com.hepburn.autodaka.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.geofence.GeofenceListScreen
import com.hepburn.autodaka.ui.help.HelpScreen
import com.hepburn.autodaka.ui.log.RecordsScreen
import com.hepburn.autodaka.ui.permissions.PermissionScreen
import com.hepburn.autodaka.ui.settings.SettingsScreen
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.GlassIntensity
import com.hepburn.autodaka.ui.theme.LocalBackdropPainter
import com.hepburn.autodaka.ui.theme.LocalGlassStyle
import com.hepburn.autodaka.ui.wifi.WifiScreen

/** 二级全屏页（如围栏编辑）可以把底部胶囊收起来。 */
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

  // 使用说明是三级页面：整屏推入，主界面（连同底部胶囊）一起向左让出来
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
  // 内容铺满全屏、列表可以滚到胶囊下面；胶囊只是浮在上面的一层
  val navVisible = remember { mutableStateOf(true) }
  // 导航胶囊的材质跟着「液态玻璃」开关和强度档位走：开=玻璃，关=半透明磨砂
  val glassStyle = LocalGlassStyle.current
  val glassOn = glassStyle.enabled
  val glassDark = glassStyle.dark
  val navBounds = remember { mutableStateOf(Rect.Zero) }
  val fadePx = with(LocalDensity.current) { 26.dp.toPx() }
  val navSlidePx = with(LocalDensity.current) { 48.dp.roundToPx() }
  val paintBackdrop = LocalBackdropPainter.current
  // 胶囊出现 / 收起的进度。胶囊底下那层「内容渐隐」也跟着一起淡：
  // 只让胶囊淡出而渐隐层瞬间消失的话，底部会闪一下。
  // 这里用 State 直接读值，动画只在绘制阶段生效，不用每帧重组整页。
  val navAlpha = animateFloatAsState(
    targetValue = if (navVisible.value) 1f else 0f,
    animationSpec = tween(durationMillis = if (navVisible.value) 220 else 160),
    label = "navAlpha",
  )
  CompositionLocalProvider(LocalNavBarVisible provides navVisible) {
    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize()) {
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
      // 胶囊底下垫的是"页面背景 + 上缘渐隐"：滚动内容接近胶囊时柔和地溶进背景，
      // 到胶囊上沿已经完全不透明。真机做不了内容实时模糊（RenderEffect 套在绘制层上
      // 不生效，错位叠加又必然出重影），这样处理后胶囊底下是干净的背景，不会透出半截文字。
      Box(
        Modifier
          .fillMaxSize()
          .drawBehind {
            val bounds = navBounds.value
            val maskAlpha = navAlpha.value
            if (maskAlpha <= 0.01f || bounds.width <= 0f) return@drawBehind
            val top = bounds.top - fadePx
            // 铺底一直散到胶囊里 52% 高度才盖实：胶囊上沿还留一点点透，
            // 滚过去的内容隐隐约约，才有"玻璃条浮在内容上"的感觉；
            // 但只透一点点（底色压到 0.78），文字不会读得清，也就不会和图标、标签打架。
            val settle = bounds.top + bounds.height * 0.52f
            // 通栏铺到屏幕底：如果只在胶囊宽度内铺，渐隐区的左右边缘会在内容上留下
            // 一道可见的弧线；铺满宽度后左右边界落在屏幕外，只剩下方自然渐隐。
            drawContext.canvas.saveLayer(Rect(0f, top, size.width, size.height), Paint())
            paintBackdrop()
            drawRect(
              brush = Brush.verticalGradient(
                0f to Color.Transparent,
                ((bounds.top - top) / (settle - top)) to
                  Color.Black.copy(alpha = 0.78f * maskAlpha),
                1f to Color.Black.copy(alpha = maskAlpha),
                startY = top,
                endY = settle,
              ),
              blendMode = BlendMode.DstIn,
            )
            drawContext.canvas.restore()
          },
      )
      // 胶囊整体淡入淡出 + 轻微上滑：打开地图编辑页时它收下去，不会再是硬切。
      AnimatedVisibility(
        visible = navVisible.value,
        enter = fadeIn(tween(durationMillis = 180)) +
          slideInVertically(tween(durationMillis = 260)) { navSlidePx },
        exit = fadeOut(tween(durationMillis = 140)) +
          slideOutVertically(tween(durationMillis = 200)) { navSlidePx },
      ) {
        Box(Modifier.fillMaxSize()) {
          // 胶囊的投影单独画：只落在胶囊外侧（内侧用 Difference 裁掉），
          // 这样有立体感，又不会像 Modifier.shadow 那样透过半透明底色把胶囊内部压暗。
          Box(
            Modifier
              .fillMaxSize()
              .drawBehind { drawCapsuleShadow(navBounds.value) },
          )
          FloatingNavCapsule(
            selected = tab,
            onSelect = onTabSelected,
            glassOn = glassOn,
            glassDark = glassDark,
            glassIntensity = glassStyle.intensity,
            onBounds = { navBounds.value = it },
            modifier = Modifier.align(Alignment.BottomCenter),
          )
        }
      }
    }
  }
}

/**
 * 胶囊的柔和投影，只画在胶囊外侧。
 *
 * 做法是把画布裁成「胶囊形状以外」，再由外向里叠若干层半透明圆角矩形：
 * 越靠里叠得越多、越深，往外逐渐消失，看起来就是一圈柔和的暗边。
 * 为什么不直接用 Modifier.shadow：胶囊底色是半透明的，投影会从底下透出来，
 * 把胶囊中部压暗、边缘反而更亮（会形成"文字下方一条白横纹"）。
 */
private fun DrawScope.drawCapsuleShadow(bounds: Rect) {
  if (bounds.width <= 0f || bounds.height <= 0f) return
  val radius = 30.dp.toPx()
  // 投影整体略向下，胶囊才像"浮"在内容上
  val dropY = 3.dp.toPx()
  val layers = 12
  val step = 1.3.dp.toPx()
  val path = Path().apply {
    addRoundRect(
      RoundRect(
        left = bounds.left,
        top = bounds.top,
        right = bounds.right,
        bottom = bounds.bottom,
        radiusX = radius,
        radiusY = radius,
      )
    )
  }
  clipPath(path, ClipOp.Difference) {
    for (i in layers downTo 1) {
      val grow = i * step
      // 单层很淡，叠起来在内圈约 0.13，往外逐层减少
      val alpha = 0.024f * (1f - i.toFloat() / (layers + 1))
      drawRoundRect(
        color = Color.Black.copy(alpha = alpha),
        topLeft = Offset(bounds.left - grow, bounds.top + dropY - grow),
        size = Size(bounds.width + grow * 2, bounds.height + grow * 2),
        cornerRadius = CornerRadius(radius + grow, radius + grow),
      )
    }
  }
}

/** 悬浮胶囊导航：磨砂玻璃 + 选中项胶囊高光，浮在背景上而不是贴底的实心色块。 */
@Composable
private fun FloatingNavCapsule(
  selected: Int,
  onSelect: (Int) -> Unit,
  glassOn: Boolean,
  glassDark: Boolean,
  glassIntensity: GlassIntensity,
  onBounds: (Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlassCard(
      modifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { onBounds(it.boundsInRoot()) },
      shape = RoundedCornerShape(30.dp),
      prominent = true,
      // 底下垫的是"页面背景 + 上缘渐隐"（见 AppScaffold 里那层绘制），
      // 所以底色可以放得很淡：开玻璃时像 iOS 的玻璃条，关玻璃时略厚一点。
      // 开玻璃时跟着强度档位走，三档在导航条上也能看出差别。
      surfaceAlpha = if (glassOn) {
        when (glassIntensity) {
          GlassIntensity.LIGHT -> if (glassDark) 0.62f else 0.54f
          GlassIntensity.STANDARD -> if (glassDark) 0.46f else 0.36f
          GlassIntensity.STRONG -> if (glassDark) 0.30f else 0.22f
        }
      } else {
        if (glassDark) 0.66f else 0.56f
      },
      // 不再叠壁纸采样，免得和底座那层背景对不上
      allowBackdrop = false,
      // 不能加投影：胶囊底色是半透明的，投影会从底下透出来把胶囊中部压暗，
      // 边缘（阴影衰减处）反而更亮，看着就是"内部颜色不统一 + 文字下方一条白横纹"。
      shadowDp = 0.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(6.dp),
      ) {
        navItems.forEachIndexed { index, item ->
          val active = index == selected
          val itemBg by animateColorAsState(
            targetValue = if (active) {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
              Color.Transparent
            },
            animationSpec = tween(durationMillis = 200),
            label = "navItemBg",
          )
          val iconTint by animateColorAsState(
            targetValue = if (active) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            label = "navItemTint",
          )
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(24.dp))
              .background(itemBg)
              .clickable { onSelect(index) }
              .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = item.icon,
              contentDescription = null,
              tint = iconTint,
              modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = item.label,
              style = MaterialTheme.typography.labelSmall,
              color = iconTint,
            )
          }
        }
      }
    }
  }
}
