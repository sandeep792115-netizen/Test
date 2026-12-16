package com.example.data.library

import com.example.model.LrcLine
import com.example.model.TrackLyrics

object LrcParser {
    private val timeRegex = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val metaTagRegex = Regex("""^\[(ar|ti|al|by|length|re|ve|au|offset):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(trackId: String, raw: String): TrackLyrics {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) {
            return TrackLyrics(trackId, "", emptyList(), isSynced = false)
        }

        var offsetMs = 0L
        val parsed = mutableListOf<LrcLine>()

        for (rawLine in cleaned.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val offMatch = offsetRegex.find(line)
            if (offMatch != null) {
                offsetMs = offMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            if (metaTagRegex.matches(line)) continue

            val matches = timeRegex.findAll(line).toList()
            if (matches.isNotEmpty()) {
                val text = line.replace(timeRegex, "").trim()
                for (m in matches) {
                    val min = m.groupValues[1].toLongOrNull() ?: 0L
                    val sec = m.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = m.groupValues.getOrElse(3) { "" }
                    val fracMs = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val total = (min * 60_000L + sec * 1_000L + fracMs + offsetMs).coerceAtLeast(0L)
                    if (text.isNotEmpty()) {
                        parsed.add(LrcLine(total, text))
                    }
                }
            }
        }

        return if (parsed.isNotEmpty()) {
            TrackLyrics(
                trackId = trackId,
                rawText = cleaned,
                lines = parsed.sortedBy { it.timeMs },
                isSynced = true
            )
        } else {
            val plain = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
                .mapIndexed { idx, txt -> LrcLine(idx * 1000L, txt) }
            TrackLyrics(trackId, cleaned, plain, isSynced = false)
        }
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val min = safe / 60_000L
        val sec = (safe % 60_000L) / 1000L
        val cs = (safe % 1000L) / 10L
        return String.format("[%02d:%02d.%02d]", min, sec, cs)
    }

    fun exportLrc(lines: List<LrcLine>): String =
        lines.joinToString("\n") { "${formatTimestamp(it.timeMs)}${it.text}" }
}

/**
 * Lightweight SRT / WebVTT subtitle parser used when applying custom subtitle sync offsets.
 */
object SubtitleParser {
    private val srtTime = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")
    private val vttShortTime = Regex("""(\d{1,2}):(\d{2})\.(\d{3})""")

    data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String)

    fun parse(raw: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split("\n\n")
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val arrowIdx = lines.indexOfFirst { it.contains("-->") }
            if (arrowIdx < 0) continue
            val parts = lines[arrowIdx].split("-->")
            if (parts.size < 2) continue
            val start = parseTime(parts[0].trim()) ?: continue
            val end = parseTime(parts[1].trim().substringBefore(' ')) ?: continue
            val text = lines.drop(arrowIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("""\{[^}]+}"""), "")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(SubtitleCue(start, end, text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseTime(s: String): Long? {
        srtTime.find(s)?.let { m ->
            val h = m.groupValues[1].toLong()
            val min = m.groupValues[2].toLong()
            val sec = m.groupValues[3].toLong()
            val ms = m.groupValues[4].toLong()
            return ((h * 60 + min) * 60 + sec) * 1000 + ms
        }
        vttShortTime.find(s)?.let { m ->
            val min = m.groupValues[1].toLong()
            val sec = m.groupValues[2].toLong()
            val ms = m.groupValues[3].toLong()
            return (min * 60 + sec) * 1000 + ms
        }
        return null
    }

    fun activeCueAt(cues: List<SubtitleCue>, positionMs: Long, offsetMs: Long): String {
        val query = positionMs - offsetMs
        return cues.firstOrNull { query in it.startMs..it.endMs }?.text ?: ""
    }
}
