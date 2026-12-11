package io.github.khaerldev.lyricradar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import io.github.khaerldev.lyricradar.data.HistoryStore
import io.github.khaerldev.lyricradar.data.LyricsCache
import io.github.khaerldev.lyricradar.data.SettingsStore
import io.github.khaerldev.lyricradar.data.ThemeMode
import io.github.khaerldev.lyricradar.engine.RecognitionEngine
import io.github.khaerldev.lyricradar.lyrics.LyricsRepository

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val history = HistoryStore(application)
    private val lyricsCache = LyricsCache(application)
    private val lyricsRepository = LyricsRepository(lyricsCache)

    val engine = RecognitionEngine(
        appContext = application,
        settings = settingsStore,
        history = history,
        lyricsCache = lyricsCache,
        lyricsRepository = lyricsRepository,
    )

    val state = engine.state
    val settings = settingsStore.settings

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.update { it.copy(themeMode = mode) }
    }

    fun setCustomAccent(argb: Int) {
        settingsStore.update { it.copy(customAccent = argb) }
    }

    override fun onCleared() {
        engine.shutdown()
        super.onCleared()
    }
}
