package io.github.khaerldev.lyricradar.fingerprint

/**
 * In-place iterative radix-2 complex FFT.
 *
 * The fingerprint algorithm runs ~1500 transforms of 2048 points per 12 s of
 * audio, so the twiddle factors and bit-reversal table are precomputed once.
 */
internal class Fft(private val n: Int) {

    private val cos = DoubleArray(n / 2)
    private val sin = DoubleArray(n / 2)
    private val rev = IntArray(n)

    init {
        for (i in 0 until n / 2) {
            cos[i] = Math.cos(2.0 * Math.PI * i / n)
            sin[i] = Math.sin(2.0 * Math.PI * i / n)
        }
        val bits = Integer.numberOfTrailingZeros(n)
        for (i in 0 until n) {
            var r = 0
            for (b in 0 until bits) {
                r = r or (((i shr b) and 1) shl (bits - 1 - b))
            }
            rev[i] = r
        }
    }

    fun transform(re: DoubleArray, im: DoubleArray) {
        for (i in 0 until n) {
            val j = rev[i]
            if (j > i) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }

        var size = 2
        while (size <= n) {
            val half = size shr 1
            val step = n / size
            var start = 0
            while (start < n) {
                var j = 0
                var k = 0
                while (j < half) {
                    val c = cos[k]
                    val s = -sin[k]
                    val a = start + j
                    val b = a + half
                    val tr = re[b] * c - im[b] * s
                    val ti = re[b] * s + im[b] * c
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                    j++
                    k += step
                }
                start += size
            }
            size = size shl 1
        }
    }

    companion object {
        fun powerOfTwo(bits: Int): Int = 1 shl bits
    }
}
