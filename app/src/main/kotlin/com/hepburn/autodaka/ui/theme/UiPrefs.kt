package com.hepburn.autodaka.ui.theme

import android.content.Context

/** 液态玻璃强度：只影响模糊程度与底色透明度。 */
enum class GlassIntensity(val key: String, val label: String) {
  LIGHT("light", "轻"),
  STANDARD("standard", "标准"),
  STRONG("strong", "强");

  companion object {
    fun fromKey(key: String?): GlassIntensity =
      entries.firstOrNull { it.key == key } ?: STANDARD
  }
}

/**
 * 纯 UI 偏好（主题、壁纸、玻璃），和打卡配置分开存。
 * 这里不缓存状态：设置页改动后通过 AppRoot 的版本号触发重新读取。
 */
object UiPrefs {

  private const val PREFS = "ui_settings"
  const val DEFAULT_PRESET = "fog_blue"

  private fun prefs(context: Context) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  fun themePreset(context: Context): String {
    val id = prefs(context).getString("theme_preset", DEFAULT_PRESET) ?: DEFAULT_PRESET
    return if (ThemePresets.byId(id) != null) id else DEFAULT_PRESET
  }

  fun saveThemePreset(context: Context, id: String) {
    prefs(context).edit().putString("theme_preset", id).apply()
  }

  fun glassEnabled(context: Context): Boolean =
    prefs(context).getBoolean("glass_enabled", true)

  fun saveGlassEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean("glass_enabled", enabled).apply()
  }

  fun glassIntensity(context: Context): GlassIntensity =
    GlassIntensity.fromKey(prefs(context).getString("glass_intensity", null))

  fun saveGlassIntensity(context: Context, intensity: GlassIntensity) {
    prefs(context).edit().putString("glass_intensity", intensity.key).apply()
  }

  /** 关闭液态玻璃时卡片的底色不透明度（40%–100%），用来露出背景。 */
  fun cardOpacity(context: Context): Float =
    prefs(context).getInt("card_opacity", DEFAULT_CARD_OPACITY).coerceIn(40, 100) / 100f

  fun saveCardOpacity(context: Context, percent: Int) {
    prefs(context).edit().putInt("card_opacity", percent.coerceIn(40, 100)).apply()
  }

  const val DEFAULT_CARD_OPACITY = 82

  fun wallpaperPath(context: Context): String? =
    prefs(context).getString("wallpaper_path", null)
      ?.takeIf { it.isNotBlank() && java.io.File(it).length() > 0 }

  fun saveWallpaperPath(context: Context, path: String?) {
    prefs(context).edit().apply {
      if (path == null) remove("wallpaper_path") else putString("wallpaper_path", path)
    }.apply()
  }
}
