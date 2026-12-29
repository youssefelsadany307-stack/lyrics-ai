package com.ailyrics.player.lyrics

import com.ailyrics.player.model.LyricLine
import java.util.Locale

/**
 * Parses and serializes standard LRC format `[mm:ss.xx] text` and finds the active lyric line
 * for a given playback position.
 */
object LrcParser {
    private val linePattern = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")

    fun parse(lrcContent: String): List<LyricLine> {
        val raw = mutableListOf<Pair<Long, String>>()
        for (rawLine in lrcContent.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val match = linePattern.find(trimmed) ?: continue
            val minutes = match.groupValues[1].toLongOrNull() ?: continue
            val seconds = match.groupValues[2].toLongOrNull() ?: continue
            val fractionStr = match.groupValues[3]
            val millis = when (fractionStr.length) {
                0 -> 0L
                1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
                else -> fractionStr.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isEmpty()) continue
            val startMs = minutes * 60_000L + seconds * 1_000L + millis
            raw.add(startMs to text)
        }

        val sorted = raw.sortedBy { it.first }
        return sorted.mapIndexed { index, (startMs, text) ->
            val nextStart = sorted.getOrNull(index + 1)?.first ?: (startMs + 5_000L)
            LyricLine(
                startMs = startMs,
                endMs = maxOf(startMs + 500L, nextStart),
                text = text,
            )
        }
    }

    fun toLrc(lines: List<LyricLine>): String =
        lines.joinToString("\n") { line ->
            val totalSeconds = line.startMs / 1_000L
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            val centis = (line.startMs % 1_000L) / 10L
            String.format(Locale.US, "[%02d:%02d.%02d] %s", minutes, seconds, centis, line.text)
        }

    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
