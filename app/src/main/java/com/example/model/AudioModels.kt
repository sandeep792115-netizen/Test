package com.example.model

enum class LibrarySection(val label: String) {
    ALL_SONGS("All Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists"),
    FAVORITES("Favorites"),
    RECENTLY_PLAYED("Recent"),
    MOST_PLAYED("Most Played"),
    RECENTLY_ADDED("Added"),
    HIDDEN("Hidden")
}

enum class SortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DURATION("Duration"),
    DATE_ADDED("Date Added"),
    PLAY_COUNT("Play Count"),
    YEAR("Year")
}

enum class SortDirection(val label: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

enum class RepeatModeOption(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

enum class OutputDeviceType(val key: String, val label: String) {
    SPEAKER("speaker", "Phone Speaker"),
    WIRED_HEADPHONES("wired", "Wired Headphones"),
    BLUETOOTH("bluetooth", "Bluetooth Audio"),
    USB_DAC("usb_dac", "USB DAC / Audio"),
    OTHER("other", "External Output");

    companion object {
        fun fromKey(key: String): OutputDeviceType =
            entries.firstOrNull { it.key == key } ?: SPEAKER
    }
}

data class AudioDeviceInfoState(
    val type: OutputDeviceType = OutputDeviceType.SPEAKER,
    val name: String = "Device Speaker",
    val supportedSampleRates: List<Int> = emptyList(),
    val spatialAudioSupported: Boolean = false,
    val spatialAudioAvailable: Boolean = false
)

data class AudioTrack(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long = -1L,
    val genre: String = "Unknown Genre",
    val year: Int = 0,
    val trackNumber: Int = 0,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val formatLabel: String = "AUDIO",
    val isLosslessFormat: Boolean = false,
    val sampleRateHz: Int = 0,
    val bitrateKbps: Int = 0,
    val bitDepth: Int = 0,
    val channelCount: Int = 2,
    val folderName: String = "Music",
    val folderPath: String = "",
    val fileName: String = "",
    val artworkUri: String? = null,
    val dateAddedSec: Long = 0L,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val totalListenMs: Long = 0L,
    val replayGainDb: Float? = null,
    val sidecarLrcUri: String? = null
) {
    val isHiRes: Boolean
        get() = isLosslessFormat && (sampleRateHz > 48_000 || bitDepth > 16)

    val shortTechLabel: String
        get() {
            val parts = mutableListOf(formatLabel)
            if (sampleRateHz > 0) {
                val khz = if (sampleRateHz % 1000 == 0) {
                    "${sampleRateHz / 1000} kHz"
                } else {
                    String.format("%.1f kHz", sampleRateHz / 1000.0)
                }
                parts.add(khz)
            }
            if (bitDepth > 0 && isLosslessFormat) {
                parts.add("${bitDepth}-bit")
            } else if (bitrateKbps > 0 && !isLosslessFormat) {
                parts.add("$bitrateKbps kbps")
            }
            return parts.joinToString(" · ")
        }
}

data class AlbumInfo(
    val key: String,
    val title: String,
    val artist: String,
    val year: Int,
    val artworkUri: String?,
    val tracks: List<AudioTrack>
)

data class ArtistInfo(
    val name: String,
    val albumCount: Int,
    val artworkUri: String?,
    val tracks: List<AudioTrack>
)

data class GenreInfo(
    val name: String,
    val tracks: List<AudioTrack>
)

data class FolderInfo(
    val path: String,
    val name: String,
    val tracks: List<AudioTrack>
)

data class AudioSignalPathInfo(
    val sourceFormat: String = "—",
    val sourceMime: String = "",
    val sourceLossless: Boolean = false,
    val sourceSampleRateHz: Int = 0,
    val sourceBitDepth: Int = 0,
    val sourceChannels: Int = 0,
    val sourceBitrateKbps: Int = 0,
    val decoderSummary: String = "Idle",
    val dspPassThrough: Boolean = true,
    val dspSummary: String = "Neutral pass-through",
    val dspInternalPrecision: String = "Bypassed",
    val outputDeviceName: String = "Device Speaker",
    val outputDeviceType: OutputDeviceType = OutputDeviceType.SPEAKER,
    val outputStatus: String = "Standard Android audio mixer",
    val endToEndNote: String = "No active stream"
)

object FormatClassifier {
    private val losslessExts = setOf("flac", "wav", "alac", "aiff", "aif", "pcm", "wv", "ape", "dsf", "dff")
    private val losslessMimes = setOf(
        "audio/flac", "audio/x-flac", "audio/wav", "audio/x-wav", "audio/vnd.wave",
        "audio/alac", "audio/aiff", "audio/x-aiff", "audio/raw", "audio/L16", "audio/L24"
    )

    val supportedAudioExtensions = setOf(
        "flac", "wav", "alac", "aiff", "aif", "mp3", "aac", "m4a", "ogg", "oga",
        "opus", "wma", "amr", "3ga", "mid", "midi", "mka", "webm"
    )

    val supportedVideoExtensions = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3gpp", "ts", "flv", "wmv"
    )

    fun isLossless(mimeType: String, fileName: String): Boolean {
        val lowerMime = mimeType.lowercase()
        if (lowerMime in losslessMimes) return true
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in losslessExts
    }

    fun formatLabel(mimeType: String, fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank() && ext.length <= 5) return ext.uppercase()
        return when {
            mimeType.contains("flac", true) -> "FLAC"
            mimeType.contains("wav", true) -> "WAV"
            mimeType.contains("alac", true) -> "ALAC"
            mimeType.contains("opus", true) -> "OPUS"
            mimeType.contains("ogg", true) || mimeType.contains("vorbis", true) -> "OGG"
            mimeType.contains("mp4", true) || mimeType.contains("aac", true) -> "AAC"
            mimeType.contains("mpeg", true) -> "MP3"
            else -> "AUDIO"
        }
    }

    fun channelsLabel(channels: Int): String = when (channels) {
        1 -> "Mono (1.0)"
        2 -> "Stereo (2.0)"
        6 -> "5.1 Surround"
        8 -> "7.1 Surround"
        else -> if (channels > 0) "${channels}ch" else "—"
    }
}
