package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 当前界面风格，由 [Theme] 提供；卡片、按钮、导航、标题都从这里取各自的值。 */
val LocalStyle = staticCompositionLocalOf { Style.byId(null) }

/** 强调色的浅色调：深色底上压暗，浅色底上冲淡，给「同一色系的底块」用。 */
fun accentSoft(accent: Color, dark: Boolean): Color = if (dark) {
  Color(red = accent.red * 0.16f, green = accent.green * 0.16f, blue = accent.blue * 0.16f)
} else {
  Color(
    red = accent.red * 0.14f + 0.86f,
    green = accent.green * 0.14f + 0.86f,
    blue = accent.blue * 0.14f + 0.86f,
  )
}

/**
 * 应用主题：风格决定版式和基础色，配色决定强调色。
 * 明暗跟风格走（深色风格始终是深色），不跟随系统。
 */
@Composable
fun Theme(
  style: Style = Style.byId(null),
  accent: Color? = null,
  content: @Composable () -> Unit,
) {
  val p = Palettes.getValue(style.id)
  val dark = style.dark
  val accent = accent ?: p.accentDefault
  val accentSoft = accentSoft(accent, dark)

  val scheme = remember(style, accent) { scheme(style, p, accent, accentSoft) }
  val shapes = remember(style) {
    Shapes(
      extraSmall = RoundedCornerShape(4.dp),
      small = RoundedCornerShape(style.controlRadius),
      medium = RoundedCornerShape(style.cardRadius),
      large = RoundedCornerShape(style.cardRadius),
      // 主按钮的形状：药丸按钮的风格给全圆角，其余和控件圆角一致
      extraLarge = RoundedCornerShape(style.buttonRadius),
    )
  }
  MaterialTheme(
    colorScheme = scheme,
    typography = typography(style),
    shapes = shapes,
  ) {
    CompositionLocalProvider(LocalStyle provides style) { content() }
  }
}

private fun scheme(style: Style, p: Palette, accent: Color, soft: Color): ColorScheme {
  val dark = style.dark
  val ink = p.text
  val onDark = Color(0xFF0A0A0A)
  // 实心主按钮：多数风格是近黑；用强调色的风格直接取强调色；纯黑扁平反过来（白底黑字）
  val primary = when {
    style.invertedPrimary -> Color.White
    style.accentPrimary -> accent
    else -> ink
  }
  val onPrimary = if (style.invertedPrimary || dark) onDark else Color.White
  // 强调色上的文字：浅色风格用白，深色风格用黑
  val onTertiary = if (dark) onDark else Color.White

  return if (dark) {
    darkColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = soft,
      onPrimaryContainer = ink,
      secondary = p.muted,
      onSecondary = onDark,
      secondaryContainer = p.raised,
      onSecondaryContainer = ink,
      tertiary = accent,
      onTertiary = onTertiary,
      tertiaryContainer = soft,
      onTertiaryContainer = ink,
      error = p.negative,
      background = p.ground,
      onBackground = ink,
      surface = p.surface,
      onSurface = ink,
      surfaceVariant = p.raised,
      onSurfaceVariant = p.muted,
      outline = p.muted,
      outlineVariant = p.border,
      surfaceDim = p.ground,
      surfaceBright = p.raised,
      surfaceContainerLowest = p.ground,
      surfaceContainerLow = p.ground,
      surfaceContainer = p.raised,
      surfaceContainerHigh = p.raised,
      surfaceContainerHighest = p.raised,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = soft,
      onPrimaryContainer = ink,
      secondary = p.muted,
      onSecondary = Color.White,
      secondaryContainer = p.raised,
      onSecondaryContainer = ink,
      tertiary = accent,
      onTertiary = onTertiary,
      tertiaryContainer = soft,
      onTertiaryContainer = ink,
      error = p.negative,
      background = p.ground,
      onBackground = ink,
      surface = p.surface,
      onSurface = ink,
      surfaceVariant = p.raised,
      onSurfaceVariant = p.muted,
      outline = p.muted,
      outlineVariant = p.border,
      surfaceDim = p.raised,
      surfaceBright = p.surface,
      surfaceContainerLowest = p.surface,
      surfaceContainerLow = p.raised,
      surfaceContainer = p.raised,
      surfaceContainerHigh = p.raised,
      surfaceContainerHighest = p.raised,
    )
  }
}
