package io.github.khaerldev.lyricradar.lyrics

import io.github.khaerldev.lyricradar.data.LyricsCache
import io.github.khaerldev.lyricradar.model.Lyrics
import io.github.khaerldev.lyricradar.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Timed lyrics from LRCLIB (https://lrclib.net) — free, no API key.
 */
class LyricsRepository(private val cache: LyricsCache) {

    suspend fun fetch(title: String, artist: String, duration: Double? = null): Lyrics? =
        withContext(Dispatchers.IO) {
            if (title.isBlank()) return@withContext null

            var record = cache.read(cacheKey(title, artist))
            if (record == null || (!record.has("syncedLyrics") && !record.has("plainLyrics"))) {
                val candidates = search(title, artist)
                if (candidates.isEmpty()) return@withContext null
                record = candidates.maxByOrNull { score(it, title, artist, duration) }
                if (record != null && (record.optString("syncedLyrics").isNotEmpty() ||
                        record.optString("plainLyrics").isNotEmpty())
                ) {
                    cache.write(cacheKey(title, artist), record)
                }
            }

            record?.let { toLyrics(it, title, artist) }
        }

    private fun toLyrics(record: JSONObject, title: String, artist: String): Lyrics? {
        val duration = record.optDouble("duration", 0.0).takeIf { it > 0 }

        val synced = record.optString("syncedLyrics")
        if (synced.isNotBlank()) {
            val lines = LrcParser.parse(synced, duration)
            if (lines.isNotEmpty()) {
                return Lyrics(
                    lines = lines,
                    synced = true,
                    duration = duration,
                    title = record.optString("trackName").ifBlank { title },
                    artist = record.optString("artistName").ifBlank { artist },
                    album = record.optString("albumName"),
                )
            }
        }

        val plain = record.optString("plainLyrics")
        if (plain.isNotBlank()) {
            val lines = plain.split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { io.github.khaerldev.lyricradar.model.LyricLine(0.0, 0.0, it) }
            if (lines.isNotEmpty()) {
                return Lyrics(
                    lines = lines,
                    synced = false,
                    duration = duration,
                    title = record.optString("trackName").ifBlank { title },
                    artist = record.optString("artistName").ifBlank { artist },
                    album = record.optString("albumName"),
                )
            }
        }
        return null
    }

    private fun search(title: String, artist: String): List<JSONObject> {
        val attempts = listOf(
            mapOf("track_name" to cleanTitle(title), "artist_name" to artist),
            mapOf("q" to "$artist ${cleanTitle(title)}".trim()),
            mapOf("q" to cleanTitle(title)),
        )

        val results = mutableListOf<JSONObject>()
        val seen = mutableSetOf<Int>()

        for (params in attempts) {
            val query = params.entries.joinToString("&") { (key, value) ->
                "$key=${URLEncoder.encode(value, "UTF-8")}"
            }
            val body = try {
                Http.execute("$API/search?$query", headers = mapOf("User-Agent" to USER_AGENT))
            } catch (_: Exception) {
                continue
            }

            runCatching { JSONArray(body) }.getOrNull()?.let { array ->
                for (i in 0 until array.length()) {
                    val record = array.optJSONObject(i) ?: continue
                    val id = record.optInt("id")
                    if (seen.add(id)) results += record
                }
            }

            if (results.any { it.optString("syncedLyrics").isNotBlank() }) break
        }
        return results
    }

    /** Same weighting as the desktop app: synced lyrics first, then title/artist/duration. */
    private fun score(record: JSONObject, title: String, artist: String, duration: Double?): Double {
        var value = 0.0
        if (record.optString("syncedLyrics").isNotBlank()) value += 120
        if (record.optBoolean("instrumental")) value -= 60

        val recordTitle = squash(record.optString("trackName"))
        val wantedTitle = squash(title)
        if (recordTitle.isNotEmpty() && wantedTitle.isNotEmpty()) {
            value += when {
                recordTitle == wantedTitle -> 60.0
                recordTitle.contains(wantedTitle) || wantedTitle.contains(recordTitle) -> 38.0
                else -> 6.0 * wantedTitle.split(' ').intersect(recordTitle.split(' ').toSet()).size
            }
        }

        val recordArtist = squash(record.optString("artistName"))
        val wantedArtist = squash(artist)
        if (recordArtist.isNotEmpty() && wantedArtist.isNotEmpty()) {
            value += when {
                recordArtist == wantedArtist -> 45.0
                recordArtist.contains(wantedArtist) || wantedArtist.contains(recordArtist) -> 26.0
                else -> 5.0 * wantedArtist.split(' ').intersect(recordArtist.split(' ').toSet()).size
            }
        }

        val theirDuration = record.optDouble("duration", 0.0)
        if (duration != null && duration > 0 && theirDuration > 0) {
            value -= minOf(kotlin.math.abs(theirDuration - duration) * 2.0, 40.0)
        }
        return value
    }

    private fun cacheKey(title: String, artist: String) = "${squash(artist)}|${squash(title)}"

    private fun squash(value: String): String {
        var text = Normalizer.normalize(value, Normalizer.Form.NFKD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\s*[\\[(][^)\\]]*(feat|ft\\.?|with|prod)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s*[-–—]\\s*(remaster(ed)?|live|radio edit|version|bonus).*$", RegexOption.IGNORE_CASE), " ")
        text = text.lowercase().replace(Regex("[^0-9a-z]+"), " ").trim()
        return text.replace(Regex("\\s+"), " ")
    }

    private fun cleanTitle(value: String): String =
        value.replace(
            Regex("\\s*[\\[(][^)\\]]*(feat|ft\\.?|with|prod)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE),
            " ",
        ).trim().ifEmpty { value }

    companion object {
        private const val API = "https://lrclib.net/api"
        private const val USER_AGENT = "LyricRadar/1.0 (Android app)"
    }
}
