package io.github.khaerldev.lyricradar.lyrics

import io.github.khaerldev.lyricradar.model.LyricLine

/**
 * LRC parser.
 *
 * Handles `[mm:ss.xx]`, multiple timestamps on one line, `[offset:±ms]`
 * and strips enhanced-LRC word timings (`<mm:ss.xx>`).
 */
object LrcParser {

    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val wordTag = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")

    fun parse(text: String?, duration: Double? = null): List<LyricLine> {
        if (text.isNullOrBlank()) return emptyList()

        val offsetSeconds = offsetTag.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
            ?.div(1000.0) ?: 0.0

        val stamped = mutableListOf<Pair<Double, String>>()
        for (row in text.split('\n')) {
            val stamps = timeTag.findAll(row).toList()
            if (stamps.isEmpty()) continue

            val content = wordTag.replace(timeTag.replace(row, ""), "").trim()
            for (match in stamps) {
                val minutes = match.groupValues[1].toInt()
                val seconds = match.groupValues[2].toInt()
                val fraction = match.groupValues[3].padEnd(3, '0').take(3).ifBlank { "0" }
                val start = minutes * 60 + seconds + fraction.toInt() / 1000.0 + offsetSeconds
                stamped += start to content
            }
        }

        if (stamped.isEmpty()) return emptyList()
        stamped.sortBy { it.first }

        // LRC files often repeat a timestamped line; drop near-duplicates.
        val deduped = mutableListOf<Pair<Double, String>>()
        for (entry in stamped) {
            val previous = deduped.lastOrNull()
            if (previous != null && kotlin.math.abs(entry.first - previous.first) < 0.05) continue
            deduped += entry
        }

        val total = duration ?: 0.0
        return deduped.mapIndexed { index, (start, content) ->
            var end = if (index + 1 < deduped.size) deduped[index + 1].first else start + 6.0
            if (index == deduped.lastIndex && total > start + 1) end = total
            LyricLine(
                start = start.coerceAtLeast(0.0),
                end = maxOf(end, start + 0.4),
                text = content,
            )
        }
    }
}
