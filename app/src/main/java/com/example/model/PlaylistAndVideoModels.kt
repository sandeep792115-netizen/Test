package com.example.model

data class PlaylistInfo(
    val id: Long,
    val name: String,
    val description: String = "",
    val artworkUri: String? = null,
    val createdAt: Long = 0L,
    val trackIds: List<String> = emptyList(),
    val isSmart: Boolean = false,
    val smartType: SmartPlaylistType? = null
)

enum class SmartPlaylistType(val label: String, val description: String) {
    FAVORITES("Favorites", "Tracks you marked with a heart"),
    RECENTLY_PLAYED("Recently Played", "Your latest listening sessions"),
    MOST_PLAYED("Most Played", "Your top tracks by play count"),
    RECENTLY_ADDED("Recently Added", "Newest additions to your library"),
    FORGOTTEN_FAVORITES("Forgotten Favorites", "Loved tracks not played in 14+ days")
}

data class LrcLine(
    val timeMs: Long,
    val text: String
)

data class TrackLyrics(
    val trackId: String,
    val rawText: String,
    val lines: List<LrcLine>,
    val isSynced: Boolean
)

data class VideoItem(
    val id: String,
    val uri: String,
    val title: String,
    val fileName: String,
    val mimeType: String = "",
    val formatLabel: String = "VIDEO",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val folderName: String = "Videos",
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val subtitleUri: String? = null,
    val subtitleOffsetMs: Long = 0L
) {
    val resolutionLabel: String
        get() = when {
            width > 0 && height > 0 -> "${width}×${height}"
            else -> formatLabel
        }
}

enum class VideoAspectRatio(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    ORIGINAL("Original")
}

data class MediaTrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val isSelected: Boolean
)

enum class SleepTimerMode(val label: String) {
    DURATION("Countdown"),
    END_OF_TRACK("After Current Song"),
    END_OF_PLAYLIST("After Queue")
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val mode: SleepTimerMode = SleepTimerMode.DURATION,
    val totalDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val fadeDurationSec: Int = 15,
    val isFading: Boolean = false
)

data class ListeningStats(
    val totalListenMs: Long = 0L,
    val totalPlays: Int = 0,
    val totalTracks: Int = 0,
    val losslessTracks: Int = 0,
    val hiResTracks: Int = 0,
    val favoriteTracks: Int = 0,
    val mostPlayed: List<AudioTrack> = emptyList(),
    val forgottenFavorites: List<AudioTrack> = emptyList(),
    val recommendations: List<AudioTrack> = emptyList(),
    val topArtists: List<Pair<String, Int>> = emptyList()
)

data class AppSettings(
    val gaplessPlayback: Boolean = true,
    val crossfadeSec: Int = 0,
    val seekIntervalSec: Int = 10,
    val playbackSpeed: Float = 1.0f,
    val resumeOnStartup: Boolean = true,
    val autoSwitchDeviceProfile: Boolean = true,
    val autoRevertDsp: Boolean = true,
    val defaultSleepFadeSec: Int = 15,
    val swipeArtworkToSkip: Boolean = true,
    val doubleTapSeek: Boolean = true,
    val keepScreenOnInStudio: Boolean = false,
    val showFormatBadges: Boolean = true
)

data class QueueHistoryEntry(
    val id: Long,
    val trackId: String,
    val playedAt: Long
)

data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val isConnected: Boolean = false,
    val isAudioOnlyFromVideo: Boolean = false,
    val activeVideoAudioTitle: String? = null
)

data class DetailedAudioInfo(
    val title: String,
    val fileName: String,
    val uri: String,
    val mimeType: String,
    val codecMime: String,
    val formatLabel: String,
    val isLosslessDecode: Boolean,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val embeddedLyrics: String?
)
