package io.github.khaerldev.lyricradar.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Single download path for album art, shared by the palette extractor and the
 * cover thumbnail so a song never fetches its artwork twice.
 */
object ArtworkLoader {

    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun load(url: String?, maxPx: Int = 256): Bitmap? {
        if (url.isNullOrBlank()) return null
        cache.get(url)?.let { return it }

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "LyricRadar/1.0 (Android)")
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(connection.inputStream, null, bounds)
                connection.disconnect()

                val sample = (minOf(bounds.outWidth, bounds.outHeight) / maxPx).coerceAtLeast(1)

                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "LyricRadar/1.0 (Android)")
                }
                val bitmap = BitmapFactory.decodeStream(
                    connection.inputStream,
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )
                if (bitmap != null) cache.put(url, bitmap)
                bitmap
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }
    }
}
