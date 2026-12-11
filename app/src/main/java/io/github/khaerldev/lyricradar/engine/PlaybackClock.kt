package io.github.khaerldev.lyricradar.engine

import android.os.SystemClock

/**
 * Monotonic song-position clock: one anchor (position + elapsedRealtime) and a
 * difference. A failed re-detection can never move the lyrics, because only an
 * explicit [setPosition] changes the anchor.
 */
class PlaybackClock {

    private var anchorPosition = 0.0
    private var anchorAtNanos = SystemClock.elapsedRealtimeNanos()
    private var pausedAtNanos: Long? = null

    var duration: Double? = null

    val isPaused: Boolean
        get() = pausedAtNanos != null

    fun setPosition(position: Double) {
        anchorPosition = position.coerceAtLeast(0.0)
        anchorAtNanos = SystemClock.elapsedRealtimeNanos()
    }

    fun position(): Double {
        val paused = pausedAtNanos
        val elapsed = if (paused != null) {
            (paused - anchorAtNanos) / 1_000_000_000.0
        } else {
            (SystemClock.elapsedRealtimeNanos() - anchorAtNanos) / 1_000_000_000.0
        }
        val raw = anchorPosition + elapsed
        val limit = duration
        return if (limit != null && limit > 0) raw.coerceIn(0.0, limit) else raw.coerceAtLeast(0.0)
    }

    fun nudge(delta: Double) {
        setPosition(position() + delta)
    }

    fun pause() {
        if (pausedAtNanos == null) {
            anchorPosition = position()
            anchorAtNanos = SystemClock.elapsedRealtimeNanos()
            pausedAtNanos = anchorAtNanos
        }
    }

    fun resume() {
        if (pausedAtNanos != null) {
            pausedAtNanos = null
            anchorAtNanos = SystemClock.elapsedRealtimeNanos()
        }
    }

    fun togglePause() {
        if (isPaused) resume() else pause()
    }
}
