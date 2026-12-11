package io.github.khaerldev.lyricradar.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Records a short window from the microphone and returns it downmixed to
 * 16 kHz mono 16-bit - the format the fingerprint expects.
 */
object AudioCapture {

    data class Result(
        val samples: ShortArray,
        val seconds: Double,
        val rms: Double,
        /** elapsedRealtime() when the first sample was captured. */
        val startedAtMs: Long,
    )

    private const val CAPTURE_RATE = 44100
    private const val TARGET_RATE = 16000

    suspend fun recordMicrophone(
        seconds: Int,
        onProgress: (Float) -> Unit = {},
    ): Result = withContext(Dispatchers.IO) {
        var rate = CAPTURE_RATE
        var record = createMicRecord(rate)
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            // Some devices only expose 48 kHz for the microphone.
            record.release()
            rate = 48000
            record = createMicRecord(rate)
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("Microphone could not be opened")
        }

        try {
            recordRecord(record, seconds, onProgress, rate)
        } finally {
            runCatching { record.stop() }
            record.release()
        }
    }

    @SuppressLint("MissingPermission")
    private fun createMicRecord(rate: Int): AudioRecord {
        val minBuffer = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)
        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuffer * 2,
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun recordRecord(
        record: AudioRecord,
        seconds: Int,
        onProgress: (Float) -> Unit,
        captureRate: Int,
    ): Result {
        val targetSamples = captureRate.toLong() * seconds
        val chunks = ArrayList<ShortArray>(seconds * 16)
        val buffer = ShortArray(4096)
        var total = 0L

        record.startRecording()
        val startedAt = android.os.SystemClock.elapsedRealtime()

        while (total < targetSamples) {
            coroutineContext.ensureActive()
            val read = record.read(buffer, 0, buffer.size)
            if (read <= 0) {
                if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) break
                continue
            }
            chunks += buffer.copyOf(read)
            total += read
            onProgress((total.toFloat() / targetSamples).coerceIn(0f, 1f))
        }

        val source = ShortArray(total.toInt())
        var offset = 0
        for (chunk in chunks) {
            System.arraycopy(chunk, 0, source, offset, chunk.size)
            offset += chunk.size
        }

        val resampled = resample(source, captureRate, TARGET_RATE)
        return Result(
            samples = resampled,
            seconds = resampled.size.toDouble() / TARGET_RATE,
            rms = rms(resampled),
            startedAtMs = startedAt,
        )
    }

    /** Linear interpolation; plenty for a 16 kHz fingerprint. */
    fun resample(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (fromRate == toRate) return input
        val ratio = fromRate.toDouble() / toRate
        val length = (input.size / ratio).toInt()
        val out = ShortArray(length)
        for (i in 0 until length) {
            val position = i * ratio
            val index = position.toInt()
            val fraction = position - index
            val a = input.getOrElse(index) { 0 }.toDouble()
            val b = input.getOrElse(index + 1) { input.getOrElse(index) { 0 } }.toDouble()
            out[i] = (a + (b - a) * fraction).toInt().toShort()
        }
        return out
    }

    fun rms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sum = 0.0
        for (sample in samples) {
            val value = sample.toDouble() / 32768.0
            sum += value * value
        }
        return sqrt(sum / samples.size)
    }

    @Suppress("unused")
    private fun peak(samples: ShortArray): Int {
        var max = 0
        for (sample in samples) {
            val value = abs(sample.toInt())
            if (value > max) max = value
        }
        return max
    }
}
