package com.hepburn.autodaka.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 按风格的字号生成字阶：标题、分节标题和正文的字号随风格变。数字一律等宽。 */
fun typography(style: Style): Typography {
  fun t(size: Int, weight: FontWeight, tabular: Boolean = false, font: FontFamily = FontFamily.Default) = TextStyle(
    fontFamily = font,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size + 8).sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = if (tabular) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
  )

  val body = style.body
  val small = body - 2
  // 等宽字体只给数字标签用（记录页的时间等）；正文是中文夹数字，套等宽会让中文也变松
  val figureFont = if (style.monoFigures) FontFamily.Monospace else FontFamily.Default
  return Typography(
    headlineSmall = t(style.title, FontWeight.SemiBold),
    titleLarge = t(style.title - 4, FontWeight.SemiBold),
    titleMedium = t(style.section, FontWeight.SemiBold),
    titleSmall = t(body + 1, FontWeight.Medium),
    bodyLarge = t(body + 2, FontWeight.Normal),
    bodyMedium = t(body, FontWeight.Normal),
    bodySmall = t(small, FontWeight.Normal),
    labelLarge = t(body, FontWeight.Medium),
    labelMedium = t(small, FontWeight.Medium, tabular = true, font = figureFont),
    labelSmall = t(small - 1, FontWeight.Medium, tabular = true, font = figureFont),
  )
}
