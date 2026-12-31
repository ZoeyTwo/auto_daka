package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope

/** 页面底色。转场时每一页都要自己铺一遍，所以收成一个绘制函数。 */
val LocalBackdropPainter = staticCompositionLocalOf<DrawScope.() -> Unit> { {} }

/** 纯色底：离白一级，没有渐变、柔光和壁纸。 */
@Composable
fun AppBackdrop(content: @Composable () -> Unit) {
  val ground = MaterialTheme.colorScheme.background
  CompositionLocalProvider(
    LocalBackdropPainter provides { drawRect(ground) },
  ) {
    Box(Modifier.fillMaxSize().background(ground)) { content() }
  }
}
