package io.github.khaerldev.lyricradar

import io.github.khaerldev.lyricradar.shazam.ShazamClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShazamResponseTest {

    @Test
    fun `reads title, artist, cover and offset`() {
        val json = """
            {
              "matches": [{ "offset": 47.31, "timeskew": 0.001 }],
              "track": {
                "title": "Levitating",
                "subtitle": "Dua Lipa",
                "key": "12345",
                "images": { "coverarthq": "https://example.com/cover.jpg" }
              }
            }
        """.trimIndent()

        val song = ShazamClient.parse(json)!!

        assertEquals("Levitating", song.title)
        assertEquals("Dua Lipa", song.artist)
        assertEquals(47.31, song.offset!!, 0.001)
        assertEquals("https://example.com/cover.jpg", song.coverUrl)
        assertEquals("12345", song.key)
    }

    @Test
    fun `no matches means no song even when a track is present`() {
        val json = """{ "matches": [], "track": { "title": "x", "subtitle": "y" } }"""
        assertNull(ShazamClient.parse(json))
    }

    @Test
    fun `missing offset is tolerated`() {
        val json = """
            { "matches": [{ "timeskew": 0.0 }], "track": { "title": "A", "subtitle": "B" } }
        """.trimIndent()

        val song = ShazamClient.parse(json)!!
        assertNull(song.offset)
    }

    @Test
    fun `garbage does not throw`() {
        assertNull(ShazamClient.parse("not json"))
        assertNull(ShazamClient.parse("{}"))
    }
}
