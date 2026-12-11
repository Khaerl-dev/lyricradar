package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.lyrics.TranslationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationTagTest {

    @Test
    fun `filipino maps to the tagalog model`() {
        assertEquals("tl", TranslationRepository.normalizeTag("fil"))
        assertEquals("tl", TranslationRepository.normalizeTag("fil-PH"))
        assertEquals("tl", TranslationRepository.normalizeTag("tl"))
    }

    @Test
    fun `legacy codes are normalised`() {
        assertEquals("id", TranslationRepository.normalizeTag("in"))
        assertEquals("he", TranslationRepository.normalizeTag("iw"))
        assertEquals("no", TranslationRepository.normalizeTag("nb"))
        assertEquals("zh", TranslationRepository.normalizeTag("cmn-Hans"))
    }

    @Test
    fun `unknown language stays unknown`() {
        assertNull(TranslationRepository.normalizeTag("und"))
        assertNull(TranslationRepository.normalizeTag(""))
        assertNull(TranslationRepository.normalizeTag(null))
    }

    @Test
    fun `target falls back to english`() {
        assertEquals("en", TranslationRepository.resolveTarget("klingon"))
        assertEquals("id", TranslationRepository.resolveTarget("id"))
    }
}
