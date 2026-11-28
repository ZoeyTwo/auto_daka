package com.hepburn.autodaka.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.hepburn.autodaka.ui.theme.AppBackdrop
import com.hepburn.autodaka.ui.theme.Theme
import com.hepburn.autodaka.ui.theme.ThemePreset
import com.hepburn.autodaka.ui.theme.ThemePresets
import com.hepburn.autodaka.ui.theme.UiPrefs

/**
 * 界面根节点：读取 UI 偏好 → 套主题 → 画背景 → 放主界面。
 * 外观页改动后通过 onStyleChanged 增加版本号，让这里重新读取偏好并即时生效。
 */
@Composable
fun AppRoot() {
  val context = LocalContext.current
  val dark = isSystemInDarkTheme()
  var styleVersion by remember { mutableIntStateOf(0) }

  val preset: ThemePreset = remember(styleVersion) {
    ThemePresets.byId(UiPrefs.themePreset(context)) ?: ThemePresets.all.first()
  }
  val glassEnabled = remember(styleVersion) { UiPrefs.glassEnabled(context) }
  val glassIntensity = remember(styleVersion) { UiPrefs.glassIntensity(context) }
  val cardOpacity = remember(styleVersion) { UiPrefs.cardOpacity(context) }
  val wallpaperPath = remember(styleVersion) { UiPrefs.wallpaperPath(context) }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = context.findActivity()?.window ?: return@SideEffect
      WindowCompat.getInsetsController(window, view).apply {
        // 背景已由 AppBackdrop 保证亮度，系统栏图标跟随深浅色即可
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
      }
    }
  }

  Theme(preset = preset, darkTheme = dark) {
    AppBackdrop(
      preset = preset,
      dark = dark,
      wallpaperPath = wallpaperPath,
      glassEnabled = glassEnabled,
      intensity = glassIntensity,
      cardOpacity = cardOpacity,
    ) {
      AppScaffold(onStyleChanged = { styleVersion++ })
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
