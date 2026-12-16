package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.AudioProfileEntity
import com.example.data.db.AuralisDao
import com.example.data.db.CustomThemeEntity
import com.example.data.db.EqTemplateEntity
import com.example.data.db.LyricsEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.QueueHistoryEntity
import com.example.data.db.ScannedSourceEntity
import com.example.data.db.TrackStatsEntity
import com.example.data.db.VideoProgressEntity
import com.example.data.library.AudioUtils
import com.example.data.library.BackupCodec
import com.example.data.library.LrcParser
import com.example.data.library.MediaScanner
import com.example.data.prefs.SettingsRepository
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.EqBandCount
import com.example.model.EqPreset
import com.example.model.ListeningStats
import com.example.model.OutputDeviceType
import com.example.model.PlaylistInfo
import com.example.model.QueueHistoryEntry
import com.example.model.SavedThemeProfile
import com.example.model.SmartPlaylistType
import com.example.model.ThemeConfig
import com.example.model.TrackLyrics
import com.example.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class AuralisRepository(
    private val context: Context,
    private val dao: AuralisDao,
    val settings: SettingsRepository,
    val scanner: MediaScanner
) {
    private val _rawTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val allTracksWithHidden: Flow<List<AudioTrack>> = combine(_rawTracks, dao.observeTrackStats()) { raw, stats ->
        val statsMap = stats.associateBy { it.trackId }
        raw.map { t ->
            val s = statsMap[t.id]
            if (s == null) t else t.copy(
                title = s.customTitle?.takeIf { it.isNotBlank() } ?: t.title,
                artist = s.customArtist?.takeIf { it.isNotBlank() } ?: t.artist,
                album = s.customAlbum?.takeIf { it.isNotBlank() } ?: t.album,
                genre = s.customGenre?.takeIf { it.isNotBlank() } ?: t.genre,
                year = s.customYear ?: t.year,
                artworkUri = s.customArtworkUri?.takeIf { it.isNotBlank() } ?: t.artworkUri,
                playCount = s.playCount,
                lastPlayedAt = s.lastPlayedAt,
                totalListenMs = s.totalListenMs,
                isFavorite = s.isFavorite,
                isHidden = s.isHidden,
                replayGainDb = s.replayGainDb
            )
        }
    }

    val playlists: Flow<List<PlaylistInfo>> =
        combine(dao.observePlaylists(), dao.observeAllPlaylistTracks()) { pls, rows ->
            val grouped = rows.groupBy { it.playlistId }
            pls.map { pl ->
                PlaylistInfo(
                    id = pl.id,
                    name = pl.name,
                    description = pl.description,
                    artworkUri = pl.artworkUri,
                    createdAt = pl.createdAt,
                    trackIds = grouped[pl.id]?.sortedBy { it.position }?.map { it.trackId } ?: emptyList()
                )
            }
        }

    val customEqTemplates: Flow<List<EqPreset>> = dao.observeEqTemplates().map { list ->
        list.map { e ->
            val freqs = e.frequenciesCsv.split(',').mapNotNull { it.toFloatOrNull() }
            val gains = e.gainsCsv.split(',').mapNotNull { it.toFloatOrNull() }
            EqPreset(
                id = e.id,
                name = e.name,
                isBuiltIn = false,
                bandCount = runCatching { EqBandCount.valueOf(e.bandCountKey) }.getOrDefault(EqBandCount.TEN),
                frequenciesHz = freqs,
                gainsDb = gains,
                preampDb = e.preampDb
            )
        }
    }

    val savedThemes: Flow<List<SavedThemeProfile>> = dao.observeCustomThemes().map { list ->
        list.mapNotNull { e ->
            runCatching {
                SavedThemeProfile(e.id, e.name, BackupCodec.themeConfigFromJson(JSONObject(e.configJson)))
            }.getOrNull()
        }
    }

    val videos: Flow<List<VideoItem>> = dao.observeVideos().map { list ->
        list.map { v ->
            VideoItem(
                id = v.videoId,
                uri = v.uri,
                title = v.title,
                fileName = v.fileName,
                mimeType = v.mimeType,
                formatLabel = v.fileName.substringAfterLast('.', "VIDEO").uppercase().take(5),
                durationMs = v.durationMs,
                sizeBytes = v.sizeBytes,
                width = v.width,
                height = v.height,
                folderName = v.folderName,
                lastPositionMs = v.lastPositionMs,
                lastPlayedAt = v.lastPlayedAt,
                subtitleUri = v.subtitleUri,
                subtitleOffsetMs = v.subtitleOffsetMs
            )
        }
    }

    val audioProfiles: Flow<Map<OutputDeviceType, DspConfig>> = dao.observeAudioProfiles().map { list ->
        list.mapNotNull { e ->
            runCatching {
                OutputDeviceType.fromKey(e.deviceTypeKey) to BackupCodec.dspConfigFromJson(JSONObject(e.dspConfigJson))
            }.getOrNull()
        }.toMap()
    }

    val scannedSources: Flow<List<ScannedSourceEntity>> = dao.observeScannedSources()
    val queueHistory: Flow<List<QueueHistoryEntry>> = dao.observeQueueHistory().map { list ->
        list.map { QueueHistoryEntry(it.id, it.trackId, it.playedAt) }
    }

    fun getCurrentRawTracks(): List<AudioTrack> = _rawTracks.value

    suspend fun refreshLibrary(): Int {
        _isScanning.value = true
        return try {
            val sources = dao.getScannedSourcesOnce()
            val scanned = scanner.scanAudio(sources)
            _rawTracks.value = scanned
            scanned.size
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun addAudioFolder(uri: Uri, displayName: String) {
        dao.upsertScannedSource(ScannedSourceEntity(uri.toString(), displayName, isTree = true, mediaKind = "audio"))
        refreshLibrary()
    }

    suspend fun addAudioFiles(uris: List<Uri>): List<AudioTrack> {
        val added = mutableListOf<AudioTrack>()
        for (u in uris) {
            val name = scanner.queryDisplayName(u) ?: "Audio"
            dao.upsertScannedSource(ScannedSourceEntity(u.toString(), name, isTree = false, mediaKind = "audio"))
            scanner.scanSingleAudioUri(u)?.let { added.add(it) }
        }
        refreshLibrary()
        return added
    }

    suspend fun removeScannedSource(uri: String) {
        dao.deleteScannedSource(uri)
        refreshLibrary()
    }

    suspend fun generateAndImportCalibrationTone(): Result<AudioTrack> {
        val res = AudioUtils.generateCalibrationWav(context)
        val file = res.getOrElse { return Result.failure(it) }
        refreshLibrary()
        val uriStr = Uri.fromFile(file).toString()
        val match = _rawTracks.value.firstOrNull { it.uri == uriStr }
            ?: return Result.failure(IllegalStateException("Calibration file created but not indexed."))
        return Result.success(match)
    }

    // Track stats & metadata overrides
    suspend fun toggleFavorite(trackId: String): Boolean {
        val cur = dao.getTrackStats(trackId) ?: TrackStatsEntity(trackId)
        val next = !cur.isFavorite
        dao.upsertTrackStats(cur.copy(isFavorite = next))
        return next
    }

    suspend fun setHidden(trackId: String, hidden: Boolean) {
        val cur = dao.getTrackStats(trackId) ?: TrackStatsEntity(trackId)
        dao.upsertTrackStats(cur.copy(isHidden = hidden))
    }

    suspend fun recordPlay(trackId: String) {
        val now = System.currentTimeMillis()
        val cur = dao.getTrackStats(trackId) ?: TrackStatsEntity(trackId)
        dao.upsertTrackStats(cur.copy(playCount = cur.playCount + 1, lastPlayedAt = now))
        dao.insertQueueHistory(QueueHistoryEntity(trackId = trackId, playedAt = now))
        dao.trimQueueHistory()
    }

    suspend fun addListenTime(trackId: String, deltaMs: Long) {
        if (deltaMs <= 0L) return
        val cur = dao.getTrackStats(trackId) ?: TrackStatsEntity(trackId)
        dao.upsertTrackStats(cur.copy(totalListenMs = cur.totalListenMs + deltaMs))
    }

    suspend fun updateTrackMetadata(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int?,
        artworkUri: String?
    ) {
        val cur = dao.getTrackStats(trackId) ?: TrackStatsEntity(trackId)
        dao.upsertTrackStats(
            cur.copy(
                customTitle = title.trim().ifBlank { null },
                customArtist = artist.trim().ifBlank { null },
                customAlbum = album.trim().ifBlank { null },
                customGenre = genre.trim().ifBlank { null },
                customYear = year?.takeIf { it > 0 },
                customArtworkUri = artworkUri?.takeIf { it.isNotBlank() }
            )
        )
    }

    // Playlists
    suspend fun createPlaylist(name: String, description: String = "", trackIds: List<String> = emptyList(), artworkUri: String? = null): Long {
        val id = dao.insertPlaylist(
            PlaylistEntity(name = name.trim().ifBlank { "Untitled Playlist" }, description = description.trim(), artworkUri = artworkUri)
        )
        if (trackIds.isNotEmpty()) dao.replacePlaylistTracks(id, trackIds)
        return id
    }

    suspend fun updatePlaylistMeta(id: Long, name: String, description: String, artworkUri: String?) {
        val existing = dao.getPlaylistsOnce().firstOrNull { it.id == id } ?: return
        dao.updatePlaylist(existing.copy(name = name.trim().ifBlank { existing.name }, description = description.trim(), artworkUri = artworkUri))
    }

    suspend fun deletePlaylist(id: Long) {
        dao.clearPlaylistTracks(id)
        dao.deletePlaylist(id)
    }

    suspend fun duplicatePlaylist(id: Long): Long? {
        val existing = dao.getPlaylistsOnce().firstOrNull { it.id == id } ?: return null
        val tids = dao.getPlaylistTracksOnce(id).map { it.trackId }
        return createPlaylist("${existing.name} (Copy)", existing.description, tids, existing.artworkUri)
    }

    suspend fun mergePlaylists(sourceId: Long, targetId: Long) {
        if (sourceId == targetId) return
        val src = dao.getPlaylistTracksOnce(sourceId).map { it.trackId }
        val dst = dao.getPlaylistTracksOnce(targetId).map { it.trackId }
        val merged = (dst + src).distinct()
        dao.replacePlaylistTracks(targetId, merged)
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.trackId }
        dao.replacePlaylistTracks(playlistId, current + trackIds)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, position: Int) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.trackId }.toMutableList()
        if (position in current.indices) {
            current.removeAt(position)
            dao.replacePlaylistTracks(playlistId, current)
        }
    }

    suspend fun reorderPlaylist(playlistId: Long, newOrder: List<String>) {
        dao.replacePlaylistTracks(playlistId, newOrder)
    }

    // EQ Templates
    suspend fun saveEqTemplate(preset: EqPreset) {
        dao.upsertEqTemplate(
            EqTemplateEntity(
                id = preset.id.ifBlank { "eq_${UUID.randomUUID()}" },
                name = preset.name.trim().ifBlank { "Custom EQ" },
                bandCountKey = preset.bandCount.name,
                frequenciesCsv = preset.frequenciesHz.joinToString(","),
                gainsCsv = preset.gainsDb.joinToString(","),
                preampDb = preset.preampDb,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteEqTemplate(id: String) = dao.deleteEqTemplate(id)

    // Custom Themes
    suspend fun saveCustomTheme(name: String, config: ThemeConfig, id: String = "theme_${UUID.randomUUID()}") {
        dao.upsertCustomTheme(
            CustomThemeEntity(
                id = id,
                name = name.trim().ifBlank { "My Theme" },
                configJson = BackupCodec.themeConfigToJson(config).toString(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomTheme(id: String) = dao.deleteCustomTheme(id)

    // Per-device audio profiles
    suspend fun saveDeviceProfile(type: OutputDeviceType, config: DspConfig) {
        dao.upsertAudioProfile(
            AudioProfileEntity(type.key, BackupCodec.dspConfigToJson(config).toString(), System.currentTimeMillis())
        )
    }

    suspend fun loadDeviceProfile(type: OutputDeviceType): DspConfig? {
        val row = dao.getAudioProfile(type.key) ?: return null
        return runCatching { BackupCodec.dspConfigFromJson(JSONObject(row.dspConfigJson)) }.getOrNull()
    }

    suspend fun deleteDeviceProfile(type: OutputDeviceType) = dao.deleteAudioProfile(type.key)

    // Lyrics
    suspend fun loadLyricsForTrack(track: AudioTrack): TrackLyrics = withContext(Dispatchers.IO) {
        dao.getLyrics(track.id)?.let {
            return@withContext LrcParser.parse(track.id, it.rawText)
        }
        // Check sidecar .lrc discovered in SAF folder
        if (!track.sidecarLrcUri.isNullOrBlank()) {
            val raw = runCatching {
                context.contentResolver.openInputStream(Uri.parse(track.sidecarLrcUri))
                    ?.bufferedReader()?.readText()
            }.getOrNull()
            if (!raw.isNullOrBlank()) {
                return@withContext LrcParser.parse(track.id, raw)
            }
        }
        // Check embedded ID3v2 USLT lyrics
        val embedded = AudioUtils.inspectTrack(context, track).embeddedLyrics
        if (!embedded.isNullOrBlank()) {
            return@withContext LrcParser.parse(track.id, embedded)
        }
        TrackLyrics(track.id, "", emptyList(), isSynced = false)
    }

    suspend fun saveLyrics(trackId: String, rawText: String) {
        if (rawText.isBlank()) dao.deleteLyrics(trackId)
        else dao.upsertLyrics(LyricsEntity(trackId, rawText, System.currentTimeMillis()))
    }

    // Videos
    suspend fun addVideos(uris: List<Uri>): List<VideoItem> {
        val added = mutableListOf<VideoItem>()
        for (u in uris) {
            val item = scanner.inspectVideoUri(u) ?: continue
            val existing = dao.getVideo(item.id)
            dao.upsertVideo(
                VideoProgressEntity(
                    videoId = item.id,
                    uri = item.uri,
                    title = existing?.title ?: item.title,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    durationMs = item.durationMs.takeIf { it > 0 } ?: (existing?.durationMs ?: 0L),
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    folderName = item.folderName,
                    lastPositionMs = existing?.lastPositionMs ?: 0L,
                    lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                    subtitleUri = existing?.subtitleUri,
                    subtitleOffsetMs = existing?.subtitleOffsetMs ?: 0L
                )
            )
            added.add(item)
        }
        return added
    }

    suspend fun addVideoFolder(treeUri: Uri, displayName: String): Int {
        dao.upsertScannedSource(ScannedSourceEntity(treeUri.toString(), displayName, isTree = true, mediaKind = "video"))
        val items = scanner.scanSafVideoTree(treeUri)
        for (item in items) {
            val existing = dao.getVideo(item.id)
            dao.upsertVideo(
                VideoProgressEntity(
                    videoId = item.id,
                    uri = item.uri,
                    title = existing?.title ?: item.title,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    durationMs = existing?.durationMs ?: item.durationMs,
                    sizeBytes = item.sizeBytes,
                    width = existing?.width ?: item.width,
                    height = existing?.height ?: item.height,
                    folderName = item.folderName,
                    lastPositionMs = existing?.lastPositionMs ?: 0L,
                    lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                    subtitleUri = existing?.subtitleUri,
                    subtitleOffsetMs = existing?.subtitleOffsetMs ?: 0L
                )
            )
        }
        return items.size
    }

    suspend fun saveVideoProgress(videoId: String, positionMs: Long, durationMs: Long, subtitleUri: String?, subtitleOffsetMs: Long) {
        val existing = dao.getVideo(videoId) ?: return
        dao.upsertVideo(
            existing.copy(
                lastPositionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.takeIf { it > 0L } ?: existing.durationMs,
                lastPlayedAt = System.currentTimeMillis(),
                subtitleUri = subtitleUri,
                subtitleOffsetMs = subtitleOffsetMs
            )
        )
    }

    suspend fun deleteVideo(videoId: String) = dao.deleteVideo(videoId)

    // Backup & Restore
    suspend fun buildFullBackupJson(): String = withContext(Dispatchers.IO) {
        val eqs = dao.getEqTemplatesOnce().map { e ->
            EqPreset(
                id = e.id,
                name = e.name,
                isBuiltIn = false,
                bandCount = runCatching { EqBandCount.valueOf(e.bandCountKey) }.getOrDefault(EqBandCount.TEN),
                frequenciesHz = e.frequenciesCsv.split(',').mapNotNull { it.toFloatOrNull() },
                gainsDb = e.gainsCsv.split(',').mapNotNull { it.toFloatOrNull() },
                preampDb = e.preampDb
            )
        }
        val themes = dao.getCustomThemesOnce().mapNotNull { e ->
            runCatching { SavedThemeProfile(e.id, e.name, BackupCodec.themeConfigFromJson(JSONObject(e.configJson))) }.getOrNull()
        }
        val pls = dao.getPlaylistsOnce().map { pl ->
            BackupCodec.PlaylistBackup(pl.name, pl.description, dao.getPlaylistTracksOnce(pl.id).map { it.trackId })
        }
        val favs = dao.getTrackStatsOnce().filter { it.isFavorite }.map { it.trackId }
        val dps = dao.getAudioProfilesOnce().mapNotNull { e ->
            runCatching { e.deviceTypeKey to BackupCodec.dspConfigFromJson(JSONObject(e.dspConfigJson)) }.getOrNull()
        }.toMap()
        BackupCodec.exportFullBackup(
            BackupCodec.FullBackup(
                settings = settings.getSettingsOnce(),
                theme = settings.getThemeOnce(),
                dsp = settings.getDspOnce(),
                eqTemplates = eqs,
                savedThemes = themes,
                playlists = pls,
                favoriteTrackIds = favs,
                deviceProfiles = dps
            )
        )
    }

    suspend fun restoreFullBackupJson(json: String): BackupCodec.FullBackup? = withContext(Dispatchers.IO) {
        val backup = BackupCodec.importFullBackup(json) ?: return@withContext null
        settings.saveAppSettings(backup.settings)
        settings.saveThemeConfig(backup.theme)
        settings.saveDspConfig(backup.dsp)
        backup.eqTemplates.forEach { saveEqTemplate(it) }
        backup.savedThemes.forEach { saveCustomTheme(it.name, it.config, it.id) }
        backup.playlists.forEach { pl -> createPlaylist(pl.name, pl.description, pl.trackIds) }
        backup.favoriteTrackIds.forEach { tid ->
            val cur = dao.getTrackStats(tid) ?: TrackStatsEntity(tid)
            dao.upsertTrackStats(cur.copy(isFavorite = true))
        }
        backup.deviceProfiles.forEach { (k, v) ->
            saveDeviceProfile(OutputDeviceType.fromKey(k), v)
        }
        backup
    }

    companion object {
        fun computeSmartPlaylists(visibleTracks: List<AudioTrack>, nowMs: Long = System.currentTimeMillis()): List<PlaylistInfo> {
            val cutoff14d = nowMs - TimeUnit.DAYS.toMillis(14)
            return listOf(
                PlaylistInfo(
                    id = -1L,
                    name = SmartPlaylistType.FAVORITES.label,
                    description = SmartPlaylistType.FAVORITES.description,
                    trackIds = visibleTracks.filter { it.isFavorite }.map { it.id },
                    isSmart = true,
                    smartType = SmartPlaylistType.FAVORITES
                ),
                PlaylistInfo(
                    id = -2L,
                    name = SmartPlaylistType.RECENTLY_PLAYED.label,
                    description = SmartPlaylistType.RECENTLY_PLAYED.description,
                    trackIds = visibleTracks.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }.take(50).map { it.id },
                    isSmart = true,
                    smartType = SmartPlaylistType.RECENTLY_PLAYED
                ),
                PlaylistInfo(
                    id = -3L,
                    name = SmartPlaylistType.MOST_PLAYED.label,
                    description = SmartPlaylistType.MOST_PLAYED.description,
                    trackIds = visibleTracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(50).map { it.id },
                    isSmart = true,
                    smartType = SmartPlaylistType.MOST_PLAYED
                ),
                PlaylistInfo(
                    id = -4L,
                    name = SmartPlaylistType.RECENTLY_ADDED.label,
                    description = SmartPlaylistType.RECENTLY_ADDED.description,
                    trackIds = visibleTracks.sortedByDescending { it.dateAddedSec }.take(50).map { it.id },
                    isSmart = true,
                    smartType = SmartPlaylistType.RECENTLY_ADDED
                ),
                PlaylistInfo(
                    id = -5L,
                    name = SmartPlaylistType.FORGOTTEN_FAVORITES.label,
                    description = SmartPlaylistType.FORGOTTEN_FAVORITES.description,
                    trackIds = visibleTracks.filter { it.isFavorite && it.lastPlayedAt in 1..cutoff14d }.map { it.id },
                    isSmart = true,
                    smartType = SmartPlaylistType.FORGOTTEN_FAVORITES
                )
            )
        }

        fun computeListeningStats(visibleTracks: List<AudioTrack>, nowMs: Long = System.currentTimeMillis()): ListeningStats {
            val cutoff14d = nowMs - TimeUnit.DAYS.toMillis(14)
            val totalListen = visibleTracks.sumOf { it.totalListenMs }
            val totalPlays = visibleTracks.sumOf { it.playCount }
            val lossless = visibleTracks.count { it.isLosslessFormat }
            val hiRes = visibleTracks.count { it.isHiRes }
            val favs = visibleTracks.count { it.isFavorite }
            val mostPlayed = visibleTracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(10)
            val forgotten = visibleTracks.filter { it.isFavorite && it.lastPlayedAt in 1..cutoff14d }
                .sortedBy { it.lastPlayedAt }.take(10)

            // Offline local affinity recommendations: score unplayed/rarely played tracks by artist & genre affinity
            val artistAffinity = visibleTracks.groupBy { it.artist }.mapValues { (_, ts) ->
                ts.sumOf { it.playCount + if (it.isFavorite) 3 else 0 }
            }
            val genreAffinity = visibleTracks.groupBy { it.genre }.mapValues { (_, ts) ->
                ts.sumOf { it.playCount + if (it.isFavorite) 2 else 0 }
            }
            val recs = visibleTracks
                .filter { it.playCount <= 1 }
                .sortedByDescending { t ->
                    (artistAffinity[t.artist] ?: 0) * 3 + (genreAffinity[t.genre] ?: 0)
                }
                .take(10)

            val topArtists = visibleTracks
                .groupBy { it.artist }
                .mapValues { (_, ts) -> ts.sumOf { it.playCount } }
                .filterValues { it > 0 }
                .entries.sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value }

            return ListeningStats(
                totalListenMs = totalListen,
                totalPlays = totalPlays,
                totalTracks = visibleTracks.size,
                losslessTracks = lossless,
                hiResTracks = hiRes,
                favoriteTracks = favs,
                mostPlayed = mostPlayed,
                forgottenFavorites = forgotten,
                recommendations = recs,
                topArtists = topArtists
            )
        }
    }
}
