package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.lyrics.Romanizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RomanizerTest {

    @Test
    fun `japanese kana becomes romaji`() {
        assertEquals("arigatou", Romanizer.romanizeKana("ありがとう"))
        assertEquals("kiminonaha", Romanizer.romanizeKana("きみのなは"))
        assertEquals("gakkou", Romanizer.romanizeKana("がっこう"))
        assertEquals("senbonzakura", Romanizer.romanizeKana("せんぼんざくら"))
        assertEquals("teeze", Romanizer.romanizeKana("てーぜ"))
    }

    @Test
    fun `katakana is handled too`() {
        assertEquals("tenshi", Romanizer.romanizeKana("テンシ"))
        assertEquals("kya", Romanizer.romanizeKana("キャ"))
    }

    @Test
    fun `korean uses revised romanization`() {
        assertEquals("annyeonghaseyo", Romanizer.romanizeHangul("안녕하세요"))
        assertEquals("saranghae", Romanizer.romanizeHangul("사랑해"))
    }

    @Test
    fun `chinese uses pinyin`() {
        val result = Romanizer.romanizeHan("我爱你")
        assertTrue(result, result.replace(" ", "").contains("wo"))
        assertTrue(result, result.contains("ai"))
    }

    @Test
    fun `latin text is left alone`() {
        assertEquals("hello world", Romanizer.romanizeLine("hello world"))
    }

    @Test
    fun `cyrillic is transliterated`() {
        assertEquals("privet", Romanizer.romanizeLine("Привет").lowercase())
    }

    @Test
    fun `hindi devanagari becomes latin`() {
        assertEquals("namaste", Romanizer.romanizeLine("नमस्ते"))
        assertEquals("dil", Romanizer.romanizeLine("दिल"))
        assertEquals("kyon", Romanizer.romanizeLine("क्यों"))
        assertEquals("zindagee", Romanizer.romanizeLine("ज़िन्दगी"))
        assertEquals("meraa pyaar", Romanizer.romanizeLine("मेरा प्यार"))
        assertEquals("kshamaa", Romanizer.romanizeLine("क्षमा"))
        assertEquals("2024", Romanizer.romanizeLine("२०२४"))
    }

    @Test
    fun `hindi keeps latin words and spacing`() {
        assertEquals("yah dil love hai", Romanizer.romanizeLine("यह दिल love hai"))
    }

    @Test
    fun `greek becomes latin with digraphs`() {
        assertEquals("agapi", Romanizer.romanizeLine("αγάπη"))
        assertEquals("kalimera", Romanizer.romanizeLine("καλημέρα"))
        assertEquals("tragoudi", Romanizer.romanizeLine("τραγούδι"))
    }

    @Test
    fun `arabic letters and digits are transliterated`() {
        assertEquals("ktab", Romanizer.romanizeLine("كتاب"))
        assertEquals("dil", Romanizer.romanizeLine("دِل"))
        assertEquals("2024", Romanizer.romanizeLine("٢٠٢٤"))
        assertEquals("sham", Romanizer.romanizeLine("شام"))
    }
}
