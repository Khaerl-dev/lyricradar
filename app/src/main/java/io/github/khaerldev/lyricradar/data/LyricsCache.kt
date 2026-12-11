package io.github.khaerldev.lyricradar.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * On-disk cache for LRCLIB records and machine translations, one file per
 * (title, artist) / (title, artist, language), so re-detecting a song or
 * toggling translation costs nothing.
 */
class LyricsCache(context: Context) {

    private val dir = File(context.cacheDir, "lyrics").apply { mkdirs() }

    private fun fileFor(key: String, prefix: String, suffix: String = ""): File {
        val hash = key.hashCode().toUInt().toString(16)
        return File(dir, "$prefix$hash$suffix.json")
    }

    fun read(key: String): JSONObject? {
        val file = fileFor(key, "")
        if (!file.exists()) return null
        return runCatching {
            val payload = JSONObject(file.readText())
            val saved = payload.optLong("_saved", 0L)
            if (System.currentTimeMillis() - saved > TTL_MS) return null
            payload.optJSONObject("record")
        }.getOrNull()
    }

    fun write(key: String, record: JSONObject) {
        runCatching {
            val payload = JSONObject().apply {
                put("_saved", System.currentTimeMillis())
                put("record", record)
            }
            fileFor(key, "").writeText(payload.toString())
        }
    }

    fun readTranslation(key: String, target: String): List<String>? {
        // tr2- so translations cached before the casual-pronoun pass are not reused.
        val file = fileFor(key, "tr2-", "-$target")
        if (!file.exists()) return null
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).map { array.getString(it) }
        }.getOrNull()
    }

    fun writeTranslation(key: String, target: String, lines: List<String>) {
        runCatching {
            val array = JSONArray()
            lines.forEach { array.put(it) }
            fileFor(key, "tr2-", "-$target").writeText(array.toString())
        }
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private companion object {
        const val TTL_MS = 30L * 24 * 60 * 60 * 1000
    }
}
