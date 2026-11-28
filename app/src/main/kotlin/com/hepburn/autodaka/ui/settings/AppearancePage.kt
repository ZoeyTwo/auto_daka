package com.hepburn.autodaka.ui.settings

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.theme.GlassIntensity
import com.hepburn.autodaka.ui.theme.ThemePreset
import com.hepburn.autodaka.ui.theme.ThemePresets
import com.hepburn.autodaka.ui.theme.UiPrefs
import com.hepburn.autodaka.ui.theme.WallpaperStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 外观：8 套主题、自定义壁纸、液态玻璃。
 * 所有改动立即写入偏好并通过 onStyleChanged 通知根节点重新套主题/背景。
 */
// 自绘滑条的 thumb / track 参数目前还是实验 API
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearancePage(onBack: () -> Unit, onStyleChanged: () -> Unit) {
  val context = LocalContext.current
  val dark = isSystemInDarkTheme()
  var presetId by remember { mutableStateOf(UiPrefs.themePreset(context)) }
  var glassEnabled by remember { mutableStateOf(UiPrefs.glassEnabled(context)) }
  var intensity by remember { mutableStateOf(UiPrefs.glassIntensity(context)) }
  var wallpaperPath by remember { mutableStateOf(UiPrefs.wallpaperPath(context)) }
  var cardOpacity by remember { mutableStateOf(UiPrefs.cardOpacity(context)) }
  var message by remember { mutableStateOf<String?>(null) }

  // 用系统相册选择器（Android 13+ 的照片选择器），不再弹文件管理器
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      val ok = WallpaperStore.import(context, uri)
      wallpaperPath = UiPrefs.wallpaperPath(context)
      message = if (ok) "壁纸已更新" else "读取壁纸失败，请换一张图片试试"
      if (ok) onStyleChanged()
    }
  }

  SettingsPageScaffold(title = "外观", onBack = onBack) {
    SettingsCard("主题") {
      Text(
        "8 套预置配色，深色模式跟随系统。",
        style = MaterialTheme.typography.bodySmall,
      )
      ThemePresets.all.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { preset ->
            ThemeTile(
              preset = preset,
              selected = preset.id == presetId,
              dark = dark,
              modifier = Modifier.weight(1f),
              onClick = {
                presetId = preset.id
                UiPrefs.saveThemePreset(context, preset.id)
                onStyleChanged()
              },
            )
          }
          if (row.size == 1) Spacer(Modifier.weight(1f))
        }
      }
    }

    SettingsCard("背景壁纸") {
      val thumb = rememberWallpaperThumb(wallpaperPath)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
          contentAlignment = Alignment.Center,
        ) {
          if (thumb != null) {
            Image(
              bitmap = thumb!!,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Icon(
              Icons.Filled.Image,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
          Text(if (wallpaperPath == null) "主题渐变背景" else "自定义壁纸")
          Text(
            if (wallpaperPath == null) "跟随所选主题自动生成"
            else "已复制到应用私有目录，不依赖相册授权",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          onClick = {
            picker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          modifier = Modifier.weight(1f),
        ) { Text(if (wallpaperPath == null) "从相册选择" else "更换壁纸") }
        if (wallpaperPath != null) {
          OutlinedButton(
            onClick = {
              WallpaperStore.reset(context)
              wallpaperPath = null
              message = "已恢复主题背景"
              onStyleChanged()
            },
            modifier = Modifier.weight(1f),
          ) { Text("恢复默认") }
        }
      }
      Text(
        "壁纸铺在所有页面；地图页保持地图本身，只让上面的卡片半透明。",
        style = MaterialTheme.typography.bodySmall,
      )
    }

    SettingsCard("卡片不透明度") {
      val sliderEnabled = !glassEnabled
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Slider(
          value = cardOpacity,
          onValueChange = { cardOpacity = it },
          onValueChangeFinished = {
            UiPrefs.saveCardOpacity(context, (cardOpacity * 100).roundToInt())
            onStyleChanged()
          },
          valueRange = 0.4f..1f,
          enabled = sliderEnabled,
          modifier = Modifier.weight(1f),
          // 轨道和拇指都自绘：自带那根竖向胶囊拇指 + 16dp 粗轨道和这套界面不搭
          thumb = { OpacityThumb(enabled = sliderEnabled) },
          track = {
            OpacityTrack(
              fraction = ((cardOpacity - 0.4f) / 0.6f).coerceIn(0f, 1f),
              enabled = sliderEnabled,
            )
          },
        )
        Text(
          text = "${(cardOpacity * 100).roundToInt()}%",
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          color = if (sliderEnabled) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
          },
          textAlign = TextAlign.End,
          modifier = Modifier.widthIn(min = 44.dp),
        )
      }
      Text(
        if (glassEnabled) {
          "液态玻璃开启时由玻璃材质控制透明度；关掉液态玻璃后这里才生效。"
        } else {
          "调低可以让主题渐变或壁纸透出来；低于 40% 文字对比度会变差。"
        },
        style = MaterialTheme.typography.bodySmall,
      )
    }

    SettingsCard("液态玻璃") {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text("磨砂玻璃材质")
          Text(
            "卡片与导航栏半透明，带高光和细描边",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = glassEnabled,
          onCheckedChange = {
            glassEnabled = it
            UiPrefs.saveGlassEnabled(context, it)
            onStyleChanged()
          },
        )
      }
      if (glassEnabled) {
        Text("强度", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GlassIntensity.entries.forEach { level ->
            FilterChip(
              selected = intensity == level,
              onClick = {
                intensity = level
                UiPrefs.saveGlassIntensity(context, level)
                onStyleChanged()
              },
              label = { Text(level.label) },
            )
          }
        }
      }
      Text(
        "轻磨砂 + 折射放大 + 高光描边，尽量接近 iOS 的液态玻璃；背景仍然保持可辨认。地图页不做模糊。",
        style = MaterialTheme.typography.bodySmall,
      )
    }

    message?.let {
      Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
  }
}

/**
 * 不透明度滑条的轨道：一条 12dp 高的细槽，已选部分填主题色渐变（左浅右深），
 * 「越往右越实」和这个设置本身的含义对得上。
 */
@Composable
private fun OpacityTrack(fraction: Float, enabled: Boolean) {
  val accent = MaterialTheme.colorScheme.primary
  val groove = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.16f else 0.10f)
  val strength = if (enabled) 1f else 0.45f
  Box(
    Modifier
      .fillMaxWidth()
      .height(12.dp)
      .drawBehind {
        val radius = size.height / 2f
        drawRoundRect(color = groove, cornerRadius = CornerRadius(radius, radius))
        val filled = (size.width * fraction).coerceAtLeast(0f)
        if (filled > 0f) {
          clipRect(right = filled) {
            drawRoundRect(
              brush = Brush.horizontalGradient(
                colors = listOf(
                  accent.copy(alpha = 0.45f * strength),
                  accent.copy(alpha = strength),
                ),
                startX = 0f,
                endX = size.width,
              ),
              size = size,
              cornerRadius = CornerRadius(radius, radius),
            )
          }
        }
      },
  )
}

/** 滑条拇指：白色圆点 + 主题色细圈 + 一点投影，和导航胶囊是同一套语汇。 */
@Composable
private fun OpacityThumb(enabled: Boolean) {
  val accent = MaterialTheme.colorScheme.primary
  Box(
    Modifier
      .size(24.dp)
      .shadow(
        elevation = 3.dp,
        shape = CircleShape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.16f),
        spotColor = Color.Black.copy(alpha = 0.22f),
      )
      .clip(CircleShape)
      .background(Color.White)
      .border(
        width = 2.dp,
        // 不可用时换成灰圈：淡化的主题色几乎看不见，拇指会"消失"
        color = if (enabled) accent
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        shape = CircleShape,
      ),
  )
}

@Composable
private fun ThemeTile(
  preset: ThemePreset,
  selected: Boolean,
  dark: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val gradient = ThemePresets.gradient(preset, dark)
  val accent = if (dark) preset.darkSeed else preset.seed
  val textColor = if (dark) Color.White else Color(0xFF1A1D20)
  Box(
    modifier = modifier
      .height(84.dp)
      .clip(RoundedCornerShape(18.dp))
      .background(Brush.linearGradient(gradient))
      .border(
        width = if (selected) 2.dp else 1.dp,
        color = if (selected) accent
        else Color.White.copy(alpha = if (dark) 0.16f else 0.60f),
        shape = RoundedCornerShape(18.dp),
      )
      .clickable(onClick = onClick)
      .padding(12.dp),
  ) {
    Column(Modifier.align(Alignment.BottomStart)) {
      Text(preset.name, style = MaterialTheme.typography.titleSmall, color = textColor)
      Text("Aa", style = MaterialTheme.typography.labelSmall, color = accent)
    }
    // 色点放左上，勾选放右下，两者拉开距离，不再挤在一起
    Box(
      modifier = Modifier
        .align(Alignment.TopStart)
        .size(14.dp)
        .clip(CircleShape)
        .background(preset.seed),
    )
    if (selected) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(22.dp)
          .clip(CircleShape)
          .background(
            if (dark) Color.Black.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.60f)
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Filled.Check,
          contentDescription = "已选择",
          tint = accent,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
private fun rememberWallpaperThumb(path: String?): ImageBitmap? {
  val thumb by produceState<ImageBitmap?>(initialValue = null, path) {
    value = if (path == null) null else withContext(Dispatchers.IO) {
      runCatching {
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        BitmapFactory.decodeFile(path, options)?.asImageBitmap()
      }.getOrNull()
    }
  }
  return thumb
}
