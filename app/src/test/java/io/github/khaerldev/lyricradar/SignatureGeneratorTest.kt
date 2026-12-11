package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.fingerprint.SignatureEncoder
import io.github.khaerldev.lyricradar.fingerprint.SignatureGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Cross-checks the Kotlin fingerprint port against the reference
 * implementation (SongRec's Python/SongRec code). `fixtures/reference.sig` was
 * produced by that reference from `fixtures/samples.i16`.
 */
class SignatureGeneratorTest {

    private fun fixture(name: String): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!.readBytes()

    @Test
    fun `signature matches the songrec reference byte for byte`() {
        val pcmBytes = fixture("samples.i16")
        val samples = ShortArray(pcmBytes.size / 2)
        val buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in samples.indices) samples[i] = buffer.short

        val generator = SignatureGenerator(maxTimeSeconds = 12)
        generator.feedInput(samples)
        val signature = generator.getNextSignature()

        assertEquals("peak count", 625, signature!!.peakCount)

        val encoded = SignatureEncoder.encode(signature)
        val reference = fixture("reference.sig")

        assertEquals("signature length", reference.size, encoded.size)
        for (i in encoded.indices) {
            assertEquals("byte $i", reference[i].toInt(), encoded[i].toInt())
        }
    }

    @Test
    fun `encoder writes the documented header`() {
        val generator = SignatureGenerator(maxTimeSeconds = 12)
        generator.feedInput(ShortArray(16000))
        val signature = generator.getNextSignature()
        // Silence still produces a valid (peak-less) signature envelope.
        val encoded = SignatureEncoder.encode(signature!!)
        val view = ByteBuffer.wrap(encoded).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals(0xCAFE2580.toInt(), view.getInt(0))
        assertEquals(0x94119C00.toInt(), view.getInt(12))
        assertEquals(3 shl 27, view.getInt(28))
        assertEquals((15 shl 19) + 0x40000, view.getInt(44))
        assertEquals(0x40000000, view.getInt(48))
        assertEquals(encoded.size - 48, view.getInt(8))
        assertTrue(SignatureEncoder.encodeToUri(signature).startsWith(SignatureEncoder.DATA_URI_PREFIX))
    }
}
