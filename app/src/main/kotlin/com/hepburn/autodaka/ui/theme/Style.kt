package com.hepburn.autodaka.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 导航栏选中项的标记方式。 */
enum class NavMark { SHORT_LINE, UNDERLINE, TINTED, INK, ACCENT_LINE }

/** 卡片的画法。 */
enum class CardLook {
  /** 白色 + 1px 细边（无彩色账本、强调色阶梯、淡彩消费）。 */
  BORDERED,
  /** 灰色面板，无描边（编辑式问候）。 */
  TONAL,
  /** 比底色亮一级，无描边（纯黑扁平）。 */
  LIFTED,
  /** 比底色更深一级，带投影（数据终端）。 */
  SUNK,
}

/**
 * 一套界面风格：颜色和版式一起定，所以切换风格换掉的是整个观感，不只是配色。
 * 七套都来自 taste-skill 的 app 风格库，圆角、字号、按钮和导航的做法照搬库里那一套。
 */
data class Style(
  val id: String,
  val label: String,
  val dark: Boolean,
  val cardRadius: Dp,
  val controlRadius: Dp,
  val body: Int,
  val section: Int,
  val title: Int,
  /** true：实心主按钮是近黑色；false：用强调色。 */
  val inkPrimary: Boolean,
  val card: CardLook,
  val nav: NavMark,
  /** 实心主按钮的圆角：22dp 即药丸形。 */
  val buttonRadius: Dp,
  /** 标题栏到内容的距离。卡片大、圆角软的风格留白多，紧凑的风格留白少。 */
  val headerGap: Dp,
  /** 数字（时间、次数、距离）用等宽字体（数据终端、套框白纸）。 */
  val monoFigures: Boolean = false,
  /** true：卡面比底色更淡、无描边，靠一级色阶分层（套框白纸）；其余风格的描边卡片按 [card] 画。 */
  val flatCard: Boolean = false,
) {
  /** 实心主按钮是否用近黑色（纯黑扁平反过来：白底黑字）。 */
  val invertedPrimary: Boolean = dark && inkPrimary
  val accentPrimary: Boolean = !inkPrimary

  companion object {
    val all: List<Style> = listOf(
      Style(
        "achromatic", "无彩色账本", false, 8.dp, 6.dp, 14, 16, 24,
        inkPrimary = true, card = CardLook.BORDERED, nav = NavMark.SHORT_LINE, buttonRadius = 6.dp, headerGap = 16.dp),
      Style(
        "framed_sheet", "套框白纸", false, 8.dp, 6.dp, 14, 16, 22,
        inkPrimary = true, card = CardLook.BORDERED, nav = NavMark.UNDERLINE, buttonRadius = 6.dp, headerGap = 20.dp, flatCard = true, monoFigures = true),
      Style(
        "accent_ladder", "强调色阶梯", false, 8.dp, 6.dp, 14, 18, 32,
        inkPrimary = false, card = CardLook.BORDERED, nav = NavMark.TINTED, buttonRadius = 6.dp, headerGap = 20.dp),
      Style(
        "editorial", "编辑式问候", false, 22.dp, 22.dp, 14, 14, 28,
        inkPrimary = false, card = CardLook.TONAL, nav = NavMark.TINTED, buttonRadius = 22.dp, headerGap = 24.dp),
      Style(
        "pastel", "淡彩消费", false, 20.dp, 10.dp, 15, 20, 28,
        inkPrimary = false, card = CardLook.BORDERED, nav = NavMark.TINTED, buttonRadius = 10.dp, headerGap = 24.dp),
      Style(
        "black_flat", "纯黑扁平", true, 20.dp, 22.dp, 14, 16, 20,
        inkPrimary = true, card = CardLook.LIFTED, nav = NavMark.INK, buttonRadius = 22.dp, headerGap = 18.dp),
      Style(
        "terminal", "数据终端", true, 6.dp, 22.dp, 13, 20, 26,
        inkPrimary = false, card = CardLook.SUNK, nav = NavMark.ACCENT_LINE, buttonRadius = 22.dp, headerGap = 12.dp, monoFigures = true),
    )

    fun byId(id: String?): Style = all.firstOrNull { it.id == id } ?: all.first()
  }
}
