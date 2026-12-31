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
import androidx.compose.ui.unit.dp

/**
 * 页面头：名词做标题，直接落在底色上；下面一条细线，内容滚过来时由 [ImmersivePage] 铺实底色盖住。
 * 根页面标题 24，二级页带返回箭头、标题 20。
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
        start = if (onBack == null) 16.dp else 4.dp,
        end = 8.dp,
        top = if (onBack == null) 12.dp else 4.dp,
        bottom = if (onBack == null) 10.dp else 4.dp,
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
          MaterialTheme.typography.headlineSmall
        } else {
          MaterialTheme.typography.titleLarge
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
