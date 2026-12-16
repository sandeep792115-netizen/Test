package com.example.audio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.AuralisApplication
import com.example.MainActivity
import com.example.model.EnhancementMode
import com.example.model.FormatClassifier
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Foreground MediaSessionService hosting ExoPlayer + AuralisAudioProcessor for uninterrupted
 * background playback, lock-screen controls, Bluetooth/headset media buttons, audio focus,
 * headphone disconnection handling, and screen-off battery optimization.
 */
@OptIn(UnstableApi::class)
class AuralisPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var dspController: DspController

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> dspController.setScreenInteractive(false)
                Intent.ACTION_SCREEN_ON -> dspController.setScreenInteractive(true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as AuralisApplication
        dspController = app.container.dspController

        val audioProcessor = AuralisAudioProcessor(dspController)
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(true)
                    .setAudioProcessors(arrayOf(audioProcessor))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                dspController.notifyNewTrack()
                refreshSignalPath(player.currentTracks, mediaItem)
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshSignalPath(tracks, player.currentMediaItem)
            }
        })

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(object : MediaSession.Callback {
                override fun onPlaybackResumption(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val saved = app.container.playbackHolder.buildResumptionItems()
                    return Futures.immediateFuture(saved)
                }
            })
            .build()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        app.container.playbackHolder.attachDirectPlayer(player)
    }

    private fun refreshSignalPath(tracks: Tracks, item: MediaItem?) {
        val audioGroup = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
        val fmt = audioGroup?.takeIf { it.length > 0 }?.getTrackFormat(0)
        val mime = fmt?.sampleMimeType ?: ""
        val uriStr = item?.localConfiguration?.uri?.toString() ?: ""
        val fileName = item?.mediaMetadata?.extras?.getString("file_name") ?: uriStr.substringAfterLast('/')
        val lossless = FormatClassifier.isLossless(mime, fileName)
        val label = FormatClassifier.formatLabel(mime, fileName)
        val bitDepth = when (fmt?.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT -> 32
            C.ENCODING_PCM_FLOAT -> 32
            else -> if (lossless) 16 else 0
        }
        val cfg = dspController.snapshot()
        val bypass = cfg.mode == EnhancementMode.ORIGINAL || cfg.instantBypassToOriginal
        val sr = fmt?.sampleRate?.takeIf { it > 0 } ?: 0
        val ch = fmt?.channelCount?.takeIf { it > 0 } ?: 0
        val br = fmt?.bitrate?.takeIf { it > 0 }?.div(1000) ?: 0

        dspController.updateSignalPath { prev ->
            prev.copy(
                sourceFormat = label,
                sourceMime = mime,
                sourceLossless = lossless,
                sourceSampleRateHz = sr,
                sourceBitDepth = bitDepth,
                sourceChannels = ch,
                sourceBitrateKbps = br,
                decoderSummary = if (lossless) {
                    "Lossless PCM decode ($label → uncompressed PCM, no transcoding)"
                } else {
                    "Native decode ($label → PCM, no re-encoding)"
                },
                dspPassThrough = bypass,
                dspSummary = when {
                    bypass -> "Direct pass-through (zero sample modification)"
                    cfg.mode == EnhancementMode.SMART_ENHANCE -> "Smart Enhance (conservative auto-DSP + limiter)"
                    else -> "Custom EQ / Effects + -0.3 dBFS safety limiter"
                },
                dspInternalPrecision = if (bypass) "Bit-identical copy" else "64-bit biquad DSP → original bit depth",
                endToEndNote = if (lossless && bypass) {
                    "Lossless decode with untouched DSP. End-to-end bit-perfect output depends on OS mixer & DAC."
                } else if (lossless) {
                    "Lossless source decoded cleanly; active DSP modifies PCM with clipping protection."
                } else {
                    "Lossy source decoded without re-encoding; Android output path applies."
                }
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Throwable) {
        }
        (application as? AuralisApplication)?.container?.playbackHolder?.detachDirectPlayer()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "open_now_playing"
    }
}
