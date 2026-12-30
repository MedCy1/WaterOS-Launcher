package com.medcy1.wateros.launcher.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Thumbnails for search results. Search is the only place WaterOS shows network images, so a
 * plain HttpURLConnection plus a small memory cache replaces an image library.
 * ponytail: memory-only LRU of ~12 MB; add a disk cache if search history ever reuses images.
 */
object RemoteImage {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cached(url: String): Bitmap? = cache.get(url)

    /** Downloads and decodes [url], downsampled so its width is at most [maxWidth] px. */
    suspend fun load(url: String, maxWidth: Int = 480): Bitmap? = cache.get(url) ?: withContext(Dispatchers.IO) {
        runCatching {
            val bytes = (URL(url).openConnection() as HttpURLConnection).run {
                connectTimeout = 5_000; readTimeout = 8_000
                try { inputStream.use { it.readBytes() } } finally { disconnect() }
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565
            })
        }.getOrNull()?.also { cache.put(url, it) }
    }
}
