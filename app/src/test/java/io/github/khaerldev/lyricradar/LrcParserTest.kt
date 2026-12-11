package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses timestamps and keeps order`() {
        val lrc = """
            [00:12.30]second line
            [00:04.00]first line
            [00:20.00]third line
        """.trimIndent()

        val lines = LrcParser.parse(lrc)

        assertEquals(3, lines.size)
        assertEquals(4.0, lines[0].start, 0.001)
        assertEquals("first line", lines[0].text)
        assertEquals(12.3, lines[1].start, 0.001)
        assertEquals(20.0, lines[2].start, 0.001)
        assertTrue("last line gets a fallback duration", lines[2].end > lines[2].start)
    }

    @Test
    fun `supports multiple timestamps per row and offset`() {
        val lrc = """
            [offset:250]
            [00:10.00][00:30.00]chorus
        """.trimIndent()

        val lines = LrcParser.parse(lrc)

        assertEquals(2, lines.size)
        assertEquals(10.25, lines[0].start, 0.001)
        assertEquals(30.25, lines[1].start, 0.001)
        assertEquals("chorus", lines[1].text)
    }

    @Test
    fun `drops enhanced word tags and duplicate timestamps`() {
        val lrc = """
            [00:05.00]<00:05.00>He<00:05.60>llo
            [00:05.02]dup
            [00:09.00]world
        """.trimIndent()

        val lines = LrcParser.parse(lrc)

        assertEquals(2, lines.size)
        assertEquals("Hello", lines[0].text)
        assertEquals("world", lines[1].text)
    }

    @Test
    fun `index lookup finds the line being sung`() {
        val lines = LrcParser.parse("[00:01.00]a\n[00:05.00]b\n[00:09.00]c")
        val lyrics = io.github.khaerldev.lyricradar.model.Lyrics(lines = lines, synced = true)

        assertEquals(-1, lyrics.indexAt(0.5))
        assertEquals(0, lyrics.indexAt(1.0))
        assertEquals(1, lyrics.indexAt(6.0))
        assertEquals(2, lyrics.indexAt(60.0))
    }
}
