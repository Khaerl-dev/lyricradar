package io.github.khaerldev.lyricradar.ui.palette

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.khaerldev.lyricradar.ui.theme.readableAccent

/**
 * ColourThief-style dominant colour extraction.
 *
 * The artwork is shrunk to 56x56, pixels are bucketed in HSV space and the
 * winning bucket is scored by population * vibrancy, so a big grey sleeve does
 * not beat a small saturated detail. The result is clamped for dark-UI contrast
 * by [readableAccent].
 */
object AlbumPalette {

    fun extract(bitmap: Bitmap): Color? {
        val sample = 56
        val scaled = Bitmap.createScaledBitmap(bitmap, sample, sample, false)
        val pixels = IntArray(sample * sample)
        scaled.getPixels(pixels, 0, sample, 0, 0, sample, sample)
        if (scaled !== bitmap) scaled.recycle()

        val buckets = HashMap<Int, Bucket>()
        val hsv = FloatArray(3)

        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 200) continue

            android.graphics.Color.colorToHSV(pixel, hsv)
            val hue = hsv[0]
            val saturation = hsv[1]
            val value = hsv[2]

            // Skip near-black, near-white and muddy greys.
            if (value < 0.10f) continue
            if (saturation < 0.10f && value > 0.92f) continue
            if (saturation < 0.06f) continue

            val hueKey = (hue / 24f).toInt().coerceIn(0, 14)
            val satKey = (saturation * 4).toInt().coerceIn(0, 4)
            val valKey = (value * 4).toInt().coerceIn(0, 4)
            val key = (hueKey shl 8) or (satKey shl 4) or valKey

            val bucket = buckets.getOrPut(key) { Bucket() }
            bucket.add(pixel, saturation, value)
        }

        if (buckets.isEmpty()) return null

        val best = buckets.values.maxByOrNull { it.score() } ?: return null
        val averaged = best.averageColor()
        return readableAccent(Color(averaged))
    }

    fun recolorToArgb(color: Color): Int = color.toArgb()

    private class Bucket {
        private var red = 0L
        private var green = 0L
        private var blue = 0L
        private var count = 0
        private var saturationSum = 0f
        private var valueSum = 0f

        fun add(pixel: Int, saturation: Float, value: Float) {
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
            count++
            saturationSum += saturation
            valueSum += value
        }

        /** Population weighted by hue vividness; dull buckets lose to vivid ones. */
        fun score(): Float {
            if (count == 0) return 0f
            val meanSaturation = saturationSum / count
            val meanValue = valueSum / count
            return count * (0.35f + meanSaturation) * (0.55f + 0.45f * meanValue)
        }

        fun averageColor(): Int {
            if (count == 0) return 0
            return android.graphics.Color.rgb(
                (red / count).toInt(),
                (green / count).toInt(),
                (blue / count).toInt(),
            )
        }
    }
}
