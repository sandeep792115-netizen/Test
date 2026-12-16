package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.db.ScannedSourceEntity
import com.example.data.library.AudioUtils
import com.example.data.library.BackupCodec
import com.example.data.library.M3uCodec
import com.example.data.repository.AuralisRepository
import com.example.model.AppSettings
import com.example.model.AudioAnalysisTelemetry
import com.example.model.AudioDeviceInfoState
import com.example.model.AudioEffectsState
import com.example.model.AudioSignalPathInfo
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.EqBand
import com.example.model.EqBandCount
import com.example.model.EqPreset
import com.example.model.EqPresets
import com.example.model.EqRangeOption
import com.example.model.ListeningStats
import com.example.model.OutputDeviceType
import com.example.model.PlaybackUiState
import com.example.model.PlaylistInfo
import com.example.model.SavedThemeProfile
import com.example.model.SleepTimerState
import com.example.model.ThemeConfig
import com.example.model.TrackLyrics
import com.example.model.VideoItem
import com.example.model.VisualizerStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class AuralisViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    val playback = container.playbackHolder
    val dsp = container.dspController
    private val deviceMonitor = container.deviceMonitor

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val isScanning: StateFlow<Boolean> = repo.isScanning
    val playbackState: StateFlow<PlaybackUiState> = playback.uiState
    val sleepTimerState: StateFlow<SleepTimerState> = playback.sleepTimer.state
    val dspConfig: StateFlow<DspConfig> = dsp.config
    val telemetry: StateFlow<AudioAnalysisTelemetry> = dsp.telemetry
    val signalPath: StateFlow<AudioSignalPathInfo> = dsp.signalPath
    val currentDevice: StateFlow<AudioDeviceInfoState> = deviceMonitor.currentDevice

    val allTracksWithHidden: StateFlow<List<AudioTrack>> = repo.allTracksWithHidden
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleTracks: StateFlow<List<AudioTrack>> = allTracksWithHidden
        .map { list -> list.filterNot { it.isHidden } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hiddenTracks: StateFlow<List<AudioTrack>> = allTracksWithHidden
        .map { list -> list.filter { it.isHidden } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userPlaylists: StateFlow<List<PlaylistInfo>> = repo.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartPlaylists: StateFlow<List<PlaylistInfo>> = visibleTracks
        .map { AuralisRepository.computeSmartPlaylists(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customEqTemplates: StateFlow<List<EqPreset>> = repo.customEqTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedThemes: StateFlow<List<SavedThemeProfile>> = repo.savedThemes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<VideoItem>> = repo.videos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioProfiles: StateFlow<Map<OutputDeviceType, DspConfig>> = repo.audioProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val scannedSources: StateFlow<List<ScannedSourceEntity>> = repo.scannedSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queueHistoryTracks: StateFlow<List<AudioTrack>> =
        combine(repo.queueHistory, allTracksWithHidden) { hist, tracks ->
            val byId = tracks.associateBy { it.id }
            hist.mapNotNull { byId[it.trackId] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listeningStats: StateFlow<ListeningStats> = visibleTracks
        .map { AuralisRepository.computeListeningStats(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningStats())

    val themeConfig: StateFlow<ThemeConfig> = repo.settings.themeConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeConfig())

    val appSettings: StateFlow<AppSettings> = repo.settings.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _dynamicAccentArgb = MutableStateFlow<Long?>(null)
    val dynamicAccentArgb: StateFlow<Long?> = _dynamicAccentArgb.asStateFlow()

    private val _currentLyrics = MutableStateFlow<TrackLyrics?>(null)
    val currentLyrics: StateFlow<TrackLyrics?> = _currentLyrics.asStateFlow()

    // Active template preview/compare state in Equalizer Studio
    private val _previewBaseConfig = MutableStateFlow<DspConfig?>(null)
    val isPreviewingTemplate: StateFlow<Boolean> = _previewBaseConfig
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Overlay navigation flags
    private val _showNowPlaying = MutableStateFlow(false)
    val showNowPlaying: StateFlow<Boolean> = _showNowPlaying.asStateFlow()

    private val _activeVideo = MutableStateFlow<VideoItem?>(null)
    val activeVideo: StateFlow<VideoItem?> = _activeVideo.asStateFlow()

    private val _showDrivingMode = MutableStateFlow(false)
    val showDrivingMode: StateFlow<Boolean> = _showDrivingMode.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var lastAutoSwitchedDevice: OutputDeviceType? = null
    private var didInitialRestore = false

    init {
        playback.connect()

        // Restore persisted DSP config into lock-free controller
        viewModelScope.launch {
            val savedDsp = repo.settings.getDspOnce()
            val savedTheme = repo.settings.getThemeOnce()
            val savedSettings = repo.settings.getSettingsOnce()
            dsp.setConfig(
                savedDsp.copy(
                    autoRevertOnDegradation = savedSettings.autoRevertDsp,
                    visualizerActive = savedTheme.visualizerStyle != VisualizerStyle.OFF
                )
            )
            playback.setCrossfadeSeconds(if (savedSettings.gaplessPlayback) 0 else savedSettings.crossfadeSec)
            repo.refreshLibrary()
        }

        // Keep library cache in playback holder synchronized & restore saved queue once
        viewModelScope.launch {
            allTracksWithHidden.collect { tracks ->
                playback.updateLibraryCache(tracks)
                if (!didInitialRestore && tracks.isNotEmpty()) {
                    didInitialRestore = true
                    if (repo.settings.getSettingsOnce().resumeOnStartup) {
                        playback.restoreSavedSessionIfIdle(tracks.filterNot { it.isHidden })
                    }
                }
            }
        }

        // Sync visualizer active state & theme changes
        viewModelScope.launch {
            themeConfig.map { it.visualizerStyle != VisualizerStyle.OFF }.distinctUntilChanged().collect { vis ->
                dsp.updateConfig { it.copy(visualizerActive = vis) }
            }
        }

        // Extract dynamic accent & load lyrics whenever current track changes
        viewModelScope.launch {
            playbackState.map { it.currentTrack }.distinctUntilChanged { a, b -> a?.id == b?.id && a?.artworkUri == b?.artworkUri }
                .collect { track ->
                    if (track == null) {
                        _dynamicAccentArgb.value = null
                        _currentLyrics.value = null
                    } else {
                        _dynamicAccentArgb.value = AudioUtils.extractAccentArgb(appContext, track.artworkUri)
                        _currentLyrics.value = repo.loadLyricsForTrack(track)
                    }
                }
        }

        // Update signal path & auto-switch per-device DSP profile on audio route change
        viewModelScope.launch {
            currentDevice.collect { dev ->
                dsp.updateDeviceInSignalPath(dev)
                if (lastAutoSwitchedDevice != dev.type && appSettings.value.autoSwitchDeviceProfile) {
                    val isFirst = lastAutoSwitchedDevice == null
                    lastAutoSwitchedDevice = dev.type
                    if (!isFirst) {
                        val savedProfile = repo.loadDeviceProfile(dev.type)
                        if (savedProfile != null) {
                            applyDspConfig(savedProfile)
                            emitMessage("Loaded ${dev.type.label} audio profile")
                        }
                    }
                }
            }
        }

        // Notify user if Smart Enhance automatically reverted to neutral
        viewModelScope.launch {
            telemetry.map { it.revertedToNeutral to it.revertReason }.distinctUntilChanged().collect { (reverted, reason) ->
                if (reverted && reason.isNotBlank()) {
                    emitMessage(reason)
                }
            }
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun openNowPlaying(open: Boolean) { _showNowPlaying.value = open }
    fun setDrivingMode(open: Boolean) { _showDrivingMode.value = open }
    fun setPipMode(inPip: Boolean) { _isInPipMode.value = inPip }

    fun hasAudioPermission(): Boolean = repo.scanner.hasAudioPermission()

    fun refreshLibrary(showToast: Boolean = true) {
        viewModelScope.launch {
            val count = repo.refreshLibrary()
            if (showToast) emitMessage("Library scanned: $count audio track${if (count == 1) "" else "s"}")
        }
    }

    fun scheduleBackgroundScan() {
        container.enqueueBackgroundScan(appContext)
        emitMessage("Background library scan scheduled")
    }

    fun onAudioFolderPicked(uri: Uri) {
        takeReadPermission(uri)
        val name = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: "Music Folder"
        viewModelScope.launch {
            repo.addAudioFolder(uri, name)
            emitMessage("Added folder: $name")
        }
    }

    fun onAudioFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach(::takeReadPermission)
        viewModelScope.launch {
            val added = repo.addAudioFiles(uris)
            emitMessage("Imported ${added.size} audio file${if (added.size == 1) "" else "s"}")
        }
    }

    fun removeSource(uri: String) {
        viewModelScope.launch {
            repo.removeScannedSource(uri)
            emitMessage("Folder removed from library")
        }
    }

    fun generateCalibrationTone() {
        viewModelScope.launch {
            val res = repo.generateAndImportCalibrationTone()
            res.onSuccess { track ->
                playback.playQueue(listOf(track), 0)
                emitMessage("Created & playing 48 kHz / 16-bit calibration WAV")
            }.onFailure {
                emitMessage(it.message ?: "Could not generate test tone")
            }
        }
    }

    fun handleIncomingContentUri(uri: Uri, mimeType: String?) {
        takeReadPermission(uri)
        val resolvedMime = mimeType ?: appContext.contentResolver.getType(uri) ?: ""
        viewModelScope.launch {
            if (resolvedMime.startsWith("video/")) {
                val added = repo.addVideos(listOf(uri))
                added.firstOrNull()?.let { openVideo(it) }
            } else {
                val track = repo.scanner.scanSingleAudioUri(uri)
                if (track != null) {
                    playback.playQueue(listOf(track), 0)
                    _showNowPlaying.value = true
                }
            }
        }
    }

    // Track actions
    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            val fav = repo.toggleFavorite(trackId)
            emitMessage(if (fav) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun setHidden(trackId: String, hidden: Boolean) {
        viewModelScope.launch {
            repo.setHidden(trackId, hidden)
            emitMessage(if (hidden) "Song hidden from library" else "Song restored to library")
        }
    }

    fun updateTrackMetadata(trackId: String, title: String, artist: String, album: String, genre: String, year: Int?, artworkUri: String?) {
        viewModelScope.launch {
            repo.updateTrackMetadata(trackId, title, artist, album, genre, year, artworkUri)
            emitMessage("Metadata saved")
        }
    }

    fun saveLyrics(trackId: String, rawText: String) {
        viewModelScope.launch {
            repo.saveLyrics(trackId, rawText)
            val cur = playbackState.value.currentTrack
            if (cur?.id == trackId) _currentLyrics.value = repo.loadLyricsForTrack(cur)
            emitMessage("Lyrics saved")
        }
    }

    fun shareTrack(context: Context, track: AudioTrack) {
        val intent = AudioUtils.buildShareIntent(context, track)
        if (intent != null) {
            runCatching { context.startActivity(Intent.createChooser(intent, "Share ${track.title}")) }
        } else {
            emitMessage("Unable to share this file")
        }
    }

    // Playlists
    fun createPlaylist(name: String, description: String = "", trackIds: List<String> = emptyList(), artworkUri: String? = null) {
        viewModelScope.launch {
            repo.createPlaylist(name, description, trackIds, artworkUri)
            emitMessage("Playlist \"$name\" created")
        }
    }

    fun updatePlaylistMeta(id: Long, name: String, description: String, artworkUri: String?) {
        viewModelScope.launch {
            repo.updatePlaylistMeta(id, name, description, artworkUri)
            emitMessage("Playlist updated")
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { repo.deletePlaylist(id); emitMessage("Playlist deleted") }
    }

    fun duplicatePlaylist(id: Long) {
        viewModelScope.launch { repo.duplicatePlaylist(id); emitMessage("Playlist duplicated") }
    }

    fun mergePlaylists(sourceId: Long, targetId: Long) {
        viewModelScope.launch { repo.mergePlaylists(sourceId, targetId); emitMessage("Playlists merged") }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        viewModelScope.launch {
            repo.addTracksToPlaylist(playlistId, trackIds)
            emitMessage("Added ${trackIds.size} track${if (trackIds.size == 1) "" else "s"}")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, position: Int) {
        viewModelScope.launch { repo.removeTrackFromPlaylist(playlistId, position) }
    }

    fun saveQueueAsPlaylist(name: String) {
        val ids = playbackState.value.queue.filterNot { it.id.startsWith("vid_audio_") }.map { it.id }
        if (ids.isEmpty()) { emitMessage("Queue is empty"); return }
        createPlaylist(name.ifBlank { "Saved Queue" }, "Saved from playback queue", ids)
    }

    fun exportPlaylistM3u(playlist: PlaylistInfo, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val byId = allTracksWithHidden.first().associateBy { it.id }
            val tracks = playlist.trackIds.mapNotNull { byId[it] }
            val content = M3uCodec.export(playlist.name, tracks)
            val ok = writeTextToUri(destUri, content)
            emitMessage(if (ok) "Exported ${playlist.name}.m3u" else "Export failed")
        }
    }

    fun importPlaylistM3u(srcUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = readTextFromUri(srcUri)
            if (raw.isNullOrBlank()) { emitMessage("Could not read M3U file"); return@launch }
            val fallback = repo.scanner.queryDisplayName(srcUri)?.substringBeforeLast('.') ?: "Imported Playlist"
            val result = M3uCodec.import(raw, fallback, allTracksWithHidden.first())
            repo.createPlaylist(result.suggestedName, "Imported M3U", result.matchedTrackIds)
            emitMessage("Imported \"${result.suggestedName}\" (${result.matchedTrackIds.size} matched, ${result.unmatchedCount} missing)")
        }
    }

    // DSP & Equalizer
    fun setEnhancementMode(mode: EnhancementMode) {
        updateDsp { it.copy(mode = mode, instantBypassToOriginal = false) }
        refreshSignalPathDspSummary()
    }

    fun toggleInstantAbBypass() {
        val next = !dspConfig.value.instantBypassToOriginal
        dsp.updateConfig { it.copy(instantBypassToOriginal = next) }
        refreshSignalPathDspSummary()
    }

    fun setEqEnabled(enabled: Boolean) = updateDsp { it.copy(eqEnabled = enabled) }

    fun setEqBandCount(count: EqBandCount) {
        viewModelScope.launch {
            val cur = dspConfig.value
            val customFreqs = if (count == EqBandCount.CUSTOM) repo.settings.getCustomEqFreqs() else null
            val dstFreqs = if (count == EqBandCount.CUSTOM && !customFreqs.isNullOrEmpty()) customFreqs else EqPresets.frequenciesFor(count)
            val resampled = EqPresets.resampleGains(cur.bands.map { it.frequencyHz }, cur.bands.map { it.gainDb }, dstFreqs)
            val q = if (dstFreqs.size >= 15) 1.8f else 1.41f
            updateDsp {
                it.copy(
                    bandCount = count,
                    bands = dstFreqs.zip(resampled) { f, g -> EqBand(f, g, q) }
                )
            }
        }
    }

    fun setEqRange(range: EqRangeOption) = updateDsp { it.copy(eqRange = range) }

    fun setBandGain(index: Int, gainDb: Float) {
        updateDsp { cfg ->
            val max = cfg.eqRange.maxDb
            val updated = cfg.bands.mapIndexed { i, b ->
                if (i == index) b.copy(gainDb = gainDb.coerceIn(-max, max)) else b
            }
            cfg.copy(
                mode = if (cfg.mode == EnhancementMode.ORIGINAL) EnhancementMode.CUSTOM else cfg.mode,
                bands = updated,
                activePresetId = "custom",
                activePresetName = "Custom"
            )
        }
    }

    fun setAllBandGains(gains: List<Float>) {
        updateDsp { cfg ->
            val max = cfg.eqRange.maxDb
            val updated = cfg.bands.mapIndexed { i, b ->
                b.copy(gainDb = (gains.getOrElse(i) { b.gainDb }).coerceIn(-max, max))
            }
            cfg.copy(
                mode = if (cfg.mode == EnhancementMode.ORIGINAL) EnhancementMode.CUSTOM else cfg.mode,
                bands = updated,
                activePresetId = "custom",
                activePresetName = "Custom"
            )
        }
    }

    fun setCustomBandFrequencies(freqs: List<Float>) {
        val sorted = freqs.map { it.coerceIn(20f, 19_500f) }.sorted()
        if (sorted.size < 3) return
        viewModelScope.launch {
            repo.settings.saveCustomEqFreqs(sorted)
            val cur = dspConfig.value
            val gains = EqPresets.resampleGains(cur.bands.map { it.frequencyHz }, cur.bands.map { it.gainDb }, sorted)
            updateDsp {
                it.copy(
                    bandCount = EqBandCount.CUSTOM,
                    bands = sorted.zip(gains) { f, g -> EqBand(f, g, 1.41f) }
                )
            }
        }
    }

    fun resetEqFlat() {
        updateDsp { cfg ->
            cfg.copy(
                bands = cfg.bands.map { it.copy(gainDb = 0f) },
                effects = cfg.effects.copy(preampDb = 0f),
                activePresetId = "flat",
                activePresetName = "Flat"
            )
        }
        emitMessage("Equalizer reset to flat")
    }

    fun applyEqPreset(preset: EqPreset) {
        viewModelScope.launch {
            val customFreqs = if (dspConfig.value.bandCount == EqBandCount.CUSTOM) repo.settings.getCustomEqFreqs() else null
            val targetCount = if (preset.isBuiltIn) dspConfig.value.bandCount else preset.bandCount
            val bands = if (!preset.isBuiltIn && preset.frequenciesHz.size == preset.gainsDb.size) {
                preset.frequenciesHz.zip(preset.gainsDb) { f, g -> EqBand(f, g, if (preset.frequenciesHz.size >= 15) 1.8f else 1.41f) }
            } else {
                EqPresets.bandsForPreset(preset, targetCount, customFreqs)
            }
            _previewBaseConfig.value = null
            updateDsp { cfg ->
                cfg.copy(
                    mode = EnhancementMode.CUSTOM,
                    eqEnabled = true,
                    bandCount = targetCount,
                    bands = bands,
                    effects = cfg.effects.copy(preampDb = preset.preampDb),
                    activePresetId = preset.id,
                    activePresetName = preset.name
                )
            }
        }
    }

    fun previewEqPreset(preset: EqPreset) {
        if (_previewBaseConfig.value == null) _previewBaseConfig.value = dspConfig.value
        val bands = EqPresets.bandsForPreset(preset, dspConfig.value.bandCount)
        dsp.updateConfig { cfg ->
            cfg.copy(
                mode = EnhancementMode.CUSTOM,
                eqEnabled = true,
                bands = bands,
                effects = cfg.effects.copy(preampDb = preset.preampDb)
            )
        }
    }

    fun cancelEqPreview() {
        _previewBaseConfig.value?.let { base ->
            dsp.setConfig(base)
            _previewBaseConfig.value = null
        }
    }

    fun commitEqPreview(preset: EqPreset) {
        applyEqPreset(preset)
        emitMessage("Applied \"${preset.name}\"")
    }

    fun saveCurrentAsEqTemplate(name: String) {
        val cfg = dspConfig.value
        val preset = EqPreset(
            id = "eq_${UUID.randomUUID()}",
            name = name.trim().ifBlank { "Custom EQ" },
            isBuiltIn = false,
            bandCount = cfg.bandCount,
            frequenciesHz = cfg.bands.map { it.frequencyHz },
            gainsDb = cfg.bands.map { it.gainDb },
            preampDb = cfg.effects.preampDb
        )
        viewModelScope.launch {
            repo.saveEqTemplate(preset)
            updateDsp { it.copy(activePresetId = preset.id, activePresetName = preset.name) }
            emitMessage("Saved EQ template \"${preset.name}\"")
        }
    }

    fun renameEqTemplate(preset: EqPreset, newName: String) {
        viewModelScope.launch { repo.saveEqTemplate(preset.copy(name = newName.trim())); emitMessage("Template renamed") }
    }

    fun duplicateEqTemplate(preset: EqPreset) {
        viewModelScope.launch {
            repo.saveEqTemplate(preset.copy(id = "eq_${UUID.randomUUID()}", name = "${preset.name} (Copy)", isBuiltIn = false))
            emitMessage("Template duplicated")
        }
    }

    fun deleteEqTemplate(id: String) {
        viewModelScope.launch { repo.deleteEqTemplate(id); emitMessage("Template deleted") }
    }

    fun updateEffects(transform: (AudioEffectsState) -> AudioEffectsState) {
        updateDsp { cfg ->
            val nextFx = transform(cfg.effects)
            cfg.copy(
                mode = if (cfg.mode == EnhancementMode.ORIGINAL && nextFx.hasAnyActiveModification()) EnhancementMode.CUSTOM else cfg.mode,
                effects = nextFx
            )
        }
    }

    fun resetSmartWatchdog() {
        dsp.notifyNewTrack()
        emitMessage("Smart Enhance analyzer reset — measuring fresh baseline")
    }

    fun saveDeviceProfile(type: OutputDeviceType) {
        viewModelScope.launch {
            repo.saveDeviceProfile(type, dspConfig.value)
            emitMessage("Saved profile for ${type.label}")
        }
    }

    fun loadDeviceProfile(type: OutputDeviceType) {
        viewModelScope.launch {
            val profile = repo.loadDeviceProfile(type)
            if (profile != null) {
                applyDspConfig(profile)
                emitMessage("Applied ${type.label} profile")
            } else {
                emitMessage("No saved profile for ${type.label}")
            }
        }
    }

    fun deleteDeviceProfile(type: OutputDeviceType) {
        viewModelScope.launch { repo.deleteDeviceProfile(type); emitMessage("Cleared ${type.label} profile") }
    }

    private fun applyDspConfig(next: DspConfig) {
        val merged = next.copy(
            visualizerActive = themeConfig.value.visualizerStyle != VisualizerStyle.OFF,
            autoRevertOnDegradation = appSettings.value.autoRevertDsp
        )
        dsp.setConfig(merged)
        viewModelScope.launch(Dispatchers.IO) { repo.settings.saveDspConfig(merged) }
        refreshSignalPathDspSummary()
    }

    private fun updateDsp(transform: (DspConfig) -> DspConfig) {
        val next = transform(dspConfig.value)
        dsp.setConfig(next)
        viewModelScope.launch(Dispatchers.IO) { repo.settings.saveDspConfig(next) }
        refreshSignalPathDspSummary()
    }

    private fun refreshSignalPathDspSummary() {
        val cfg = dspConfig.value
        val bypass = cfg.mode == EnhancementMode.ORIGINAL || cfg.instantBypassToOriginal
        dsp.updateSignalPath { prev ->
            prev.copy(
                dspPassThrough = bypass,
                dspSummary = when {
                    bypass -> "Direct pass-through (zero sample modification)"
                    cfg.mode == EnhancementMode.SMART_ENHANCE -> "Smart Enhance (conservative auto-DSP + limiter)"
                    else -> "Custom EQ / Effects + ${if (cfg.effects.limiterEnabled) "-0.3 dBFS limiter" else "limiter off"}"
                },
                dspInternalPrecision = if (bypass) "Bit-identical copy" else "64-bit biquad DSP → original bit depth"
            )
        }
    }

    // Themes & Settings
    fun updateTheme(transform: (ThemeConfig) -> ThemeConfig) {
        val next = transform(themeConfig.value)
        viewModelScope.launch { repo.settings.saveThemeConfig(next) }
    }

    fun saveCustomTheme(name: String) {
        viewModelScope.launch { repo.saveCustomTheme(name, themeConfig.value); emitMessage("Theme \"$name\" saved") }
    }

    fun deleteCustomTheme(id: String) {
        viewModelScope.launch { repo.deleteCustomTheme(id); emitMessage("Theme deleted") }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(appSettings.value)
        viewModelScope.launch {
            repo.settings.saveAppSettings(next)
            playback.setCrossfadeSeconds(if (next.gaplessPlayback) 0 else next.crossfadeSec)
            playback.setPlaybackSpeed(next.playbackSpeed)
            dsp.updateConfig { it.copy(autoRevertOnDegradation = next.autoRevertDsp) }
        }
    }

    // Backups (EQ, Themes, Full)
    fun exportEqTemplates(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = BackupCodec.exportEqTemplates(customEqTemplates.value)
            emitMessage(if (writeTextToUri(destUri, json)) "Exported EQ templates" else "Export failed")
        }
    }

    fun importEqTemplates(srcUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = readTextFromUri(srcUri) ?: return@launch
            val items = BackupCodec.importEqTemplates(raw)
            items.forEach { repo.saveEqTemplate(it) }
            emitMessage("Imported ${items.size} EQ template${if (items.size == 1) "" else "s"}")
        }
    }

    fun exportThemes(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = BackupCodec.exportThemes(savedThemes.value)
            emitMessage(if (writeTextToUri(destUri, json)) "Exported themes" else "Export failed")
        }
    }

    fun importThemes(srcUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = readTextFromUri(srcUri) ?: return@launch
            val items = BackupCodec.importThemes(raw)
            items.forEach { repo.saveCustomTheme(it.name, it.config, it.id) }
            emitMessage("Imported ${items.size} theme${if (items.size == 1) "" else "s"}")
        }
    }

    fun exportFullBackup(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = repo.buildFullBackupJson()
            emitMessage(if (writeTextToUri(destUri, json)) "Full backup exported" else "Backup export failed")
        }
    }

    fun importFullBackup(srcUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = readTextFromUri(srcUri) ?: return@launch
            val restored = repo.restoreFullBackupJson(raw)
            if (restored != null) {
                dsp.setConfig(restored.dsp)
                emitMessage("Backup restored (${restored.playlists.size} playlists, ${restored.eqTemplates.size} EQ templates)")
            } else {
                emitMessage("Invalid Auralis backup file")
            }
        }
    }

    // Video Player
    fun onVideosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach(::takeReadPermission)
        viewModelScope.launch {
            val added = repo.addVideos(uris)
            emitMessage("Added ${added.size} video${if (added.size == 1) "" else "s"}")
        }
    }

    fun onVideoFolderPicked(uri: Uri) {
        takeReadPermission(uri)
        val name = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: "Videos"
        viewModelScope.launch {
            val count = repo.addVideoFolder(uri, name)
            emitMessage("Indexed $count video${if (count == 1) "" else "s"} from $name")
        }
    }

    fun openVideo(item: VideoItem) {
        playback.pause()
        _activeVideo.value = item
    }

    fun closeVideo() {
        _activeVideo.value = null
    }

    fun saveVideoProgress(videoId: String, positionMs: Long, durationMs: Long, subtitleUri: String?, subtitleOffsetMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveVideoProgress(videoId, positionMs, durationMs, subtitleUri, subtitleOffsetMs)
        }
    }

    fun handoffVideoToBackgroundAudio(item: VideoItem, positionMs: Long) {
        _activeVideo.value = null
        playback.playVideoAsBackgroundAudio(item.uri, item.title, positionMs)
        emitMessage("Playing \"${item.title}\" as background audio")
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch { repo.deleteVideo(videoId); emitMessage("Removed from video library") }
    }

    private fun takeReadPermission(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private suspend fun writeTextToUri(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
    }

    private suspend fun readTextFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
        }.getOrNull()
    }

    class Factory(private val context: Context, private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AuralisViewModel(context.applicationContext, container) as T
    }
}
