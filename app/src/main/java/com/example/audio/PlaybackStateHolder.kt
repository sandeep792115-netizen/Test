package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.example.data.repository.AuralisRepository
import com.example.model.AudioTrack
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeOption
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates MediaController <-> AuralisPlaybackService, queue management,
 * smooth optional crossfade, play-count logging, sleep timer hooks, and session restoration.
 */
@OptIn(UnstableApi::class)
class PlaybackStateHolder(
    private val context: Context,
    private val repository: AuralisRepository,
    private val dspController: DspController
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var directPlayer: Player? = null
    private var pollJob: Job? = null
    private var pendingCrossfadeSec = 0
    private var pendingAction: ((Player) -> Unit)? = null

    private var queueTracks: MutableList<AudioTrack> = mutableListOf()
    private var lastCountedTrackId: String? = null
    private var lastPollTimestampMs: Long = 0L
    private var cachedLibrary: List<AudioTrack> = emptyList()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    val sleepTimer = SleepTimerManager(
        scope = scope,
        onSetVolume = { vol -> activePlayer()?.volume = vol.coerceIn(0f, 1f) },
        onTimerElapsed = { activePlayer()?.pause() }
    )

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromPlayer()
            if (!isPlaying) persistSession()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
            if (playbackState == Player.STATE_ENDED) {
                sleepTimer.onTrackTransition(isEndOfQueue = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                val p = activePlayer()
                val atEnd = p == null || p.currentMediaItemIndex >= p.mediaItemCount - 1
                sleepTimer.onTrackTransition(isEndOfQueue = atEnd)
            }
            lastCountedTrackId = null
            syncFromPlayer()
            persistSession()
            val cur = _uiState.value.currentTrack
            dspController.updateConfig { it.copy(trackReplayGainDb = cur?.replayGainDb ?: 0f) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = syncFromPlayer()
        override fun onRepeatModeChanged(repeatMode: Int) = syncFromPlayer()
    }

    fun attachDirectPlayer(player: Player) {
        directPlayer = player
    }

    fun detachDirectPlayer() {
        directPlayer = null
    }

    private fun activePlayer(): Player? = controller ?: directPlayer

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, AuralisPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    mc.addListener(playerListener)
                    _uiState.value = _uiState.value.copy(isConnected = true)
                    syncFromPlayer()
                    pendingAction?.let { act ->
                        pendingAction = null
                        act(mc)
                    }
                    startPolling()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun withPlayer(action: (Player) -> Unit) {
        val p = activePlayer()
        if (p != null) {
            action(p)
        } else {
            pendingAction = action
            connect()
        }
    }

    private fun startPolling() {
        if (pollJob != null) return
        pollJob = scope.launch {
            while (true) {
                val p = activePlayer()
                if (p != null && p.isPlaying) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.coerceAtLeast(0L)
                    _uiState.value = _uiState.value.copy(positionMs = pos, durationMs = dur)

                    val now = System.currentTimeMillis()
                    val delta = if (lastPollTimestampMs > 0L) (now - lastPollTimestampMs).coerceIn(0L, 1500L) else 0L
                    lastPollTimestampMs = now

                    val cur = _uiState.value.currentTrack
                    if (cur != null && !cur.id.startsWith("vid_audio_")) {
                        if (delta > 0L && (pos / 5000L) != ((pos - delta) / 5000L)) {
                            scope.launch(Dispatchers.IO) { repository.addListenTime(cur.id, 5000L) }
                        }
                        val threshold = if (dur > 0L) minOf(25_000L, dur / 2L) else 25_000L
                        if (lastCountedTrackId != cur.id && pos >= threshold) {
                            lastCountedTrackId = cur.id
                            scope.launch(Dispatchers.IO) { repository.recordPlay(cur.id) }
                        }
                    }

                    // Smooth optional crossfade volume ramp when crossfade > 0s and sleep timer isn't fading
                    if (pendingCrossfadeSec > 0 && dur > pendingCrossfadeSec * 1500L && !sleepTimer.state.value.isFading) {
                        val fadeMs = pendingCrossfadeSec * 1000L
                        val rem = dur - pos
                        val vol = when {
                            rem in 0..fadeMs -> (rem.toFloat() / fadeMs).coerceIn(0.05f, 1f)
                            pos in 0..(fadeMs / 2) && p.currentMediaItemIndex > 0 ->
                                (pos.toFloat() / (fadeMs / 2f)).coerceIn(0.15f, 1f)
                            else -> 1f
                        }
                        p.volume = vol
                    }
                } else {
                    lastPollTimestampMs = 0L
                }
                delay(350L)
            }
        }
    }

    fun updateLibraryCache(tracks: List<AudioTrack>) {
        cachedLibrary = tracks
        // Refresh metadata for items currently sitting in the queue
        if (queueTracks.isNotEmpty()) {
            val byId = tracks.associateBy { it.id }
            queueTracks = queueTracks.map { byId[it.id] ?: it }.toMutableList()
            syncFromPlayer()
        }
    }

    fun setCrossfadeSeconds(sec: Int) {
        pendingCrossfadeSec = sec.coerceIn(0, 12)
        if (pendingCrossfadeSec == 0 && !sleepTimer.state.value.isFading) {
            activePlayer()?.volume = 1f
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int = 0, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        queueTracks = tracks.toMutableList()
        val mediaItems = tracks.map { it.toMediaItem() }
        withPlayer { p ->
            p.setMediaItems(mediaItems, safeIdx, startPositionMs.coerceAtLeast(0L))
            p.prepare()
            if (autoPlay) p.play() else p.pause()
            syncFromPlayer()
            persistSession()
        }
    }

    fun playVideoAsBackgroundAudio(uri: String, title: String, startPositionMs: Long) {
        val pseudoTrack = AudioTrack(
            id = "vid_audio_${uri.hashCode().toUInt()}",
            uri = uri,
            title = title,
            artist = "Background Video Audio",
            album = "Video Player",
            fileName = title,
            formatLabel = "AUDIO"
        )
        queueTracks = mutableListOf(pseudoTrack)
        withPlayer { p ->
            p.setMediaItem(pseudoTrack.toMediaItem(), startPositionMs.coerceAtLeast(0L))
            p.prepare()
            p.play()
            syncFromPlayer()
        }
    }

    fun playNext(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        withPlayer { p ->
            if (queueTracks.isEmpty()) {
                playQueue(tracks, 0)
                return@withPlayer
            }
            val insertIdx = (p.currentMediaItemIndex + 1).coerceIn(0, queueTracks.size)
            queueTracks.addAll(insertIdx, tracks)
            p.addMediaItems(insertIdx, tracks.map { it.toMediaItem() })
            syncFromPlayer()
        }
    }

    fun addToQueue(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        withPlayer { p ->
            if (queueTracks.isEmpty()) {
                playQueue(tracks, 0)
                return@withPlayer
            }
            queueTracks.addAll(tracks)
            p.addMediaItems(tracks.map { it.toMediaItem() })
            syncFromPlayer()
        }
    }

    fun removeFromQueue(index: Int) {
        withPlayer { p ->
            if (index in queueTracks.indices && index < p.mediaItemCount) {
                queueTracks.removeAt(index)
                p.removeMediaItem(index)
                syncFromPlayer()
            }
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        withPlayer { p ->
            if (from in queueTracks.indices && to in queueTracks.indices && from != to) {
                val item = queueTracks.removeAt(from)
                queueTracks.add(to, item)
                p.moveMediaItem(from, to)
                syncFromPlayer()
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        withPlayer { p ->
            if (index in 0 until p.mediaItemCount) {
                p.seekTo(index, 0L)
                p.play()
                syncFromPlayer()
            }
        }
    }

    fun clearQueue() {
        withPlayer { p ->
            p.stop()
            p.clearMediaItems()
            queueTracks.clear()
            syncFromPlayer()
        }
    }

    fun togglePlayPause() = withPlayer { p ->
        if (p.isPlaying) p.pause() else {
            if (p.playbackState == Player.STATE_ENDED && p.mediaItemCount > 0) p.seekTo(0, 0L)
            p.play()
        }
    }

    fun pause() {
        activePlayer()?.pause()
    }

    fun skipNext() = withPlayer { p ->
        if (p.hasNextMediaItem()) p.seekToNextMediaItem() else if (p.mediaItemCount > 0) p.seekTo(0, 0L)
    }

    fun skipPrevious() = withPlayer { p ->
        if (p.currentPosition > 3500L) p.seekTo(0L)
        else if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem()
        else p.seekTo(0L)
    }

    fun seekTo(positionMs: Long) = withPlayer { p ->
        val dur = p.duration.coerceAtLeast(0L)
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        p.seekTo(clamped)
        _uiState.value = _uiState.value.copy(positionMs = clamped)
    }

    fun seekBy(deltaMs: Long) = withPlayer { p ->
        seekTo(p.currentPosition + deltaMs)
    }

    fun toggleShuffle() = withPlayer { p ->
        p.shuffleModeEnabled = !p.shuffleModeEnabled
        syncFromPlayer()
    }

    fun cycleRepeat() = withPlayer { p ->
        p.repeatMode = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromPlayer()
    }

    fun setPlaybackSpeed(speed: Float) = withPlayer { p ->
        val safe = speed.coerceIn(0.5f, 2.5f)
        p.setPlaybackSpeed(safe)
        _uiState.value = _uiState.value.copy(playbackSpeed = safe)
    }

    fun restoreSavedSessionIfIdle(library: List<AudioTrack>) {
        if (queueTracks.isNotEmpty() || (activePlayer()?.mediaItemCount ?: 0) > 0) return
        scope.launch {
            val saved = repository.settings.loadPlaybackSession()
            if (saved.queueIds.isEmpty()) return@launch
            val byId = library.associateBy { it.id }
            val restored = saved.queueIds.mapNotNull { byId[it] }
            if (restored.isNotEmpty()) {
                playQueue(restored, saved.index.coerceIn(0, restored.lastIndex), saved.positionMs, autoPlay = false)
            }
        }
    }

    fun buildResumptionItems(): MediaSession.MediaItemsWithStartPosition {
        val tracks = if (queueTracks.isNotEmpty()) queueTracks else cachedLibrary.take(25)
        val idx = _uiState.value.currentIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        return MediaSession.MediaItemsWithStartPosition(
            tracks.map { it.toMediaItem() },
            idx,
            _uiState.value.positionMs
        )
    }

    private fun persistSession() {
        val ids = queueTracks.filterNot { it.id.startsWith("vid_audio_") }.map { it.id }
        if (ids.isEmpty()) return
        val p = activePlayer()
        val idx = p?.currentMediaItemIndex ?: _uiState.value.currentIndex
        val pos = p?.currentPosition ?: _uiState.value.positionMs
        scope.launch(Dispatchers.IO) {
            repository.settings.savePlaybackSession(ids, idx, pos)
        }
    }

    private fun syncFromPlayer() {
        val p = activePlayer() ?: return
        val idx = p.currentMediaItemIndex
        val cur = queueTracks.getOrNull(idx)
        val rep = when (p.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
            else -> RepeatModeOption.OFF
        }
        _uiState.value = _uiState.value.copy(
            currentTrack = cur,
            queue = queueTracks.toList(),
            currentIndex = idx,
            isPlaying = p.isPlaying,
            positionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = p.duration.coerceAtLeast(0L).takeIf { it > 0L } ?: (cur?.durationMs ?: 0L),
            shuffleEnabled = p.shuffleModeEnabled,
            repeatMode = rep,
            playbackSpeed = p.playbackParameters.speed,
            isAudioOnlyFromVideo = cur?.id?.startsWith("vid_audio_") == true,
            activeVideoAudioTitle = cur?.takeIf { it.id.startsWith("vid_audio_") }?.title
        )
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString("file_name", fileName)
            putString("track_id", id)
        }
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let { runCatching { Uri.parse(it) }.getOrNull() })
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(meta)
            .build()
    }
}
