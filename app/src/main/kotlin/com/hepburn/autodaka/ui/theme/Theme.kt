package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * 应用主题：8 套预置配色，深浅色跟随系统。
 * 背景（渐变或壁纸）由 AppBackdrop 单独绘制，不在 Material 的 surface 上。
 */
@Composable
fun Theme(
  preset: ThemePreset = ThemePresets.all.first(),
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = remember(preset, darkTheme) {
    if (darkTheme) preset.darkScheme() else preset.lightScheme()
  }
  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
