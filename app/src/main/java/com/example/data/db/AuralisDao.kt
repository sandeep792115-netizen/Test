package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AuralisDao {
    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId, position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTracksOnce(playlistId: Long): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(entity: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<String>) {
        clearPlaylistTracks(playlistId)
        val rows = trackIds.mapIndexed { idx, tid ->
            PlaylistTrackEntity(playlistId = playlistId, trackId = tid, position = idx)
        }
        if (rows.isNotEmpty()) insertPlaylistTracks(rows)
    }

    // Track stats & metadata overrides
    @Query("SELECT * FROM track_stats")
    fun observeTrackStats(): Flow<List<TrackStatsEntity>>

    @Query("SELECT * FROM track_stats")
    suspend fun getTrackStatsOnce(): List<TrackStatsEntity>

    @Query("SELECT * FROM track_stats WHERE trackId = :trackId")
    suspend fun getTrackStats(trackId: String): TrackStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackStats(entity: TrackStatsEntity)

    // EQ Templates
    @Query("SELECT * FROM eq_templates ORDER BY updatedAt DESC")
    fun observeEqTemplates(): Flow<List<EqTemplateEntity>>

    @Query("SELECT * FROM eq_templates ORDER BY updatedAt DESC")
    suspend fun getEqTemplatesOnce(): List<EqTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEqTemplate(entity: EqTemplateEntity)

    @Query("DELETE FROM eq_templates WHERE id = :id")
    suspend fun deleteEqTemplate(id: String)

    // Custom Themes
    @Query("SELECT * FROM custom_themes ORDER BY updatedAt DESC")
    fun observeCustomThemes(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes ORDER BY updatedAt DESC")
    suspend fun getCustomThemesOnce(): List<CustomThemeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomTheme(entity: CustomThemeEntity)

    @Query("DELETE FROM custom_themes WHERE id = :id")
    suspend fun deleteCustomTheme(id: String)

    // Lyrics
    @Query("SELECT * FROM lyrics WHERE trackId = :trackId")
    suspend fun getLyrics(trackId: String): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)

    @Query("DELETE FROM lyrics WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: String)

    // Video library & history
    @Query("SELECT * FROM video_progress ORDER BY lastPlayedAt DESC, title ASC")
    fun observeVideos(): Flow<List<VideoProgressEntity>>

    @Query("SELECT * FROM video_progress WHERE videoId = :videoId")
    suspend fun getVideo(videoId: String): VideoProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(entity: VideoProgressEntity)

    @Query("DELETE FROM video_progress WHERE videoId = :videoId")
    suspend fun deleteVideo(videoId: String)

    // Per-device audio profiles
    @Query("SELECT * FROM audio_profiles")
    fun observeAudioProfiles(): Flow<List<AudioProfileEntity>>

    @Query("SELECT * FROM audio_profiles")
    suspend fun getAudioProfilesOnce(): List<AudioProfileEntity>

    @Query("SELECT * FROM audio_profiles WHERE deviceTypeKey = :key")
    suspend fun getAudioProfile(key: String): AudioProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioProfile(entity: AudioProfileEntity)

    @Query("DELETE FROM audio_profiles WHERE deviceTypeKey = :key")
    suspend fun deleteAudioProfile(key: String)

    // Scanned SAF folders/files
    @Query("SELECT * FROM scanned_sources ORDER BY displayName ASC")
    fun observeScannedSources(): Flow<List<ScannedSourceEntity>>

    @Query("SELECT * FROM scanned_sources")
    suspend fun getScannedSourcesOnce(): List<ScannedSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScannedSource(entity: ScannedSourceEntity)

    @Query("DELETE FROM scanned_sources WHERE uri = :uri")
    suspend fun deleteScannedSource(uri: String)

    // Queue history
    @Query("SELECT * FROM queue_history ORDER BY playedAt DESC LIMIT 100")
    fun observeQueueHistory(): Flow<List<QueueHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueHistory(entity: QueueHistoryEntity)

    @Query("DELETE FROM queue_history WHERE id NOT IN (SELECT id FROM queue_history ORDER BY playedAt DESC LIMIT 100)")
    suspend fun trimQueueHistory()
}
