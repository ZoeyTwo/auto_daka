package com.hepburn.autodaka.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** 当前玻璃风格（开关 / 强度 / 深浅色 / 卡片不透明度），由主题层提供。 */
data class GlassStyle(
  val enabled: Boolean,
  val intensity: GlassIntensity,
  val dark: Boolean,
  val cardOpacity: Float = 0.82f,
)

/**
 * 已解码好的背景。
 * [wallpaper] 铺满全屏；[blurred] 是同一张图的低分辨率副本，玻璃卡片按自身位置采样它，
 * 模拟「透过卡片看到模糊背景」的效果，避免逐帧实时模糊。
 */
class GlassBackdrop(
  val wallpaper: ImageBitmap,
  val blurred: ImageBitmap?,
  /** 更重的模糊，给悬浮导航这种需要压住底下滚动内容的表面用。 */
  val strongBlurred: ImageBitmap?,
  val widthPx: Int,
  val heightPx: Int,
)

val LocalGlassStyle = staticCompositionLocalOf {
  GlassStyle(enabled = true, intensity = GlassIntensity.STANDARD, dark = false)
}

val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** 地图页覆盖为 false：地图上不做背景采样，只保留半透明卡片。 */
val LocalGlassBlurAllowed = staticCompositionLocalOf { true }

/**
 * 在任意绘制范围里重画一遍全屏背景（渐变或壁纸 + 蒙层）。
 *
 * 导航胶囊要盖一层"内容模糊"，但那层内容本身是半透明的，压不住下面清晰的那份；
 * 先用这个画笔在胶囊区域里铺一层不透明背景，再叠模糊内容，才是真正的磨砂底。
 */
val LocalBackdropPainter = staticCompositionLocalOf<DrawScope.() -> Unit> { {} }

/**
 * 全屏背景层：
 * - 没选壁纸时用主题渐变 + 两团柔光；
 * - 选了壁纸时铺图并压一层蒙层，保证文字可读、状态栏图标方向与深色模式一致。
 */
@Composable
fun AppBackdrop(
  preset: ThemePreset,
  dark: Boolean,
  wallpaperPath: String?,
  glassEnabled: Boolean,
  intensity: GlassIntensity,
  cardOpacity: Float,
  content: @Composable () -> Unit,
) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val widthPx = if (constraints.maxWidth > 0) constraints.maxWidth else 1080
    val heightPx = if (constraints.maxHeight > 0) constraints.maxHeight else 2400
    val blurFactor = if (glassEnabled) intensity.blurFactor() else 0
    val backdrop by produceState<GlassBackdrop?>(
      initialValue = null,
      wallpaperPath, widthPx, heightPx, blurFactor,
    ) {
      value = if (wallpaperPath == null) null else withContext(Dispatchers.IO) {
        loadBackdrop(wallpaperPath, widthPx, heightPx, blurFactor)
      }
    }

    Box(Modifier.fillMaxSize()) {
      val bg = backdrop
      if (bg != null) {
        Image(
          bitmap = bg.wallpaper,
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          Modifier
            .fillMaxSize()
            .background(
              if (dark) {
                // 蒙层只压住顶部标题/状态栏这一小段，然后迅速变透明，
                // 保证壁纸本身清晰、不被整屏发白。
                Brush.verticalGradient(
                  0f to Color.Black.copy(alpha = 0.60f),
                  0.12f to Color.Black.copy(alpha = 0.18f),
                  0.26f to Color.Transparent,
                )
              } else {
                Brush.verticalGradient(
                  0f to Color.White.copy(alpha = 0.62f),
                  0.12f to Color.White.copy(alpha = 0.20f),
                  0.26f to Color.Transparent,
                )
              }
            )
        )
      } else {
        Box(
          Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(ThemePresets.gradient(preset, dark)))
        )
        AmbientGlow(preset = preset, dark = dark)
      }

      // 背景画法要在别处复用（导航胶囊铺底），这里把它收成一个绘制函数
      val paintBackdrop: DrawScope.() -> Unit = {
        val fullHeight = heightPx.toFloat()
        if (bg != null) {
          drawImage(
            image = bg.wallpaper,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
          )
          drawRect(
            brush = if (dark) {
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.60f),
                0.12f to Color.Black.copy(alpha = 0.18f),
                0.26f to Color.Transparent,
                startY = 0f,
                endY = fullHeight,
              )
            } else {
              Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.62f),
                0.12f to Color.White.copy(alpha = 0.20f),
                0.26f to Color.Transparent,
                startY = 0f,
                endY = fullHeight,
              )
            }
          )
        } else {
          drawRect(
            brush = Brush.verticalGradient(
              colors = ThemePresets.gradient(preset, dark),
              startY = 0f,
              endY = fullHeight,
            )
          )
          // 两团柔光也要照原样画上：少画这一层的话，胶囊区域和周围背景会有色差，
          // 在渐隐结束的位置露出一条横向的亮线（开液态玻璃时最明显）。
          drawAmbientGlow(preset, dark)
        }
      }

      CompositionLocalProvider(
        LocalGlassStyle provides GlassStyle(glassEnabled, intensity, dark, cardOpacity),
        LocalGlassBackdrop provides backdrop,
        LocalBackdropPainter provides paintBackdrop,
      ) {
        content()
      }
    }
  }
}

@Composable
private fun AmbientGlow(preset: ThemePreset, dark: Boolean) {
  Canvas(Modifier.fillMaxSize()) { drawAmbientGlow(preset, dark) }
}

/**
 * 背景上的两团柔光。页面背景和「胶囊底下铺底」必须用同一个函数画，
 * 两边差一点点颜色，胶囊上沿就会显出一道横线。
 */
private fun DrawScope.drawAmbientGlow(preset: ThemePreset, dark: Boolean) {
  val glow = if (dark) 0.30f else 0.16f
  val radius1 = size.maxDimension * 0.72f
  val center1 = Offset(size.width * 0.88f, size.height * 0.10f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(preset.seed.copy(alpha = glow), Color.Transparent),
      center = center1,
      radius = radius1,
    ),
    radius = radius1,
    center = center1,
  )
  val radius2 = size.maxDimension * 0.60f
  val center2 = Offset(size.width * 0.06f, size.height * 0.86f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(preset.darkSeed.copy(alpha = glow * 0.8f), Color.Transparent),
      center = center2,
      radius = radius2,
    ),
    radius = radius2,
    center = center2,
  )
}

private fun GlassIntensity.blurFactor(): Int = when (this) {
  // 数值是缩小的倍数：越小越清晰。三档拉开距离，切档时模糊程度要有明显差别。
  GlassIntensity.LIGHT -> 2
  GlassIntensity.STANDARD -> 4
  GlassIntensity.STRONG -> 7
}

/**
 * 把壁纸裁剪成屏幕比例并缩放到目标分辨率；玻璃用的模糊副本是它的 1/N 缩略图，
 * 绘制时用低滤波放大，看起来就是磨砂背景。
 */
private fun loadBackdrop(
  path: String,
  targetW: Int,
  targetH: Int,
  blurFactor: Int,
): GlassBackdrop? {
  val file = File(path)
  if (!file.exists() || targetW <= 0 || targetH <= 0) return null
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeFile(path, bounds)
  if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

  var sample = 1
  val maxTarget = max(targetW, targetH)
  while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxTarget) sample *= 2
  val decoded = BitmapFactory.decodeFile(
    path,
    BitmapFactory.Options().apply { inSampleSize = sample },
  ) ?: return null

  val srcRatio = decoded.width.toFloat() / decoded.height
  val dstRatio = targetW.toFloat() / targetH
  val cropped = if (abs(srcRatio - dstRatio) < 0.01f) {
    decoded
  } else if (srcRatio > dstRatio) {
    val w = (decoded.height * dstRatio).toInt().coerceAtLeast(1)
    val x = (decoded.width - w) / 2
    Bitmap.createBitmap(decoded, x, 0, w, decoded.height).also {
      if (it !== decoded) decoded.recycle()
    }
  } else {
    val h = (decoded.width / dstRatio).toInt().coerceAtLeast(1)
    val y = (decoded.height - h) / 2
    Bitmap.createBitmap(decoded, 0, y, decoded.width, h).also {
      if (it !== decoded) decoded.recycle()
    }
  }

  val full = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
  if (full !== cropped) cropped.recycle()

  val blurred = if (blurFactor > 1) {
    val smallW = (targetW / blurFactor).coerceAtLeast(1)
    val smallH = (targetH / blurFactor).coerceAtLeast(1)
    Bitmap.createScaledBitmap(full, smallW, smallH, true).asImageBitmap()
  } else {
    null
  }
  val strongBlurred = if (blurFactor > 1) {
    val smallW = (targetW / 24).coerceAtLeast(1)
    val smallH = (targetH / 24).coerceAtLeast(1)
    Bitmap.createScaledBitmap(full, smallW, smallH, true).asImageBitmap()
  } else {
    null
  }
  return GlassBackdrop(full.asImageBitmap(), blurred, strongBlurred, targetW, targetH)
}
