package com.astradeck.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Cached box art paths keyed by game id. AstraApp provides the map from
 * BoxArtRepository.covers, so every GameArt call site picks up fetched covers
 * without threading artwork through navigation state.
 */
val LocalBoxArtPaths = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

/**
 * Small in-memory cache over the app-private WebP files. Decoding is sampled to
 * the display size and performed off the main thread; the scraper's on-disk
 * cache remains the source of truth.
 */
internal object BoxArtBitmapCache {
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val cache = object : LruCache<String, ImageBitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            value.asAndroidBitmap().byteCount
    }

    fun peek(path: String, maxDimension: Int): ImageBitmap? =
        cache.get(key(path, maxDimension))

    suspend fun load(path: String, maxDimension: Int): ImageBitmap? {
        val key = key(path, maxDimension)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val bitmap = decode(path, maxDimension) ?: return@withContext null
            val image = bitmap.asImageBitmap()
            cache.put(key, image)
            image
        }
    }

    private fun key(path: String, maxDimension: Int): String = "$maxDimension|$path"

    private fun decode(path: String, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDimension) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return null
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap

        val scale = maxDimension.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
