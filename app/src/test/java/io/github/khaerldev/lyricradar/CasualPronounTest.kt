package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.lyrics.TranslationRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class CasualPronounTest {

    @Test
    fun `formal pronouns become casual`() {
        assertEquals(
            "Aku mencintaimu dan Kamu tahu",
            TranslationRepository.casualize(
                listOf("Saya mencintaimu dan Anda tahu")
            ).first(),
        )
    }

    @Test
    fun `substring words are untouched`() {
        assertEquals(
            "sayang, sayap, andalan, sayuran",
            TranslationRepository.casualize(
                listOf("sayang, sayap, andalan, sayuran")
            ).first(),
        )
    }

    @Test
    fun `case is preserved`() {
        assertEquals(
            "AKU dan KAMU",
            TranslationRepository.casualize(listOf("SAYA dan ANDA")).first(),
        )
    }
}
