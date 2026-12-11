package io.github.khaerldev.lyricradar.engine

import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.graphics.toArgb
import io.github.khaerldev.lyricradar.audio.AudioCapture
import io.github.khaerldev.lyricradar.audio.CaptureService
import io.github.khaerldev.lyricradar.data.ArtworkLoader
import io.github.khaerldev.lyricradar.data.HistoryStore
import io.github.khaerldev.lyricradar.data.LyricsCache
import io.github.khaerldev.lyricradar.data.SecondaryMode
import io.github.khaerldev.lyricradar.data.SettingsStore
import io.github.khaerldev.lyricradar.lyrics.LyricsRepository
import io.github.khaerldev.lyricradar.lyrics.Romanizer
import io.github.khaerldev.lyricradar.lyrics.TranslationModels
import io.github.khaerldev.lyricradar.lyrics.TranslationRepository
import io.github.khaerldev.lyricradar.model.Song
import io.github.khaerldev.lyricradar.shazam.ShazamClient
import io.github.khaerldev.lyricradar.ui.palette.AlbumPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/**
 * Capture -> fingerprint -> Shazam -> LRCLIB -> playback clock.
 *
 * Behaviour worth knowing:
 *  - the microphone is the only input (it hears the phone's own speaker too);
 *  - once a song is locked, failed detections never clear or reset it;
 *  - an idle scan retries up to 3 times before giving up;
 *  - when the final lyric line ends, another check is queued automatically and
 *    repeated while the same song keeps playing (outro / instrumental tail).
 */
class RecognitionEngine(
    private val appContext: Context,
    private val settings: SettingsStore,
    private val history: HistoryStore,
    private val lyricsCache: LyricsCache,
    private val lyricsRepository: LyricsRepository,
    private val shazam: ShazamClient = ShazamClient(),
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val clock = PlaybackClock()

    private val saved = settings.value
    private val _state = MutableStateFlow(
        UiState(
            autoDetect = saved.autoDetect,
            romanize = saved.romanize,
            secondaryMode = saved.secondaryMode,
            keepScreenOn = saved.keepScreenOn,
            captureSeconds = saved.captureSeconds,
            autoIntervalSeconds = saved.autoIntervalSeconds,
            history = history.items.value,
            albumAccent = saved.cachedAlbumAccent?.let { androidx.compose.ui.graphics.Color(it) },
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private var autoJob: Job? = null
    private var translationJob: Job? = null
    private var endOfSongJob: Job? = null
    private var endOfSongScan = false

    init {
        startTicker()

        // Language models are ~30 MB each; drop stale ones on first launch of
        // the day so the app never quietly grows to hundreds of megabytes.
        scope.launch { runCatching { TranslationModels.pruneIfStale(appContext) } }

        scope.launch {
            history.items.collect { items -> _state.update { it.copy(history = items) } }
        }
    }

    /* ------------------------------------------------------------------ */
    /* Public controls                                                    */
    /* ------------------------------------------------------------------ */

    fun scan() {
        if (scanJob?.isActive == true) return
        autoJob?.cancel()

        scanJob = scope.launch {
            val idle = _state.value.song == null
            val maxAttempts = if (idle) IDLE_ATTEMPTS else 1

            for (attempt in 1..maxAttempts) {
                when (val result = attemptOnce(attempt, maxAttempts)) {
                    is Attempt.Found -> {
                        adopt(result.song, result.startedAtMs)
                        endOfSongScan = false
                        scheduleAuto(retry = false)
                        return@launch
                    }

                    is Attempt.Retry -> {
                        if (attempt < maxAttempts) {
                            _state.update {
                                it.copy(
                                    phase = Phase.LISTENING,
                                    status = "Listening (attempt ${attempt + 1}/$maxAttempts)…",
                                    progress = 0f,
                                    error = null,
                                )
                            }
                            delay(RETRY_PAUSE_MS)
                        }
                    }

                    is Attempt.Stop -> {
                        fail(result.message, keepSong = true)
                        scheduleAuto(retry = true)
                        return@launch
                    }
                }
            }

            // Every attempt came back empty.
            _state.update {
                it.copy(
                    phase = if (it.song != null) Phase.READY else Phase.IDLE,
                    status = if (it.song != null) it.status else "No song found — tap Scan to try again",
                    progress = 0f,
                )
            }
            scheduleAuto(retry = true)
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        CaptureService.stop(appContext)
        _state.update {
            it.copy(
                phase = if (it.song != null) Phase.READY else Phase.IDLE,
                status = if (it.song != null) it.status else "Ready",
                progress = 0f,
            )
        }
    }

    fun setAutoDetect(enabled: Boolean) {
        settings.update { it.copy(autoDetect = enabled) }
        _state.update { it.copy(autoDetect = enabled) }
        if (enabled) {
            if (_state.value.song != null) scheduleAuto(retry = false, immediate = true)
        } else {
            autoJob?.cancel()
            endOfSongJob?.cancel()
            if (_state.value.phase != Phase.LISTENING && _state.value.phase != Phase.IDENTIFYING) {
            }
        }
    }

    fun setRomanize(enabled: Boolean) {
        settings.update { it.copy(romanize = enabled) }
        _state.update { it.copy(romanize = enabled) }
    }

    fun setSecondaryMode(mode: SecondaryMode) {
        settings.update { it.copy(secondaryMode = mode) }
        _state.update { it.copy(secondaryMode = mode) }

        // Turning translation on mid-song: fetch it now, from cache or ML Kit.
        if (mode == SecondaryMode.TRANSLATE && _state.value.translated.isEmpty()) {
            val song = _state.value.song ?: return
            val lyrics = _state.value.lyrics ?: return
            translateAsync(song, lyrics.lines.map { it.text })
        }
    }

    fun setTranslationTarget(target: String) {
        settings.update { it.copy(translationTarget = target) }
        _state.update { it.copy(translated = emptyList(), translationNotice = null) }
        val song = _state.value.song ?: return
        val lyrics = _state.value.lyrics ?: return
        translateAsync(song, lyrics.lines.map { it.text })
    }

    fun setKeepScreenOn(enabled: Boolean) {
        settings.update { it.copy(keepScreenOn = enabled) }
        _state.update { it.copy(keepScreenOn = enabled) }
    }

    fun setCaptureSeconds(seconds: Int) {
        val value = seconds.coerceIn(5, 12)
        settings.update { it.copy(captureSeconds = value) }
        _state.update { it.copy(captureSeconds = value) }
    }

    fun setAutoInterval(seconds: Int) {
        val value = seconds.coerceIn(20, 180)
        settings.update { it.copy(autoIntervalSeconds = value) }
        _state.update { it.copy(autoIntervalSeconds = value) }
    }

    fun nudge(delta: Double) {
        clock.nudge(delta)
        refreshPosition()
    }

    fun togglePauseClock() {
        clock.togglePause()
        refreshPosition()
    }

    /** Re-open lyrics for a song already in the history (no re-detection). */
    fun openFromHistory(song: Song) {
        if (scanJob?.isActive == true) return
        scope.launch {
            clock.setPosition(0.0)
            clock.resume()
            _state.update {
                it.copy(
                    song = song,
                    lyrics = null,
                    romanized = emptyList(),
                    activeIndex = -1,
                    phase = Phase.LOADING,
                    status = "Fetching lyrics…",
                    error = null,
                )
            }
            loadLyrics(song)
        }
    }

    fun notifyError(message: String) = fail(message, keepSong = true)

    fun clearHistory() = history.clear()

    fun clearLyricsCache() {
        scope.launch {
            lyricsCache.clear()
            _state.update { it.copy(translated = emptyList(), translationNotice = null) }
            val removed = runCatching { TranslationModels.deleteAll(appContext) }.getOrDefault(0)
            fail(
                if (removed > 0) "Cache and $removed translation models cleared"
                else "Lyric cache cleared",
                keepSong = true,
            )
        }
    }

    fun shutdown() {
        CaptureService.stop(appContext)
        autoJob?.cancel()
        endOfSongJob?.cancel()
        scanJob?.cancel()
        translationJob?.cancel()
        scope.coroutineContext[Job]?.cancel()
    }

    /* ------------------------------------------------------------------ */
    /* Scan internals                                                     */
    /* ------------------------------------------------------------------ */

    private sealed class Attempt {
        data class Found(val song: Song, val startedAtMs: Long) : Attempt()
        data class Retry(val message: String) : Attempt()
        data class Stop(val message: String) : Attempt()
    }

    private suspend fun attemptOnce(attempt: Int, maxAttempts: Int): Attempt {
        _state.update {
            it.copy(
                phase = Phase.LISTENING,
                status = if (maxAttempts > 1) "Listening (attempt $attempt/$maxAttempts)…" else "Listening…",
                progress = 0f,
                error = null,
            )
        }

        CaptureService.start(appContext)

        val captured = try {
            AudioCapture.recordMicrophone(settings.value.captureSeconds) { value ->
                _state.update { it.copy(progress = value) }
            }
        } catch (cancel: CancellationException) {
            CaptureService.stop(appContext)
            throw cancel
        } catch (error: Exception) {
            CaptureService.stop(appContext)
            return Attempt.Stop(friendlyCaptureError(error))
        }

        CaptureService.stop(appContext)

        if (captured.rms < SILENT_RMS) return Attempt.Retry("Too quiet")

        _state.update { it.copy(phase = Phase.IDENTIFYING, status = "Identifying…", progress = 1f) }

        return try {
            val song = shazam.recognize(captured.samples)
            if (song == null) Attempt.Retry("No match") else Attempt.Found(song, captured.startedAtMs)
        } catch (failure: ShazamClient.Failure) {
            Attempt.Stop(failure.message ?: "Could not identify the song")
        }
    }

    private suspend fun adopt(song: Song, capturedAtMs: Long) {
        val elapsed = ((SystemClock.elapsedRealtime() - capturedAtMs).coerceAtLeast(0L)) / 1000.0
        val detectedPosition = (song.offset ?: 0.0) + elapsed
        val current = _state.value.song

        if (current != null && current.sameAs(song) && _state.value.lyrics != null) {
            if (abs(clock.position() - detectedPosition) > RESYNC_SECONDS) {
                clock.setPosition(detectedPosition)
            }
            _state.update {
                it.copy(phase = Phase.READY, status = "Live lyrics", progress = 1f, error = null)
            }
            refreshPosition()
            // Same song still playing at its tail: keep polling for the next one.
            if (endOfSongScan) scheduleEndOfSongCheck(delaySeconds = OUTRO_POLL_SECONDS)
            return
        }

        clock.setPosition(detectedPosition)
        clock.resume()
        _state.update {
            it.copy(
                song = song,
                lyrics = null,
                romanized = emptyList(),
                activeIndex = -1,
                phase = Phase.LOADING,
                status = "Fetching lyrics…",
                progress = 1f,
                error = null,
            )
        }
        loadLyrics(song)
    }

    private suspend fun loadLyrics(song: Song) {
        translationJob?.cancel()
        val lyrics = runCatching { lyricsRepository.fetch(song.title, song.artist) }.getOrNull()
        clock.duration = lyrics?.duration
        val romanized = lyrics?.lines?.map { Romanizer.romanizeLine(it.text) } ?: emptyList()
        history.add(song)

        val mode = settings.value.secondaryMode
        val cachedTranslation = if (mode == SecondaryMode.TRANSLATE && lyrics != null) {
            lyricsCache.readTranslation(
                translationKey(song),
                TranslationRepository.resolveTarget(settings.value.translationTarget),
            )
        } else {
            null
        }

        _state.update {
            it.copy(
                song = song,
                lyrics = lyrics,
                romanized = romanized,
                translated = cachedTranslation.orEmpty(),
                translationNotice = null,
                activeIndex = -1,
                phase = Phase.READY,
                status = when {
                    lyrics == null -> "No lyrics available"
                    lyrics.synced -> "Synced lyrics"
                    else -> "Lyrics without timestamps"
                },
            )
        }
        refreshPosition()
        applyAlbumAccent(song)
        scheduleEndOfSongCheck()

        if (mode == SecondaryMode.TRANSLATE && lyrics != null && cachedTranslation == null) {
            translateAsync(song, lyrics.lines.map { it.text })
        }
    }

    private fun translationKey(song: Song) = "${song.title}|${song.artist}"

    /** One ML Kit pass per song; the result is cached on disk by language. */
    private fun translateAsync(song: Song, lines: List<String>) {
        if (lines.isEmpty()) return
        translationJob?.cancel()

        val key = translationKey(song)
        val target = TranslationRepository.resolveTarget(settings.value.translationTarget)

        translationJob = scope.launch {
            // Re-enabling the toggle mid-song should not run ML Kit again.
            val cached = lyricsCache.readTranslation(key, target)
            if (cached != null) {
                _state.update { it.copy(translated = cached, translationNotice = null) }
                return@launch
            }

            _state.update { it.copy(translationNotice = "Preparing translation…") }

            val outcome = runCatching {
                TranslationRepository.translate(lines, target)
            }.getOrElse {
                TranslationRepository.Result.Failure("translation failed")
            }

            when (outcome) {
                is TranslationRepository.Result.Success -> {
                    lyricsCache.writeTranslation(key, outcome.targetTag, outcome.lines)
                    _state.update {
                        it.copy(translated = outcome.lines, translationNotice = null)
                    }
                }

                is TranslationRepository.Result.SameLanguage -> {
                    _state.update {
                        it.copy(
                            translated = emptyList(),
                            translationNotice = "Lyrics are already in ${outcome.language}",
                        )
                    }
                    delay(4_000)
                    _state.update { it.copy(translationNotice = null) }
                }

                is TranslationRepository.Result.Failure -> {
                    _state.update {
                        it.copy(
                            translated = emptyList(),
                            translationNotice = "Translation unavailable — ${outcome.reason}",
                        )
                    }
                }
            }
        }
    }

    /** Pull a colour out of the cover art and remember it for the next launch. */
    private fun applyAlbumAccent(song: Song) {
        val url = song.coverUrl ?: return
        scope.launch {
            val bitmap = ArtworkLoader.load(url) ?: return@launch
            val color = AlbumPalette.extract(bitmap) ?: return@launch
            _state.update { it.copy(albumAccent = color) }
            settings.update {
                it.copy(
                    cachedAlbumAccent = color.toArgb(),
                    cachedAlbumKey = song.key ?: song.title,
                )
            }
        }
    }

    /* ------------------------------------------------------------------ */
    /* Scheduling                                                         */
    /* ------------------------------------------------------------------ */

    private fun scheduleAuto(retry: Boolean, immediate: Boolean = false) {
        autoJob?.cancel()
        if (!settings.value.autoDetect) {
            _state.update { it.copy(progress = 0f) }
            return
        }
        val locked = _state.value.song != null
        val delaySeconds = when {
            !locked -> RETRY_SECONDS
            retry -> RETRY_SECONDS
            else -> settings.value.autoIntervalSeconds.toLong()
        }
        _state.update {
            it.copy(
                progress = 0f,
                status = if (it.song != null) {
                    "Live lyrics · re-check in ${delaySeconds}s"
                } else {
                    "Waiting · re-check in ${delaySeconds}s"
                },
            )
        }
        autoJob = scope.launch {
            if (!immediate) delay(delaySeconds * 1000)
            if (_state.value.phase != Phase.LISTENING && _state.value.phase != Phase.IDENTIFYING) {
                scan()
            }
        }
    }

    /**
     * Fires once when the last lyric line (or the track duration) is reached,
     * so the next song is picked up the moment this one ends.
     */
    private fun scheduleEndOfSongCheck(delaySeconds: Double? = null) {
        endOfSongJob?.cancel()
        if (!settings.value.autoDetect) return

        val lyrics = _state.value.lyrics ?: return
        if (lyrics.lines.isEmpty()) return

        val endAt = lyrics.duration?.takeIf { it > 0 } ?: lyrics.lines.last().end
        if (endAt <= 0) return

        val remaining = endAt - clock.position()
        val waitSeconds = delaySeconds ?: (max(remaining, 0.0) + END_PADDING_SECONDS)

        endOfSongJob = scope.launch {
            delay((waitSeconds * 1000).toLong().coerceAtLeast(1200))
            if (_state.value.song == null) return@launch
            if (_state.value.phase == Phase.LISTENING || _state.value.phase == Phase.IDENTIFYING) return@launch
            _state.update { it.copy(status = "Checking for the next song…") }
            endOfSongScan = true
            scan()
        }
    }

    /* ------------------------------------------------------------------ */
    /* Clock                                                              */
    /* ------------------------------------------------------------------ */

    private fun fail(message: String, keepSong: Boolean) {
        _state.update { state ->
            state.copy(
                phase = when {
                    keepSong && state.song != null -> Phase.READY
                    else -> Phase.IDLE
                },
                status = message,
                error = message,
                progress = 0f,
            )
        }
    }

    private fun startTicker() {
        scope.launch {
            while (isActive) {
                refreshPosition()
                delay(TICK_MS)
            }
        }
    }

    private fun refreshPosition() {
        val snapshot = _state.value
        val lyrics = snapshot.lyrics ?: return
        val position = clock.position()
        val index = if (lyrics.synced) lyrics.indexAt(position) else -1

        if (abs(position - snapshot.positionSeconds) > 0.015 || index != snapshot.activeIndex) {
            _state.update { it.copy(positionSeconds = position, activeIndex = index) }
        }
    }

    private fun friendlyCaptureError(error: Exception): String = when (error) {
        is SecurityException -> "Microphone permission denied"
        is IllegalStateException -> error.message ?: "Microphone unavailable"
        else -> "Recording failed: ${error.message ?: error.javaClass.simpleName}"
    }

    private companion object {
        const val SILENT_RMS = 0.0035
        const val RESYNC_SECONDS = 2.5
        const val RETRY_SECONDS = 15L
        const val RETRY_PAUSE_MS = 1200L
        const val OUTRO_POLL_SECONDS = 20.0
        const val END_PADDING_SECONDS = 2.0
        const val IDLE_ATTEMPTS = 3
        const val TICK_MS = 64L
    }
}
