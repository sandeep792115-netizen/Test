package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.library.AudioUtils
import com.example.data.library.LrcParser
import com.example.model.ArtworkStyle
import com.example.model.EnhancementMode
import com.example.model.PlayerLayout
import com.example.model.RepeatModeOption
import com.example.model.TrackLyrics
import com.example.model.VisualizerStyle
import com.example.ui.AuralisViewModel
import com.example.ui.components.ArtworkImage
import com.example.ui.components.AudioVisualizerCanvas
import com.example.ui.components.FullScreenVisualizerOverlay
import com.example.ui.components.SignalPathDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    viewModel: AuralisViewModel,
    onDismiss: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onEditLyrics: () -> Unit,
    onOpenTrackMore: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val dsp by viewModel.dspConfig.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val signalPath by viewModel.signalPath.collectAsStateWithLifecycle()
    val theme by viewModel.themeConfig.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val device by viewModel.currentDevice.collectAsStateWithLifecycle()
    val lyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val dynAccent by viewModel.dynamicAccentArgb.collectAsStateWithLifecycle()

    val track = playback.currentTrack
    var showLyrics by remember { mutableStateOf(false) }
    var fullScreenLyrics by remember { mutableStateOf(false) }
    var fullScreenVisualizer by remember { mutableStateOf(false) }
    var showSignalPath by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var showLayoutDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showVisualizerDialog by remember { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPos by remember { mutableFloatStateOf(0f) }
    var vDrag by remember { mutableFloatStateOf(0f) }

    BackHandler {
        when {
            fullScreenVisualizer -> fullScreenVisualizer = false
            fullScreenLyrics -> fullScreenLyrics = false
            showLyrics -> showLyrics = false
            else -> onDismiss()
        }
    }

    val tintColor = remember(dynAccent, ext.backgroundStart) {
        dynAccent?.let { Color(it.toInt()) } ?: Color(0xFFF2A93B)
    }

    val layout = theme.playerLayout
    val customCfg = theme.customPlayerLayout
    val showAlbum = layout != PlayerLayout.MINIMALIST && (layout != PlayerLayout.CUSTOM || customCfg.showAlbumName)
    val showTech = layout != PlayerLayout.MINIMALIST && (layout != PlayerLayout.CUSTOM || customCfg.showTechBadge)
    val showSignalChip = layout != PlayerLayout.MINIMALIST && (layout != PlayerLayout.CUSTOM || customCfg.showSignalPathChip)
    val showAb = layout != PlayerLayout.MINIMALIST && dsp.mode != EnhancementMode.ORIGINAL && (layout != PlayerLayout.CUSTOM || customCfg.showAbCompare)
    val showUtilityRow = layout != PlayerLayout.CUSTOM || customCfg.showExtraActionRow
    val showVis = theme.visualizerStyle != VisualizerStyle.OFF && (layout != PlayerLayout.CUSTOM || customCfg.showVisualizer)

    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val displayPos = if (isSeeking) seekSliderPos.toLong() else playback.positionMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        tintColor.copy(alpha = 0.28f),
                        Color(0xFF0A0B0E),
                        Color(0xFF060709)
                    )
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { vDrag = 0f },
                    onDragEnd = {
                        if (vDrag > 180f) onDismiss()
                        vDrag = 0f
                    },
                    onVerticalDrag = { _, amt -> vDrag += amt }
                )
            }
            .testTag("now_playing_screen")
    ) {
        // Blurred dynamic artwork backdrop
        if (track?.artworkUri != null) {
            ArtworkImage(
                uri = track.artworkUri,
                contentDescription = null,
                style = ArtworkStyle.SQUARE,
                decodeSizePx = if (layout == PlayerLayout.FULL_SCREEN) 900 else 256,
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (layout == PlayerLayout.FULL_SCREEN) it else it.blur(54.dp) }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (layout == PlayerLayout.FULL_SCREEN) {
                                listOf(Color(0x88000000), Color(0x22000000), Color(0xD9050608), Color(0xF5050608))
                            } else {
                                listOf(Color(0xB3090A0D), Color(0xCC090A0D), Color(0xF0050608))
                            }
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("np_collapse_btn")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.action_close), tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSignalPath = true },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (track != null) track.album.uppercase() else "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showSignalChip) {
                        Spacer(Modifier.height(2.dp))
                        val modeLabel = when {
                            dsp.instantBypassToOriginal -> "A/B: ORIGINAL"
                            dsp.mode == EnhancementMode.ORIGINAL -> "ORIGINAL · PASS-THROUGH"
                            dsp.mode == EnhancementMode.SMART_ENHANCE && telemetry.revertedToNeutral -> "SMART · REVERTED"
                            dsp.mode == EnhancementMode.SMART_ENHANCE -> "SMART ENHANCE"
                            else -> "CUSTOM · ${dsp.activePresetName.uppercase()}"
                        }
                        val dotColor = when {
                            dsp.instantBypassToOriginal || dsp.mode == EnhancementMode.ORIGINAL -> ext.losslessColor
                            telemetry.revertedToNeutral -> ext.limiterColor
                            else -> ext.enhanceColor
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                            Text(modeLabel, style = MaterialTheme.typography.labelSmall, color = dotColor, maxLines = 1)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { moreMenu = true }, modifier = Modifier.testTag("np_more_btn")) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more_options), tint = Color.White)
                    }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(text = { Text("Player Layout (${layout.label})") }, leadingIcon = { Icon(Icons.Rounded.ViewQuilt, null) }, onClick = { moreMenu = false; showLayoutDialog = true })
                        DropdownMenuItem(text = { Text("Visualizer (${theme.visualizerStyle.label})") }, leadingIcon = { Icon(Icons.Rounded.Waves, null) }, onClick = { moreMenu = false; showVisualizerDialog = true })
                        DropdownMenuItem(text = { Text("Playback Speed (${String.format("%.2fx", playback.playbackSpeed)})") }, leadingIcon = { Icon(Icons.Rounded.Speed, null) }, onClick = { moreMenu = false; showSpeedDialog = true })
                        DropdownMenuItem(text = { Text("Audio Output (${device.name})") }, leadingIcon = { Icon(Icons.Rounded.Headphones, null) }, onClick = {
                            moreMenu = false
                            runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.action_driving_mode)) }, leadingIcon = { Icon(Icons.Rounded.DirectionsCar, null) }, onClick = { moreMenu = false; viewModel.setDrivingMode(true) })
                        if (track != null) {
                            DropdownMenuItem(text = { Text("Track Info / Edit / Trim") }, onClick = { moreMenu = false; onOpenTrackMore() })
                        }
                    }
                }
            }

            // Center visual stage (Artwork, Vinyl, Lyrics, or Visualizer)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(targetState = showLyrics, label = "np_center") { lyricsMode ->
                    if (lyricsMode) {
                        LyricsPane(
                            lyrics = lyrics,
                            positionMs = displayPos,
                            onSeek = { viewModel.playback.seekTo(it) },
                            onEdit = onEditLyrics,
                            onFullScreen = { fullScreenLyrics = true }
                        )
                    } else if (layout == PlayerLayout.FULL_SCREEN) {
                        // Artwork already fills background; float optional visualizer
                        if (showVis) {
                            AudioVisualizerCanvas(
                                style = theme.visualizerStyle,
                                telemetry = telemetry,
                                isPlaying = playback.isPlaying,
                                modifier = Modifier.fillMaxWidth().height(120.dp).align(Alignment.BottomCenter).padding(bottom = 16.dp)
                            )
                        }
                    } else {
                        var hDrag by remember { mutableFloatStateOf(0f) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(track?.id, settings.swipeArtworkToSkip) {
                                    if (!settings.swipeArtworkToSkip) return@pointerInput
                                    detectHorizontalDragGestures(
                                        onDragStart = { hDrag = 0f },
                                        onDragEnd = {
                                            if (hDrag < -80f) viewModel.playback.skipNext()
                                            else if (hDrag > 80f) viewModel.playback.skipPrevious()
                                            hDrag = 0f
                                        },
                                        onHorizontalDrag = { _, amt -> hDrag += amt }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (showVis && (layout == PlayerLayout.IMMERSIVE || theme.visualizerStyle == VisualizerStyle.CIRCULAR_SPECTRUM || theme.visualizerStyle == VisualizerStyle.FREQUENCY_RINGS)) {
                                AudioVisualizerCanvas(
                                    style = theme.visualizerStyle,
                                    telemetry = telemetry,
                                    isPlaying = playback.isPlaying,
                                    modifier = Modifier.fillMaxWidth(0.95f).aspectRatio(1f)
                                )
                            }
                            val artStyle = when (layout) {
                                PlayerLayout.VINYL -> ArtworkStyle.VINYL
                                PlayerLayout.IMMERSIVE -> ArtworkStyle.CIRCLE
                                else -> theme.artworkStyle
                            }
                            val artFraction = when (layout) {
                                PlayerLayout.IMMERSIVE -> 0.56f
                                PlayerLayout.WAVEFORM -> 0.72f
                                PlayerLayout.MINIMALIST -> 0.84f
                                else -> 0.88f
                            }
                            ArtworkImage(
                                uri = track?.artworkUri,
                                contentDescription = track?.title,
                                style = artStyle,
                                cornerRadius = (ext.config.cornerRadiusDp + 4f).dp,
                                isSpinning = playback.isPlaying,
                                decodeSizePx = 768,
                                modifier = Modifier
                                    .fillMaxWidth(artFraction)
                                    .aspectRatio(1f)
                                    .clickable { if (showVis) fullScreenVisualizer = true }
                            )
                            if (showVis && layout != PlayerLayout.IMMERSIVE &&
                                theme.visualizerStyle != VisualizerStyle.CIRCULAR_SPECTRUM &&
                                theme.visualizerStyle != VisualizerStyle.FREQUENCY_RINGS
                            ) {
                                AudioVisualizerCanvas(
                                    style = theme.visualizerStyle,
                                    telemetry = telemetry,
                                    isPlaying = playback.isPlaying,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.86f)
                                        .height(52.dp)
                                        .padding(bottom = 8.dp)
                                        .clickable { fullScreenVisualizer = true }
                                )
                            }
                        }
                    }
                }
            }

            // Track title, artist, badges, A/B compare, and favorite
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = if (layout == PlayerLayout.IMMERSIVE || layout == PlayerLayout.MINIMALIST) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        Text(
                            text = track?.title ?: "No Track Selected",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (track != null) {
                                if (showAlbum) "${track.artist} — ${track.album}" else track.artist
                            } else "Choose music from your library",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (track != null) {
                        IconButton(onClick = { viewModel.toggleFavorite(track.id) }, modifier = Modifier.testTag("np_favorite_btn")) {
                            Icon(
                                if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.action_favorite),
                                tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                if (showTech || showAb) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showTech && track != null) {
                            val badgeColor = if (track.isLosslessFormat) ext.losslessColor else Color.White.copy(alpha = 0.78f)
                            Surface(
                                onClick = { showSignalPath = true },
                                color = Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = track.shortTechLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (showAb) {
                            val bypassed = dsp.instantBypassToOriginal
                            Surface(
                                onClick = { viewModel.toggleInstantAbBypass() },
                                color = if (bypassed) ext.losslessColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("np_ab_compare_btn")
                            ) {
                                Text(
                                    text = if (bypassed) "A · ORIGINAL" else "B · ENHANCED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (bypassed) ext.losslessColor else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) } },
                            color = Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Headphones, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(device.type.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            }
                        }
                    }
                }

                // Seek bar or Waveform scrubber
                if (layout == PlayerLayout.WAVEFORM) {
                    WaveformSeekBar(
                        progress = (displayPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        seed = track?.id?.hashCode() ?: 0,
                        liveWave = telemetry.waveformSamples,
                        isPlaying = playback.isPlaying,
                        onSeekFraction = { frac -> viewModel.playback.seekTo((frac * durationMs).toLong()) }
                    )
                } else {
                    Slider(
                        value = displayPos.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = { isSeeking = true; seekSliderPos = it },
                        onValueChangeFinished = {
                            viewModel.playback.seekTo(seekSliderPos.toLong())
                            isSeeking = false
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("np_seek_slider")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(AudioUtils.formatDuration(displayPos), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                    Text(AudioUtils.formatDuration(playback.durationMs), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                }

                // Primary transport controls
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.playback.toggleShuffle() }, modifier = Modifier.testTag("np_shuffle_btn")) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.action_shuffle),
                            tint = if (playback.shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.playback.skipPrevious() }, modifier = Modifier.testTag("np_prev_btn")) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.action_previous), tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    Surface(
                        onClick = { viewModel.playback.togglePlayPause() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(68.dp).testTag("np_play_pause_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (playback.isPlaying) R.string.action_pause else R.string.action_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.playback.skipNext() }, modifier = Modifier.testTag("np_next_btn")) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.action_next), tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { viewModel.playback.cycleRepeat() }, modifier = Modifier.testTag("np_repeat_btn")) {
                        Icon(
                            if (playback.repeatMode == RepeatModeOption.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.action_repeat),
                            tint = if (playback.repeatMode != RepeatModeOption.OFF) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Bottom utility bar
                if (showUtilityRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onDismiss(); onOpenEqualizer() }, modifier = Modifier.testTag("np_eq_btn")) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.action_equalizer), tint = Color.White.copy(alpha = 0.8f))
                        }
                        IconButton(onClick = { showLyrics = !showLyrics }, modifier = Modifier.testTag("np_lyrics_btn")) {
                            Icon(
                                Icons.Rounded.Lyrics,
                                contentDescription = stringResource(R.string.action_lyrics),
                                tint = if (showLyrics) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(onClick = onOpenSleepTimer, modifier = Modifier.testTag("np_sleep_btn")) {
                            Icon(
                                Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.action_sleep_timer),
                                tint = if (sleepTimer.isActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = { track?.let { viewModel.shareTrack(context, it) } },
                            enabled = track != null,
                            modifier = Modifier.testTag("np_share_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White.copy(alpha = 0.8f))
                        }
                        IconButton(onClick = onOpenQueue, modifier = Modifier.testTag("np_queue_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = stringResource(R.string.action_queue), tint = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
    }

    if (fullScreenLyrics) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF807080B))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            LyricsPane(
                lyrics = lyrics,
                positionMs = displayPos,
                onSeek = { viewModel.playback.seekTo(it) },
                onEdit = onEditLyrics,
                onFullScreen = { fullScreenLyrics = false },
                isFullScreen = true
            )
        }
    }

    if (fullScreenVisualizer && track != null) {
        FullScreenVisualizerOverlay(
            style = theme.visualizerStyle,
            telemetry = telemetry,
            isPlaying = playback.isPlaying,
            trackTitle = track.title,
            trackArtist = track.artist,
            onDismiss = { fullScreenVisualizer = false }
        )
    }

    if (showSignalPath) {
        SignalPathDialog(info = signalPath, onDismiss = { showSignalPath = false })
    }

    if (showLayoutDialog) {
        AlertDialog(
            onDismissRequest = { showLayoutDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Now Playing Layout") },
            text = {
                Column {
                    PlayerLayout.entries.forEach { opt ->
                        TextButton(
                            onClick = { viewModel.updateTheme { it.copy(playerLayout = opt) }; showLayoutDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                opt.label,
                                color = if (opt == layout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLayoutDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }

    if (showVisualizerDialog) {
        AlertDialog(
            onDismissRequest = { showVisualizerDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Audio Visualizer") },
            text = {
                Column {
                    Text("Battery-efficient: skipped automatically when Off or screen is locked.", style = MaterialTheme.typography.bodySmall, color = ext.mutedText, modifier = Modifier.padding(bottom = 8.dp))
                    VisualizerStyle.entries.forEach { opt ->
                        TextButton(
                            onClick = { viewModel.updateTheme { it.copy(visualizerStyle = opt) }; showVisualizerDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                opt.label,
                                color = if (opt == theme.visualizerStyle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVisualizerDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }

    if (showSpeedDialog) {
        var sp by remember { mutableFloatStateOf(playback.playbackSpeed) }
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Playback Speed") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(String.format("%.2fx", sp), fontFamily = JetBrainsMonoFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Slider(value = sp, onValueChange = { sp = it }, valueRange = 0.5f..2.0f, steps = 14)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { v ->
                            TextButton(onClick = { sp = v }) { Text("${v}x") }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showSpeedDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                TextButton(onClick = { viewModel.updateSettings { it.copy(playbackSpeed = sp) }; showSpeedDialog = false }) {
                    Text("Apply")
                }
            }
        )
    }
}

@Composable
private fun WaveformSeekBar(
    progress: Float,
    seed: Int,
    liveWave: FloatArray,
    isPlaying: Boolean,
    onSeekFraction: (Float) -> Unit
) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = Color.White.copy(alpha = 0.25f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
    ) {
        val bars = 48
        val gap = 4f
        val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2f)
        for (i in 0 until bars) {
            val frac = i.toFloat() / bars
            val base = 0.25f + 0.65f * abs(sin((i * 0.53 + seed * 0.017))) .toFloat()
            val live = if (isPlaying && liveWave.isNotEmpty()) abs(liveWave[(i * liveWave.size) / bars]) * 0.35f else 0f
            val h = size.height * (base + live).coerceIn(0.14f, 1f)
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = if (frac <= progress) active else inactive,
                topLeft = Offset(i * (barW + gap), top),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun LyricsPane(
    lyrics: TrackLyrics?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onEdit: () -> Unit,
    onFullScreen: () -> Unit,
    isFullScreen: Boolean = false
) {
    val listState = rememberLazyListState()
    val lines = lyrics?.lines.orEmpty()
    val isSynced = lyrics?.isSynced == true
    val activeIdx = remember(lines, positionMs, isSynced) {
        if (isSynced) LrcParser.findActiveLineIndex(lines, positionMs) else -1
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isSynced) "SYNCED LYRICS (LRC)" else "LYRICS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit lyrics", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onFullScreen) {
                    Icon(
                        if (isFullScreen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Fullscreen,
                        contentDescription = "Toggle full-screen lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("No lyrics found for this track.", color = Color.White.copy(alpha = 0.72f))
                    OutlinedButton(onClick = onEdit) { Text("Add or Import .LRC", color = Color.White) }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(lines) { idx, line ->
                    val active = idx == activeIdx
                    Text(
                        text = line.text,
                        style = if (active) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            active -> MaterialTheme.colorScheme.primary
                            !isSynced -> Color.White.copy(alpha = 0.9f)
                            idx < activeIdx -> Color.White.copy(alpha = 0.42f)
                            else -> Color.White.copy(alpha = 0.68f)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isSynced) { onSeek(line.timeMs) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
