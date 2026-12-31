package com.hepburn.autodaka.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.hepburn.autodaka.ui.theme.AppBackdrop
import com.hepburn.autodaka.ui.theme.Theme
import com.hepburn.autodaka.ui.theme.UiPrefs

/** 界面根节点：读取风格与强调色 → 套主题 → 铺底色 → 放主界面。 */
@Composable
fun AppRoot() {
  val context = LocalContext.current
  var styleVersion by remember { mutableIntStateOf(0) }

  val style = remember(styleVersion) { UiPrefs.style(context) }
  val accent = remember(styleVersion) { UiPrefs.accent(context) }
  val dark = style.dark

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = context.findActivity()?.window ?: return@SideEffect
      WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
      }
    }
  }

  Theme(style = style, accent = accent?.let { Color(it) }) {
    AppBackdrop {
      AppScaffold(onStyleChanged = { styleVersion++ })
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
