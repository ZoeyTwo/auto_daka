package com.hepburn.autodaka.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 自定义壁纸：选图后立刻复制一份到应用私有目录，不依赖系统相册的临时授权。
 * 长边限制在 2560 以内，既不会糊也不会撑爆内存。
 */
object WallpaperStore {

  private const val FILE_NAME = "ui_wallpaper.jpg"
  private const val MAX_DIM = 2560

  fun file(context: Context): File = File(context.filesDir, FILE_NAME)

  fun import(context: Context, uri: Uri): Boolean = runCatching {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIM) sample *= 2
    val bitmap = resolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return false

    FileOutputStream(file(context)).use { out ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
    }
    bitmap.recycle()
    UiPrefs.saveWallpaperPath(context, file(context).absolutePath)
    true
  }.getOrDefault(false)

  fun reset(context: Context) {
    runCatching { file(context).delete() }
    UiPrefs.saveWallpaperPath(context, null)
  }
}
