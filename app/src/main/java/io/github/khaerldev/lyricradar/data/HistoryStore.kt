package io.github.khaerldev.lyricradar.data

import android.content.Context
import io.github.khaerldev.lyricradar.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Last recognised songs, persisted as JSON in SharedPreferences. */
class HistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("lyricradar.history", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<Song>> = _items.asStateFlow()

    fun add(song: Song) {
        val current = _items.value
        if (current.firstOrNull()?.sameAs(song) == true) return

        val next = (listOf(song) + current.filterNot { it.sameAs(song) }).take(MAX_ITEMS)
        _items.value = next
        prefs.edit().putString(KEY, encode(next)).apply()
    }

    fun clear() {
        _items.value = emptyList()
        prefs.edit().remove(KEY).apply()
    }

    private fun load(): List<Song> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                Song(
                    title = item.optString("title"),
                    artist = item.optString("artist"),
                    coverUrl = item.optString("cover").ifBlank { null },
                    offset = null,
                    key = item.optString("key").ifBlank { null },
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encode(songs: List<Song>): String {
        val array = JSONArray()
        songs.forEach { song ->
            array.put(
                JSONObject().apply {
                    put("title", song.title)
                    put("artist", song.artist)
                    put("cover", song.coverUrl ?: "")
                    put("key", song.key ?: "")
                }
            )
        }
        return array.toString()
    }

    private companion object {
        const val KEY = "items"
        const val MAX_ITEMS = 30
    }
}
