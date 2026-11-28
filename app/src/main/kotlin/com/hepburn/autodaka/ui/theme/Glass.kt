package com.hepburn.autodaka.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 液态玻璃卡片。
 *
 * 开启玻璃时按卡片位置采样一层轻微模糊的壁纸，并做 1.045 倍放大，让边缘像玻璃一样轻微折射；
 * 上面再叠一层很薄的底色、左上角高光和一圈亮边。关闭玻璃时用可调透明度的纯色卡片，
 * 背景依然能透出来。
 */
@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(24.dp),
  allowBackdrop: Boolean = true,
  /** 导航栏这类浮在滚动内容上的表面：更重的模糊 + 更实的底色，避免文字透出来。 */
  prominent: Boolean = false,
  /** 固定底色浓度：地图编辑页、导航胶囊这类需要和全局「卡片不透明度」脱钩的地方用它。 */
  surfaceAlpha: Float? = null,
  /** 固定投影高度：浮在渐隐内容上的导航胶囊需要一点投影才立得住。 */
  shadowDp: Dp? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val glass = LocalGlassStyle.current
  val backdrop = LocalGlassBackdrop.current
  val blurAllowed = LocalGlassBlurAllowed.current && allowBackdrop
  var position by remember { mutableStateOf(Offset.Zero) }
  val solid = MaterialTheme.colorScheme.surfaceContainer
  val outline = MaterialTheme.colorScheme.outlineVariant
  val tint = if (glass.dark) Color(0xFF0B0F13) else Color.White
  val cardAlpha = surfaceAlpha ?: glass.cardOpacity
  val sampled = blurAllowed && backdrop != null && backdrop.blurred != null
  // 档位不只改底色浓度，也改高光、内阴影和描边的强弱，三档才有明显区别
  val spec = glassSpecular(glass.intensity)
  // 卡片太透的时候阴影会从卡片底下透出来，在卡片里形成一圈深色边——
  // 这时干脆不画阴影，等卡片足够实再画。
  val covered = sampled || prominent || (!glass.enabled && cardAlpha >= 0.9f)
  val elevation = shadowDp ?: if (glass.enabled && sampled) 14.dp
  else if (covered) 2.dp
  else 0.dp

  Box(
    modifier
      .onGloballyPositioned { position = it.positionInRoot() }
      .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.18f),
        spotColor = Color.Black.copy(alpha = 0.28f),
      )
      .clip(shape)
      .drawBehind {
        if (!glass.enabled) {
          // 关闭玻璃时卡片透明度听用户的；但悬浮导航必须保持不透明，
          // 否则滚动内容会从胶囊底下透出来。
          drawRect(solid.copy(alpha = if (prominent) surfaceAlpha ?: 0.96f else cardAlpha))
          drawRect(
            Brush.linearGradient(
              listOf(
                Color.White.copy(alpha = if (glass.dark) 0.04f else 0.16f),
                Color.Transparent,
              ),
              start = Offset.Zero,
              end = Offset(size.width, size.height),
            )
          )
          return@drawBehind
        }

        val bg = backdrop
        val blurred = if (prominent) bg?.strongBlurred ?: bg?.blurred else bg?.blurred
        if (sampled && blurred != null) {
          // 以卡片中心为原点做轻微放大，模拟玻璃边缘的折射。
          // 注意坐标要扣掉卡片自身的左上角：drawImage 用的是卡片局部坐标。
          // 档位越高折射越明显。
          val scale = refractionScale(glass.intensity)
          val centerX = position.x + size.width / 2f
          val centerY = position.y + size.height / 2f
          val dstW = (bg.widthPx * scale).roundToInt()
          val dstH = (bg.heightPx * scale).roundToInt()
          drawImage(
            image = blurred,
            dstOffset = IntOffset(
              (centerX - centerX * scale - position.x).roundToInt(),
              (centerY - centerY * scale - position.y).roundToInt(),
            ),
            dstSize = IntSize(dstW, dstH),
            filterQuality = FilterQuality.Low,
          )
        }

        // 固定底色优先（地图面板、导航胶囊）；其余按玻璃档位采样。
        // 浮在滚动内容上的导航胶囊：采样到模糊背景时可以更透，
        // 没有壁纸（无可采样内容）时必须更实，否则底下文字会透出来。
        val tintAlpha = when {
          surfaceAlpha != null -> surfaceAlpha
          !prominent -> glassAlpha(glass.intensity, glass.dark)
          sampled -> if (glass.dark) 0.88f else 0.86f
          else -> if (glass.dark) 0.96f else 0.95f
        }
        drawRect(tint.copy(alpha = tintAlpha))

        // 左上角高光（导航胶囊上减弱，避免发白）
        drawRect(
          Brush.radialGradient(
            colors = listOf(
              Color.White.copy(
                alpha = (if (glass.dark) 0.10f else if (prominent) 0.12f else 0.16f) * spec
              ),
              Color.Transparent,
            ),
            center = Offset.Zero,
            radius = size.maxDimension * 0.9f,
          )
        )
        // 斜向反光
        drawRect(
          Brush.linearGradient(
            colors = listOf(
              Color.White.copy(
                alpha = (if (glass.dark) 0.05f else if (prominent) 0.07f else 0.11f) * spec
              ),
              Color.Transparent,
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height * 0.9f),
          )
        )
        // 底部很淡的内阴影，让玻璃有厚度
        drawRect(
          Brush.verticalGradient(
            0.65f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.06f * spec),
          )
        )
      }
      .then(
        if (glass.enabled) {
          Modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(
                  alpha = ((if (glass.dark) 0.46f else 0.92f) * spec).coerceAtMost(1f)
                ),
                Color.White.copy(alpha = (if (glass.dark) 0.08f else 0.18f) * spec),
                Color.White.copy(alpha = (if (glass.dark) 0.22f else 0.40f) * spec),
              ),
            ),
            shape = shape,
          )
        } else {
          Modifier.border(
            width = 0.8.dp,
            brush = Brush.linearGradient(
              listOf(outline.copy(alpha = 0.55f), outline.copy(alpha = 0.20f))
            ),
            shape = shape,
          )
        }
      ),
  ) {
    content()
  }
}

/**
 * 卡片底色浓度。iOS 的液态玻璃靠模糊和折射区分层次，底色本身很淡，
 * 所以这里比早期版本更透一些，把可读性交给模糊层和亮边。
 * 底色是白色压在半透明界面上，三档之间必须拉开足够的差值，
 * 否则在纯渐变背景上只差几个亮度，肉眼分辨不出来。
 */
private fun glassAlpha(intensity: GlassIntensity, dark: Boolean): Float = when (intensity) {
  GlassIntensity.LIGHT -> if (dark) 0.74f else 0.66f
  GlassIntensity.STANDARD -> if (dark) 0.42f else 0.34f
  GlassIntensity.STRONG -> if (dark) 0.14f else 0.10f
}

/** 高光 / 内阴影 / 描边的强弱系数：档位越高，玻璃的"反光"越明显。 */
private fun glassSpecular(intensity: GlassIntensity): Float = when (intensity) {
  GlassIntensity.LIGHT -> 0.45f
  GlassIntensity.STANDARD -> 1f
  GlassIntensity.STRONG -> 1.9f
}

/** 采样壁纸时的放大倍数（折射感）：档位越高，边缘拉伸越明显。 */
private fun refractionScale(intensity: GlassIntensity): Float = when (intensity) {
  GlassIntensity.LIGHT -> 1.02f
  GlassIntensity.STANDARD -> 1.05f
  GlassIntensity.STRONG -> 1.09f
}
