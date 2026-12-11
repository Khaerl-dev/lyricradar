package io.github.khaerldev.lyricradar.model

/** One line of (optionally timed) lyrics. */
data class LyricLine(
    val start: Double,
    val end: Double,
    val text: String,
)

/** A full lyrics document; [synced] is false for plain-text lyrics. */
data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val duration: Double? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val source: String = "LRCLIB",
) {
    /** Index of the line being sung at [position], or -1 before the first one. */
    fun indexAt(position: Double): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].start <= position) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}

/** A recognised track. */
data class Song(
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    /** Song position, in seconds, at the start of the uploaded audio. */
    val offset: Double? = null,
    val key: String? = null,
) {
    val display: String
        get() = if (artist.isBlank()) title else "$artist — $title"

    fun sameAs(other: Song): Boolean =
        title.equals(other.title, ignoreCase = true) &&
            artist.equals(other.artist, ignoreCase = true)
}
