package io.github.khaerldev.lyricradar.fingerprint

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.CRC32

/**
 * Serialises a [SignatureGenerator.Signature] into the binary blob Shazam
 * expects, wrapped in the `data:audio/vnd.shazam.sig;base64,...` URI.
 */
object SignatureEncoder {

    const val DATA_URI_PREFIX = "data:audio/vnd.shazam.sig;base64,"

    fun encode(signature: SignatureGenerator.Signature): ByteArray {
        val contents = ByteArrayOutputStream(4096)

        // Bands must be written in ascending order.
        for (band in 0 until signature.bands.size) {
            val peaks = signature.bands[band]
            if (peaks.isEmpty()) continue

            val bandBytes = ByteArrayOutputStream(peaks.size * 5)
            var fftPassNumber = 0
            for (peak in peaks) {
                if (peak.fftPassNumber - fftPassNumber >= 255) {
                    bandBytes.write(0xFF)
                    writeUInt32(bandBytes, peak.fftPassNumber)
                    fftPassNumber = peak.fftPassNumber
                }
                bandBytes.write(peak.fftPassNumber - fftPassNumber)
                writeUInt16(bandBytes, peak.peakMagnitude)
                writeUInt16(bandBytes, peak.correctedPeakFrequencyBin)
                fftPassNumber = peak.fftPassNumber
            }

            writeUInt32(contents, BAND_ID_BASE + band)
            writeUInt32(contents, bandBytes.size())
            bandBytes.writeTo(contents)
            while (contents.size() % 4 != 0) contents.write(0)
        }

        val sizeMinusHeader = contents.size() + 8
        val body = contents.toByteArray()
        val out = ByteArray(HEADER_SIZE + 8 + body.size)
        val view = java.nio.ByteBuffer.wrap(out).order(java.nio.ByteOrder.LITTLE_ENDIAN)

        view.putInt(0, 0xCAFE2580.toInt())
        view.putInt(4, 0) // CRC32, written last
        view.putInt(8, sizeMinusHeader)
        view.putInt(12, 0x94119C00.toInt())
        // 16..27 void1[3], 32..39 void2[2] stay zero
        view.putInt(28, SAMPLE_RATE_ID shl 27)
        view.putInt(
            40,
            (signature.numberSamples + signature.sampleRateHz * 0.24).toInt(),
        )
        view.putInt(44, (15 shl 19) + 0x40000)

        view.putInt(48, 0x40000000)
        view.putInt(52, sizeMinusHeader)
        System.arraycopy(body, 0, out, 56, body.size)

        val crc = CRC32()
        crc.update(out, 8, out.size - 8)
        view.putInt(4, crc.value.toInt())

        return out
    }

    fun encodeToUri(signature: SignatureGenerator.Signature): String {
        return DATA_URI_PREFIX + Base64.getEncoder().encodeToString(encode(signature))
    }

    private fun writeUInt16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeUInt32(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private const val HEADER_SIZE = 48
    private const val BAND_ID_BASE = 0x60030040
    private const val SAMPLE_RATE_ID = 3 // 16000 Hz
}
