package io.github.khaerldev.lyricradar.fingerprint

/**
 * Shazam-style signature generator.
 *
 * Port of SongRec's reference implementation
 * (songrec-python/src/songrec/fingerprinting/algorithm.py), which reproduces
 * the signature format the official Android client uploads.
 *
 * Input : signed 16-bit PCM, 16 kHz, mono.
 * Output: peaks grouped in the four Shazam frequency bands.
 */
class SignatureGenerator(
    private val maxTimeSeconds: Int = MAX_TIME_SECONDS,
    private val maxPeaks: Int = MAX_PEAKS,
) {

    data class Peak(
        val fftPassNumber: Int,
        val peakMagnitude: Int,
        val correctedPeakFrequencyBin: Int,
    )

    class Signature(
        val sampleRateHz: Int = SAMPLE_RATE,
        var numberSamples: Int = 0,
    ) {
        val bands: Array<MutableList<Peak>> = Array(BAND_COUNT) { mutableListOf() }

        val peakCount: Int
            get() = bands.sumOf { it.size }

        val durationSeconds: Double
            get() = numberSamples.toDouble() / sampleRateHz
    }

    /** Growable short buffer: a 12 s capture is 192k samples, so no boxing. */
    private class ShortBuffer {
        var data = ShortArray(SAMPLE_RATE * 13)
        var size = 0

        fun add(value: Short) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = value
        }

        fun reset() {
            size = 0
        }
    }

    private val pending = ShortBuffer()
    private var samplesProcessed = 0

    private val ringSamples = DoubleArray(FFT_SIZE)
    private var ringPos = 0
    private var ringWritten = 0

    private val fftOutputs = Array(BUFFER_SIZE) { DoubleArray(FFT_BINS) }
    private var fftPos = 0
    private var fftWritten = 0

    private val spreadOutputs = Array(BUFFER_SIZE) { DoubleArray(FFT_BINS) }
    private var spreadPos = 0
    private var spreadWritten = 0

    private var signature = Signature()

    private val re = DoubleArray(FFT_SIZE)
    private val im = DoubleArray(FFT_SIZE)

    fun feedInput(samples: ShortArray, length: Int = samples.size) {
        for (i in 0 until length) pending.add(samples[i])
    }

    /**
     * Consumes pending audio and returns a finished signature once
     * [maxTimeSeconds] worth of samples (or [maxPeaks] peaks) is reached.
     * Null when more audio is needed.
     */
    fun getNextSignature(): Signature? {
        if (pending.size - samplesProcessed < HOP) return null

        while (pending.size - samplesProcessed >= HOP &&
            (signature.durationSeconds < maxTimeSeconds || signature.peakCount < maxPeaks)
        ) {
            processInput(samplesProcessed, HOP)
            samplesProcessed += HOP
        }

        val done = signature

        // Keep the unprocessed tail (at most HOP-1 samples).
        val remaining = pending.size - samplesProcessed
        if (remaining > 0) {
            System.arraycopy(pending.data, samplesProcessed, pending.data, 0, remaining)
        }
        pending.size = remaining
        samplesProcessed = 0

        resetBuffers()
        signature = Signature()
        return done
    }

    /** Wipes internal state between songs. */
    fun reset() {
        pending.reset()
        samplesProcessed = 0
        resetBuffers()
        signature = Signature()
    }

    private fun resetBuffers() {
        ringSamples.fill(0.0)
        ringPos = 0
        ringWritten = 0
        for (row in fftOutputs) row.fill(0.0)
        for (row in spreadOutputs) row.fill(0.0)
        fftPos = 0
        fftWritten = 0
        spreadPos = 0
        spreadWritten = 0
    }

    private fun processInput(offset: Int, length: Int) {
        signature.numberSamples += length
        var p = 0
        while (p < length) {
            doFft(offset + p)
            doPeakSpreading()
            if (spreadWritten >= 46) doPeakRecognition()
            p += HOP
        }
    }

    private fun doFft(offset: Int) {
        for (i in 0 until HOP) {
            ringSamples[(ringPos + i) % FFT_SIZE] = pending.data[offset + i].toDouble()
        }
        ringPos = (ringPos + HOP) % FFT_SIZE
        ringWritten += HOP

        for (i in 0 until FFT_SIZE) {
            re[i] = ringSamples[(ringPos + i) % FFT_SIZE] * HANNING[i]
            im[i] = 0.0
        }
        FFT.transform(re, im)

        val out = fftOutputs[fftPos]
        for (i in 0 until FFT_BINS) {
            val power = (re[i] * re[i] + im[i] * im[i]) / 131072.0 // 1 << 17
            out[i] = if (power > 1e-10) power else 1e-10
        }
        fftPos = (fftPos + 1) % BUFFER_SIZE
        fftWritten++
    }

    private fun doPeakSpreading() {
        val origin = fftOutputs[(fftPos - 1 + BUFFER_SIZE) % BUFFER_SIZE]
        val spread = spreadOutputs[spreadPos]
        System.arraycopy(origin, 0, spread, 0, FFT_BINS)

        for (position in 0 until FFT_BINS) {
            if (position < FFT_BINS - 2) {
                var m = spread[position]
                if (spread[position + 1] > m) m = spread[position + 1]
                if (spread[position + 2] > m) m = spread[position + 2]
                spread[position] = m
            }

            var maxValue = spread[position]
            for (formerFftNum in TIME_SPREAD_OFFSETS) {
                val idx = ((spreadPos + formerFftNum) % BUFFER_SIZE + BUFFER_SIZE) % BUFFER_SIZE
                val former = spreadOutputs[idx]
                if (former[position] > maxValue) maxValue = former[position]
                former[position] = maxValue
            }
        }

        spreadPos = (spreadPos + 1) % BUFFER_SIZE
        spreadWritten++
    }

    private fun doPeakRecognition() {
        val fftMinus46 = fftOutputs[((fftPos - 46) % BUFFER_SIZE + BUFFER_SIZE) % BUFFER_SIZE]
        val fftMinus49 = spreadOutputs[((spreadPos - 49) % BUFFER_SIZE + BUFFER_SIZE) % BUFFER_SIZE]

        var binPosition = 10
        while (binPosition < 1015) {
            val magnitude = fftMinus46[binPosition]

            if (magnitude >= 1.0 / 64 && magnitude >= fftMinus49[binPosition - 1]) {
                var maxNeighbour = 0.0
                for (offset in FREQUENCY_NEIGHBOURS) {
                    val v = fftMinus49[binPosition + offset]
                    if (v > maxNeighbour) maxNeighbour = v
                }

                if (magnitude > maxNeighbour) {
                    var maxOther = maxNeighbour
                    for (offset in TIME_NEIGHBOURS) {
                        val idx = ((spreadPos + offset) % BUFFER_SIZE + BUFFER_SIZE) % BUFFER_SIZE
                        val v = spreadOutputs[idx][binPosition - 1]
                        if (v > maxOther) maxOther = v
                    }

                    if (magnitude > maxOther) {
                        recordPeak(binPosition, magnitude, fftMinus46)
                    }
                }
            }
            binPosition++
        }
    }

    private fun recordPeak(binPosition: Int, magnitude: Double, fftMinus46: DoubleArray) {
        val fftNumber = spreadWritten - 46

        val peakMagnitude = Math.log(Math.max(1.0 / 64, magnitude)) * 1477.3 + 6144
        val before = Math.log(Math.max(1.0 / 64, fftMinus46[binPosition - 1])) * 1477.3 + 6144
        val after = Math.log(Math.max(1.0 / 64, fftMinus46[binPosition + 1])) * 1477.3 + 6144

        val variation1 = peakMagnitude * 2 - before - after
        if (variation1 <= 0) return

        val variation2 = (after - before) * 32 / variation1
        val correctedBin = binPosition * 64 + variation2
        val frequencyHz = correctedBin * (SAMPLE_RATE / 2.0 / 1024 / 64)

        val band = when {
            frequencyHz < 250 -> return
            frequencyHz < 520 -> BAND_250_520
            frequencyHz < 1450 -> BAND_520_1450
            frequencyHz < 3500 -> BAND_1450_3500
            frequencyHz <= 5500 -> BAND_3500_5500
            else -> return
        }

        signature.bands[band].add(
            Peak(
                fftPassNumber = fftNumber,
                peakMagnitude = peakMagnitude.toInt(),
                correctedPeakFrequencyBin = correctedBin.toInt(),
            )
        )
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val MAX_TIME_SECONDS = 12
        const val MAX_PEAKS = 255

        private const val FFT_SIZE = 2048
        private const val FFT_BINS = 1025
        private const val HOP = 128
        private const val BUFFER_SIZE = 256
        private const val BAND_COUNT = 4

        const val BAND_250_520 = 0
        const val BAND_520_1450 = 1
        const val BAND_1450_3500 = 2
        const val BAND_3500_5500 = 3

        private val FFT = Fft(FFT_SIZE)

        /** numpy.hanning(2050)[1:-1] */
        private val HANNING = DoubleArray(FFT_SIZE).also { window ->
            val m = 2050
            for (n in 1 until m - 1) {
                window[n - 1] = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * n / (m - 1))
            }
        }

        private val FREQUENCY_NEIGHBOURS = intArrayOf(-10, -7, -4, -3, 1, 2, 5, 8)
        private val TIME_SPREAD_OFFSETS = intArrayOf(-1, -3, -6)
        private val TIME_NEIGHBOURS = intArrayOf(-53, -45, 165, 172, 179, 186, 193, 200, 214, 221, 228, 235, 242, 249)
    }
}
