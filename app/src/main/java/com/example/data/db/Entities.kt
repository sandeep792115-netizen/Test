package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val artworkUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "position"])
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int
)

@Entity(tableName = "track_stats")
data class TrackStatsEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val totalListenMs: Long = 0L,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val customTitle: String? = null,
    val customArtist: String? = null,
    val customAlbum: String? = null,
    val customGenre: String? = null,
    val customYear: Int? = null,
    val customArtworkUri: String? = null,
    val replayGainDb: Float? = null
)

@Entity(tableName = "eq_templates")
data class EqTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bandCountKey: String,
    val frequenciesCsv: String,
    val gainsCsv: String,
    val preampDb: Float = 0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val configJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val rawText: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_progress")
data class VideoProgressEntity(
    @PrimaryKey val videoId: String,
    val uri: String,
    val title: String,
    val fileName: String,
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val folderName: String = "Videos",
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val subtitleUri: String? = null,
    val subtitleOffsetMs: Long = 0L
)

@Entity(tableName = "audio_profiles")
data class AudioProfileEntity(
    @PrimaryKey val deviceTypeKey: String,
    val dspConfigJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scanned_sources")
data class ScannedSourceEntity(
    @PrimaryKey val uri: String,
    val displayName: String,
    val isTree: Boolean,
    val mediaKind: String // "audio" or "video"
)

@Entity(tableName = "queue_history")
data class QueueHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis()
)
