package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 沉浸式页面头：没有顶栏底色，大标题直接压在背景上，右侧放操作按钮。
 * 根页面用更大的字号，二级页带返回箭头。
 */
@Composable
fun ImmersiveHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(
        start = if (onBack == null) 20.dp else 4.dp,
        end = 10.dp,
        top = 6.dp,
        bottom = 6.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (onBack != null) {
      IconButton(onClick = onBack) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "返回",
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(Modifier.width(4.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(
        text = title,
        style = if (onBack == null) {
          MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
        } else {
          MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
        },
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    actions()
  }
}
