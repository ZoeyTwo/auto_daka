package com.hepburn.autodaka.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** 纯 UI 偏好，和打卡配置分开存。设置页改动后通过 AppRoot 的版本号触发重新读取。 */
object UiPrefs {

  private const val PREFS = "ui_settings"

  private fun prefs(context: Context) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  /** 界面风格：决定版式和基础色。 */
  fun style(context: Context): Style = Style.byId(prefs(context).getString("style", null))

  fun saveStyle(context: Context, style: Style) {
    prefs(context).edit().putString("style", style.id).apply()
  }

  /**
   * 强调色（ARGB）。没选过时返回 null，用风格自带的默认色。
   * 旧版本把这套偏好存成 8 个「主题」的 id，这里把旧 id 换算成对应的颜色，用户原来的选择不丢。
   */
  fun accent(context: Context): Long? {
    val prefs = prefs(context)
    if (prefs.contains("accent")) return prefs.getLong("accent", 0L)
    return LegacyAccents[prefs.getString("theme_preset", null)]
  }

  fun saveAccent(context: Context, argb: Long) {
    prefs(context).edit().putLong("accent", argb).apply()
  }

  fun clearAccent(context: Context) {
    prefs(context).edit().remove("accent").apply()
  }

  private val LegacyAccents = mapOf(
    "fog_blue" to 0xFF1F5FA8L, "celadon" to 0xFF2A7455L, "indigo" to 0xFF3F55A8L,
    "amber" to 0xFF9A6412L, "rouge" to 0xFFA63F52L, "wisteria" to 0xFF6E4E9EL,
    "sea_salt" to 0xFF1F7278L, "graphite" to 0xFF4A525CL,
  )

  /** 外观页可选的强调色：8 个旧配色的颜色，加上每套风格的默认色（去重）。 */
  val accents: List<Long> = (LegacyAccents.values + Palettes.values.map { it.accentDefault.toArgb().toLong() })
    .distinct()

  fun Long.toColor(): Color = Color(this.toULong() shl 32)
}
