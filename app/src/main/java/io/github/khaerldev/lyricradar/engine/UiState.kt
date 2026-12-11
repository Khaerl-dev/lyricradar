package io.github.khaerldev.lyricradar.engine

import androidx.compose.ui.graphics.Color
import io.github.khaerldev.lyricradar.data.SecondaryMode
import io.github.khaerldev.lyricradar.model.Lyrics
import io.github.khaerldev.lyricradar.model.Song

enum class Phase { IDLE, LISTENING, IDENTIFYING, LOADING, READY, ERROR }

data class UiState(
    val phase: Phase = Phase.IDLE,
    val status: String = "Ready",
    val song: Song? = null,
    val lyrics: Lyrics? = null,
    /** Romanised twin of [lyrics], computed once per song. */
    val romanized: List<String> = emptyList(),
    val positionSeconds: Double = 0.0,
    val activeIndex: Int = -1,
    val progress: Float = 0f,
    val autoDetect: Boolean = true,
    val romanize: Boolean = true,
    val secondaryMode: SecondaryMode = SecondaryMode.TRANSLATE,
    /** Machine translation of [lyrics], one entry per line. */
    val translated: List<String> = emptyList(),
    val translationNotice: String? = null,
    val error: String? = null,
    val history: List<Song> = emptyList(),
    val captureSeconds: Int = 9,
    val autoIntervalSeconds: Int = 60,
    val keepScreenOn: Boolean = true,
    /** Accent pulled from the current album cover (dynamic theme mode). */
    val albumAccent: Color? = null,
) {
    val isBusy: Boolean
        get() = phase == Phase.LISTENING || phase == Phase.IDENTIFYING

    val isLocked: Boolean
        get() = song != null && phase != Phase.IDLE
}
