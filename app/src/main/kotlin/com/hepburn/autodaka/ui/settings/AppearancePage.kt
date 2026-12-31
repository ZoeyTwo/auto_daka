package com.hepburn.autodaka.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.theme.CardLook
import com.hepburn.autodaka.ui.theme.LedgerAccent
import com.hepburn.autodaka.ui.theme.Palettes
import com.hepburn.autodaka.ui.theme.Style
import com.hepburn.autodaka.ui.theme.UiPrefs

/** 外观：先选风格（版式 + 基础色），再选强调色。改动立即写入偏好并通过 onStyleChanged 通知根节点。 */
@Composable
internal fun AppearancePage(onBack: () -> Unit, onStyleChanged: () -> Unit) {
  val context = LocalContext.current
  var style by remember { mutableStateOf(UiPrefs.style(context)) }
  var accent by remember { mutableStateOf(UiPrefs.accent(context)) }

  SettingsPageScaffold(title = "外观", onBack = onBack) {
    SettingsCard("风格") {
      Text(
        "每一套的版式、圆角、按钮和导航都不一样；深色风格固定为深色。",
        style = MaterialTheme.typography.bodySmall,
      )
      Style.all.forEach { s ->
        StyleTile(
          style = s,
          selected = s.id == style.id,
          onClick = {
            style = s
            UiPrefs.saveStyle(context, s)
            onStyleChanged()
          },
        )
      }
    }

    SettingsCard("强调色") {
      Text(
        "用在状态标记、带颜色的按钮和导航上。",
        style = MaterialTheme.typography.bodySmall,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        UiPrefs.accents.forEach { argb ->
          val selected = accent == argb
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(Color(argb))
              .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                  MaterialTheme.colorScheme.onSurface
                } else {
                  MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape,
              )
              .clickable {
                accent = argb
                UiPrefs.saveAccent(context, argb)
                onStyleChanged()
              },
            contentAlignment = Alignment.Center,
          ) {
            if (selected) {
              Icon(
                Icons.Filled.Check,
                contentDescription = "已选择",
                tint = if (style.dark) Color.Black else Color.White,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
        // 「不选」= 用风格自带的默认色
        TextButton(onClick = {
          accent = null
          UiPrefs.clearAccent(context)
          onStyleChanged()
        }) { Text("跟随风格默认") }
      }
    }
  }
}

/**
 * 一行风格样张：左边按这套风格自己的颜色画「底色 + 一张卡片 + 一枚主按钮」，
 * 圆角、卡片画法、按钮颜色都和真实界面一致；右边是名字和一句说明。
 */
@Composable
private fun StyleTile(style: Style, selected: Boolean, onClick: () -> Unit) {
  val p = Palettes.getValue(style.id)
  val dark = style.dark
  val accent = p.accentDefault
  val text = p.text
  // 卡片颜色按画法取：带描边 / 灰面板 / 更亮一级 / 更深一级
  val cardColor = when (style.card) {
    CardLook.BORDERED -> p.surface
    CardLook.TONAL -> p.raised
    CardLook.LIFTED -> p.raised
    CardLook.SUNK -> p.surface
  }
  val cardShape = RoundedCornerShape(style.cardRadius)
  val buttonColor = when {
    style.invertedPrimary -> Color.White
    style.accentPrimary -> accent
    else -> text
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .border(
        // 选中项用强调色细边 + 对勾；用正文色的话是一条很重的黑框
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) {
          LedgerAccent
        } else {
          MaterialTheme.colorScheme.outlineVariant
        },
        shape = MaterialTheme.shapes.large,
      )
      .clickable(onClick = onClick)
      .padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(width = 116.dp, height = 64.dp)
        .clip(RoundedCornerShape(style.cardRadius.coerceAtMost(12.dp)))
        .background(p.ground)
        .padding(8.dp),
    ) {
      Box(
        Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(cardShape)
          .background(cardColor)
          .then(
            if (style.card == CardLook.BORDERED) Modifier.border(1.dp, p.border, cardShape) else Modifier,
          )
          .padding(horizontal = 8.dp, vertical = 7.dp),
      ) {
        // 主按钮
        Box(
          Modifier
            .width(40.dp)
            .height(16.dp)
            .clip(RoundedCornerShape(style.controlRadius))
            .background(buttonColor),
        )
        // 两行「文字」
        Column(
          Modifier.padding(start = 50.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Box(Modifier.width(44.dp).height(5.dp).background(text.copy(alpha = 0.8f), MaterialTheme.shapes.extraSmall))
          Box(Modifier.width(30.dp).height(5.dp).background(text.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall))
        }
      }
    }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
      Text(style.label, style = MaterialTheme.typography.titleSmall)
      Text(
        styleNote(style),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (selected) {
      Icon(
        Icons.Filled.Check,
        contentDescription = "已选择",
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

private fun styleNote(s: Style): String = when (s.id) {
  "achromatic" -> "浅色 · 黑白为主，只有状态带颜色"
  "framed_sheet" -> "浅色 · 四周一圈浅色框，内容是一张白纸"
  "accent_ladder" -> "浅色 · 一个颜色的深浅做所有层次"
  "editorial" -> "浅色 · 大圆角，灰色面板代替卡片边框"
  "pastel" -> "浅色 · 大圆角，淡色底块"
  "black_flat" -> "深色 · 纯黑底，靠明暗分层"
  else -> "深色 · 小圆角，数字用等宽字体"
}

