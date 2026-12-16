package com.example.data.library

import com.example.model.AudioTrack

object M3uCodec {
    fun export(playlistName: String, tracks: List<AudioTrack>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:$playlistName")
        for (t in tracks) {
            val sec = (t.durationMs / 1000L).coerceAtLeast(0L)
            appendLine("#EXTINF:$sec,${t.artist} - ${t.title}")
            appendLine(t.uri)
        }
    }

    data class ImportedM3u(
        val suggestedName: String,
        val matchedTrackIds: List<String>,
        val unmatchedCount: Int
    )

    fun import(raw: String, fallbackName: String, library: List<AudioTrack>): ImportedM3u {
        var name = fallbackName
        val entries = mutableListOf<String>()
        for (rawLine in raw.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#PLAYLIST:", ignoreCase = true)) {
                val parsed = line.substringAfter(':').trim()
                if (parsed.isNotEmpty()) name = parsed
                continue
            }
            if (line.startsWith("#")) continue
            entries.add(line)
        }

        val byUri = library.associateBy { it.uri }
        val byFile = library.groupBy { it.fileName.lowercase() }
        val byTitle = library.groupBy { it.title.lowercase() }

        val matched = mutableListOf<String>()
        var unmatched = 0
        for (entry in entries) {
            val direct = byUri[entry]
            if (direct != null) {
                matched.add(direct.id)
                continue
            }
            val baseName = entry.substringAfterLast('/').substringAfterLast('\\').lowercase()
            val byName = byFile[baseName]?.firstOrNull()
            if (byName != null) {
                matched.add(byName.id)
                continue
            }
            val stem = baseName.substringBeforeLast('.').trim()
            val byStem = byTitle[stem]?.firstOrNull()
            if (byStem != null) {
                matched.add(byStem.id)
            } else {
                unmatched++
            }
        }
        return ImportedM3u(name, matched, unmatched)
    }
}
