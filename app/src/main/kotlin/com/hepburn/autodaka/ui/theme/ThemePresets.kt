package com.hepburn.autodaka.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/**
 * 一套预置主题：主色（浅色/深色各一）＋ 背景渐变的 3 个色标。
 * 其余 Material 颜色角色由 [lightScheme] / [darkScheme] 按主色推导，保证 8 套观感一致。
 */
data class ThemePreset(
  val id: String,
  val name: String,
  val seed: Color,
  val darkSeed: Color,
  val lightBg: List<Color>,
  val darkBg: List<Color>,
)

object ThemePresets {

  val all: List<ThemePreset> = listOf(
    ThemePreset(
      id = "fog_blue", name = "雾蓝",
      seed = Color(0xFF2F6B8F), darkSeed = Color(0xFF8CCBEF),
      lightBg = listOf(Color(0xFFEEF5FB), Color(0xFFDCE9F5), Color(0xFFF1F4F8)),
      darkBg = listOf(Color(0xFF0B141C), Color(0xFF122130), Color(0xFF0D1823)),
    ),
    ThemePreset(
      id = "celadon", name = "青瓷",
      seed = Color(0xFF4C8068), darkSeed = Color(0xFF93D5B0),
      lightBg = listOf(Color(0xFFEFF6F0), Color(0xFFDFEDE4), Color(0xFFF2F5F1)),
      darkBg = listOf(Color(0xFF0C1611), Color(0xFF13231B), Color(0xFF0E1A14)),
    ),
    ThemePreset(
      id = "indigo", name = "黛蓝",
      seed = Color(0xFF4B5EA8), darkSeed = Color(0xFFAEBBFF),
      lightBg = listOf(Color(0xFFF0F2FB), Color(0xFFE0E4F6), Color(0xFFF2F3F8)),
      darkBg = listOf(Color(0xFF0D1020), Color(0xFF171A33), Color(0xFF10132A)),
    ),
    ThemePreset(
      id = "amber", name = "琥珀",
      seed = Color(0xFFA46920), darkSeed = Color(0xFFF2C077),
      lightBg = listOf(Color(0xFFFBF4E8), Color(0xFFF4E5CE), Color(0xFFF7F2E9)),
      darkBg = listOf(Color(0xFF1A1209), Color(0xFF261B10), Color(0xFF1D150C)),
    ),
    ThemePreset(
      id = "rouge", name = "胭脂",
      seed = Color(0xFFA64B5C), darkSeed = Color(0xFFF3A9B6),
      lightBg = listOf(Color(0xFFFBF0F2), Color(0xFFF4DDE2), Color(0xFFF7F1F2)),
      darkBg = listOf(Color(0xFF1D0E12), Color(0xFF2B151B), Color(0xFF231116)),
    ),
    ThemePreset(
      id = "wisteria", name = "紫藤",
      seed = Color(0xFF7653A6), darkSeed = Color(0xFFCCB0FF),
      lightBg = listOf(Color(0xFFF5F1FC), Color(0xFFE8E0F6), Color(0xFFF4F1F8)),
      darkBg = listOf(Color(0xFF140F1F), Color(0xFF1F1730), Color(0xFF171225)),
    ),
    ThemePreset(
      id = "sea_salt", name = "海盐",
      seed = Color(0xFF2C7F86), darkSeed = Color(0xFF83D8D9),
      lightBg = listOf(Color(0xFFEDF6F6), Color(0xFFDBEDEC), Color(0xFFF0F4F4)),
      darkBg = listOf(Color(0xFF0B1718), Color(0xFF112425), Color(0xFF0D1B1C)),
    ),
    ThemePreset(
      id = "graphite", name = "石墨",
      seed = Color(0xFF525A64), darkSeed = Color(0xFFBCC4CD),
      lightBg = listOf(Color(0xFFF3F4F6), Color(0xFFE4E7EA), Color(0xFFF5F6F7)),
      darkBg = listOf(Color(0xFF111315), Color(0xFF1B1E22), Color(0xFF14171A)),
    ),
  )

  fun byId(id: String): ThemePreset? = all.firstOrNull { it.id == id }

  fun gradient(preset: ThemePreset, dark: Boolean): List<Color> =
    if (dark) preset.darkBg else preset.lightBg
}

private fun Color.hueShift(degrees: Float): Color {
  val hsv = FloatArray(3)
  AndroidColor.colorToHSV(toArgb(), hsv)
  hsv[0] = (hsv[0] + degrees + 360f) % 360f
  return Color(AndroidColor.HSVToColor(hsv))
}

private fun blend(a: Color, b: Color, t: Float): Color = lerp(a, b, t)

private val LightOnBackground = Color(0xFF191C1E)
private val LightOnSurfaceVariant = Color(0xFF44474B)
private val DarkOnBackground = Color(0xFFE2E6E9)
private val DarkOnSurfaceVariant = Color(0xFFC2C7CB)

/** 浅色方案：主色取预置色，容器色是主色与白的混合，文字用深色主色。 */
fun ThemePreset.lightScheme(): ColorScheme {
  val p = seed
  val bg = lightBg.first()
  val secondary = blend(p.hueShift(-42f), Color(0xFF5F6B73), 0.28f)
  val tertiary = p.hueShift(52f)
  return lightColorScheme(
    primary = p,
    onPrimary = Color.White,
    primaryContainer = blend(p, Color.White, 0.78f),
    onPrimaryContainer = blend(p, Color.Black, 0.45f),
    inversePrimary = blend(p, Color.White, 0.55f),
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = blend(secondary, Color.White, 0.82f),
    onSecondaryContainer = blend(secondary, Color.Black, 0.45f),
    tertiary = tertiary,
    onTertiary = Color.White,
    tertiaryContainer = blend(tertiary, Color.White, 0.84f),
    onTertiaryContainer = blend(tertiary, Color.Black, 0.45f),
    background = bg,
    onBackground = LightOnBackground,
    surface = bg,
    onSurface = LightOnBackground,
    surfaceVariant = blend(p, Color.White, 0.88f),
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = Color(0xFF74787C),
    outlineVariant = blend(p, Color.White, 0.72f),
    surfaceDim = blend(bg, Color(0xFF5F6368), 0.12f),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = blend(p, Color.White, 0.95f),
    surfaceContainer = blend(p, Color.White, 0.92f),
    surfaceContainerHigh = blend(p, Color.White, 0.89f),
    surfaceContainerHighest = blend(p, Color.White, 0.85f),
    inverseSurface = Color(0xFF2D3133),
    inverseOnSurface = Color(0xFFEFF1F4),
    scrim = Color.Black,
  )
}

/** 深色方案：主色取浅色主色，背景是预置的深色渐变起点。 */
fun ThemePreset.darkScheme(): ColorScheme {
  val p = darkSeed
  val bg = darkBg.first()
  val secondary = blend(p.hueShift(-42f), Color(0xFF9AA6AE), 0.22f)
  val tertiary = p.hueShift(52f)
  return darkColorScheme(
    primary = p,
    onPrimary = blend(seed, Color.Black, 0.72f),
    primaryContainer = blend(seed, Color.Black, 0.48f),
    onPrimaryContainer = blend(p, Color.White, 0.55f),
    inversePrimary = seed,
    secondary = secondary,
    onSecondary = blend(secondary, Color.Black, 0.72f),
    secondaryContainer = blend(secondary, Color.Black, 0.55f),
    onSecondaryContainer = blend(p, Color.White, 0.45f),
    tertiary = tertiary,
    onTertiary = blend(tertiary, Color.Black, 0.72f),
    tertiaryContainer = blend(tertiary, Color.Black, 0.55f),
    onTertiaryContainer = blend(tertiary, Color.White, 0.55f),
    background = bg,
    onBackground = DarkOnBackground,
    surface = bg,
    onSurface = DarkOnBackground,
    surfaceVariant = blend(seed, Color.Black, 0.70f),
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = Color(0xFF8C9195),
    outlineVariant = blend(seed, Color.Black, 0.60f),
    surfaceDim = bg,
    surfaceBright = blend(bg, Color.White, 0.12f),
    surfaceContainerLowest = blend(bg, Color.Black, 0.45f),
    surfaceContainerLow = blend(bg, Color.White, 0.03f),
    surfaceContainer = blend(bg, Color.White, 0.06f),
    surfaceContainerHigh = blend(bg, Color.White, 0.09f),
    surfaceContainerHighest = blend(bg, Color.White, 0.12f),
    inverseSurface = Color(0xFFE2E6E9),
    inverseOnSurface = Color(0xFF2D3133),
    scrim = Color.Black,
  )
}
