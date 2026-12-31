package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 卡片：画法随当前风格走（见 [CardLook]）。
 * 地图编辑页浮在地图上，用 [surfaceAlpha] 留一点透明度。
 */
@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = MaterialTheme.shapes.medium,
  @Suppress("UNUSED_PARAMETER") allowBackdrop: Boolean = true,
  @Suppress("UNUSED_PARAMETER") prominent: Boolean = false,
  surfaceAlpha: Float? = null,
  @Suppress("UNUSED_PARAMETER") shadowDp: Dp? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val style = LocalStyle.current
  val look = style.card
  val alpha = surfaceAlpha?.coerceIn(0.92f, 1f)
  val (fill, edge, elevation) = when {
    // 套框白纸：白纸上的卡片只靠一级色阶分层，不描边
    style.flatCard -> Triple(cs.surfaceContainerLow, null, 0.dp)
    look == CardLook.BORDERED -> Triple(cs.surface, cs.outlineVariant, 0.dp)
    look == CardLook.TONAL || look == CardLook.LIFTED -> Triple(cs.surfaceContainer, null, 0.dp)
    else -> Triple(cs.surface, null, 8.dp)
  }
  Box(
    modifier
      .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.4f),
        spotColor = Color.Black.copy(alpha = 0.4f),
      )
      .clip(shape)
      .background(if (alpha == null) fill else fill.copy(alpha = alpha))
      .then(if (edge == null) Modifier else Modifier.border(1.dp, edge, shape)),
  ) {
    // 卡片自己画底色，不像 Surface 会自动给文字配色；深色风格下不设的话字会是黑色的
    CompositionLocalProvider(LocalContentColor provides cs.onSurface) { content() }
  }
}

/** 强调色：状态数据和带强调色风格的按钮、导航都用它。 */
val LedgerAccent: Color
  @Composable get() = MaterialTheme.colorScheme.tertiary
