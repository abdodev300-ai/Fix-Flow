package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Safely decodes and bounds device images before upload or analysis,
 * keeping inline image payloads compact (< 1280px) while respecting EXIF rotation.
 */
object ImageDownsampler {
  suspend fun decodeUriBitmap(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int = 1280,
  ): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val raw = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return@runCatching null

      val orientation = resolver.openInputStream(uri)?.use { stream ->
        ExifInterface(stream).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      } ?: ExifInterface.ORIENTATION_NORMAL

      normalizeOrientationAndScale(raw, orientation, maxDimensionPx)
    }.getOrNull()
  }

  suspend fun decodeFileBitmap(
    filePath: String,
    maxDimensionPx: Int = 1280,
  ): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
      val file = File(filePath)
      if (!file.exists() || !file.isFile) return@runCatching null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@runCatching null
      val orientation = ExifInterface(file.absolutePath).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL,
      )
      normalizeOrientationAndScale(raw, orientation, maxDimensionPx)
    }.getOrNull()
  }

  private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    var w = width
    var h = height
    while (w > maxDim || h > maxDim) {
      sample *= 2
      w /= 2
      h /= 2
    }
    return sample
  }

  private fun normalizeOrientationAndScale(
    source: Bitmap,
    exifOrientation: Int,
    maxDimensionPx: Int,
  ): Bitmap {
    val rotationDegrees = when (exifOrientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90f
      ExifInterface.ORIENTATION_ROTATE_180 -> 180f
      ExifInterface.ORIENTATION_ROTATE_270 -> 270f
      else -> 0f
    }
    val maxSide = maxOf(source.width, source.height).coerceAtLeast(1)
    val scale = if (maxSide > maxDimensionPx) maxDimensionPx.toFloat() / maxSide.toFloat() else 1f
    if (rotationDegrees == 0f && scale >= 0.99f) {
      return source
    }
    val matrix = Matrix().apply {
      if (rotationDegrees != 0f) postRotate(rotationDegrees)
      if (scale < 0.99f) postScale(scale, scale)
    }
    val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    if (transformed !== source) {
      source.recycle()
    }
    return transformed
  }
}
