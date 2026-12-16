package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.library.AudioUtils
import com.example.data.library.SubtitleParser
import com.example.model.MediaTrackChoice
import com.example.model.VideoAspectRatio
import com.example.model.VideoItem
import com.example.ui.AuralisViewModel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun VideoScreen(
    viewModel: AuralisViewModel,
    onPickVideosPhotoPicker: () -> Unit,
    onBrowseVideoFiles: () -> Unit,
    onPickVideoFolder: () -> Unit,
    contentBottomPadding: PaddingValues
) {
    val ext = LocalAuralisExtended.current
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val bottomPad = contentBottomPadding.calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("video_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Movie, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text("Video Player", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onPickVideoFolder) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Scan video folder")
            }
            IconButton(onClick = onPickVideosPhotoPicker) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = stringResource(R.string.action_add_videos))
            }
        }

        if (videos.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                item {
                    val shape = RoundedCornerShape(ext.cornerRadius + 6.dp)
                    Surface(
                        shape = shape,
                        color = ext.surfaceElevated,
                        modifier = Modifier.fillMaxWidth().border(1.dp, ext.border.copy(alpha = 0.7f), shape)
                    ) {
                        Column {
                            Image(
                                painter = painterResource(R.drawable.img_empty_video_1797422627316),
                                contentDescription = "Cinema camera lens",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(190.dp)
                            )
                            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.empty_video_title), style = MaterialTheme.typography.headlineSmall)
                                Text(stringResource(R.string.empty_video_body), style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
                                Button(onClick = onPickVideosPhotoPicker, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_add_videos))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = onBrowseVideoFiles, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_browse_videos))
                                    }
                                    OutlinedButton(onClick = onPickVideoFolder, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Folder")
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(bottomPad + 20.dp))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onPickVideosPhotoPicker, modifier = Modifier.weight(1f)) { Text("Pick Videos") }
                        OutlinedButton(onClick = onBrowseVideoFiles, modifier = Modifier.weight(1f)) { Text("MKV / AVI / Files") }
                    }
                }
                items(videos, key = { it.id }) { item ->
                    val shape = RoundedCornerShape(ext.cornerRadius)
                    Surface(
                        shape = shape,
                        color = ext.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.border.copy(alpha = 0.55f), shape)
                            .clickable { viewModel.openVideo(item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0A0B0E)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.formatLabel} · ${item.resolutionLabel} · ${AudioUtils.formatDuration(item.durationMs)} · ${AudioUtils.formatSize(item.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.lastPositionMs > 1500L && item.durationMs > 0L) {
                                    LinearProgressIndicator(
                                        progress = { (item.lastPositionMs.toFloat() / item.durationMs).coerceIn(0f, 1f) },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = ext.surfaceHigh,
                                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.deleteVideo(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove video", tint = ext.mutedText, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerOverlay(
    video: VideoItem,
    isInPipMode: Boolean,
    onSaveProgress: (posMs: Long, durMs: Long, subUri: String?, subOffsetMs: Long) -> Unit,
    onBackgroundAudioHandoff: (posMs: Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val ext = LocalAuralisExtended.current

    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(video.lastPositionMs) }
    var durationMs by remember { mutableLongStateOf(video.durationMs.coerceAtLeast(1L)) }
    var aspectRatio by remember { mutableStateOf(VideoAspectRatio.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var orientationLock by remember { mutableIntStateOf(0) } // 0=auto, 1=landscape, 2=portrait
    var gestureHud by remember { mutableStateOf<String?>(null) }

    var subtitleUri by remember { mutableStateOf(video.subtitleUri) }
    var subtitleOffsetMs by remember { mutableLongStateOf(video.subtitleOffsetMs) }
    var parsedSubtitles by remember { mutableStateOf<List<SubtitleParser.SubtitleCue>>(emptyList()) }

    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var audioTrackChoices by remember { mutableStateOf<List<MediaTrackChoice>>(emptyList()) }
    var embeddedSubChoices by remember { mutableStateOf<List<MediaTrackChoice>>(emptyList()) }

    val player = remember(video.id) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    val subPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            subtitleUri = uri.toString()
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            if (raw != null) parsedSubtitles = SubtitleParser.parse(raw)
        }
    }

    LaunchedEffect(subtitleUri) {
        val u = subtitleUri ?: return@LaunchedEffect
        val raw = runCatching { context.contentResolver.openInputStream(Uri.parse(u))?.bufferedReader()?.readText() }.getOrNull()
        if (raw != null) parsedSubtitles = SubtitleParser.parse(raw)
    }

    DisposableEffect(video.id) {
        val item = MediaItem.fromUri(Uri.parse(video.uri))
        player.setMediaItem(item, video.lastPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.play()
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                val audios = mutableListOf<MediaTrackChoice>()
                val subs = mutableListOf<MediaTrackChoice>()
                tracks.groups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val label = fmt.label ?: fmt.language?.uppercase() ?: "Track ${tIdx + 1}"
                        if (group.type == C.TRACK_TYPE_AUDIO) {
                            audios += MediaTrackChoice(gIdx, tIdx, label, fmt.language, group.isTrackSelected(tIdx))
                        } else if (group.type == C.TRACK_TYPE_TEXT) {
                            subs += MediaTrackChoice(gIdx, tIdx, label, fmt.language, group.isTrackSelected(tIdx))
                        }
                    }
                }
                audioTrackChoices = audios
                embeddedSubChoices = subs
            }
        }
        player.addListener(listener)
        onDispose {
            onSaveProgress(player.currentPosition, player.duration.coerceAtLeast(0L), subtitleUri, subtitleOffsetMs)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0L) durationMs = d
            delay(300L)
        }
    }

    LaunchedEffect(gestureHud) {
        if (gestureHud != null) {
            delay(900L)
            gestureHud = null
        }
    }

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showControls = !showControls },
                    onDoubleTap = { offset ->
                        val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                        player.seekTo((player.currentPosition + delta).coerceIn(0L, durationMs))
                        gestureHud = if (delta < 0) "−10s" else "+10s"
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (abs(zoom - 1f) > 0.01f) {
                        zoomScale = (zoomScale * zoom).coerceIn(1f, 3f)
                        gestureHud = "Zoom ${(zoomScale * 100).toInt()}%"
                    }
                }
            }
            .pointerInput(durationMs) {
                detectDragGestures { change, drag ->
                    val w = size.width.coerceAtLeast(1).toFloat()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    if (abs(drag.x) > abs(drag.y)) {
                        val seekDelta = (drag.x / w * 60_000f).toLong()
                        val next = (player.currentPosition + seekDelta).coerceIn(0L, durationMs)
                        player.seekTo(next)
                        positionMs = next
                        gestureHud = AudioUtils.formatDuration(next)
                    } else if (change.position.x < w * 0.45f && activity != null) {
                        val lp = activity.window.attributes
                        val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                        val next = (cur - drag.y / h).coerceIn(0.05f, 1f)
                        lp.screenBrightness = next
                        activity.window.attributes = lp
                        gestureHud = "Brightness ${(next * 100).toInt()}%"
                    } else if (change.position.x > w * 0.55f) {
                        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val step = if (drag.y < -14f) 1 else if (drag.y > 14f) -1 else 0
                        if (step != 0) {
                            val nextV = (curV + step).coerceIn(0, maxV)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextV, 0)
                            gestureHud = "Volume ${(nextV * 100 / maxV)}%"
                        }
                    }
                }
            }
            .testTag("video_player_overlay")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                }
            },
            update = { pv ->
                pv.resizeMode = when (aspectRatio) {
                    VideoAspectRatio.FIT, VideoAspectRatio.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    VideoAspectRatio.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    VideoAspectRatio.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    VideoAspectRatio.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                    VideoAspectRatio.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
        )

        // External SRT/VTT subtitle renderer with custom sync offset
        if (parsedSubtitles.isNotEmpty()) {
            val cueText = remember(parsedSubtitles, positionMs, subtitleOffsetMs) {
                SubtitleParser.activeCueAt(parsedSubtitles, positionMs, subtitleOffsetMs)
            }
            if (cueText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (showControls && !isInPipMode) 118.dp else 28.dp, start = 20.dp, end = 20.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(cueText, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
                }
            }
        }

        // Gesture feedback pill
        gestureHud?.let { hud ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(hud, color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }

        AnimatedVisibility(visible = showControls && !isInPipMode, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = Color.White)
                    }
                    Text(video.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onBackgroundAudioHandoff(player.currentPosition) }) {
                        Icon(Icons.Rounded.Headphones, contentDescription = "Background audio only", tint = Color.White)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                        IconButton(onClick = {
                            runCatching {
                                val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                                activity.enterPictureInPictureMode(params)
                            }
                        }) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                        }
                    }
                    IconButton(onClick = {
                        orientationLock = (orientationLock + 1) % 3
                        activity?.requestedOrientation = when (orientationLock) {
                            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        gestureHud = when (orientationLock) {
                            1 -> "Locked Landscape"
                            2 -> "Locked Portrait"
                            else -> "Auto Rotate"
                        }
                    }) {
                        Icon(Icons.Rounded.ScreenRotation, contentDescription = "Toggle orientation lock", tint = Color.White)
                    }
                }

                // Center Play/Pause
                Surface(
                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center).size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause video",
                            tint = Color.Black,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // Bottom seek + track tools
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Slider(
                        value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = { player.seekTo(it.toLong()); positionMs = it.toLong() },
                        valueRange = 0f..durationMs.toFloat()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${AudioUtils.formatDuration(positionMs)} / ${AudioUtils.formatDuration(durationMs)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        Row {
                            IconButton(onClick = { showSubtitleDialog = true }) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = if (subtitleUri != null) MaterialTheme.colorScheme.primary else Color.White)
                            }
                            IconButton(onClick = { showAudioTrackDialog = true }) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track", tint = Color.White)
                            }
                            IconButton(onClick = { showSpeedDialog = true }) {
                                Icon(Icons.Rounded.Speed, contentDescription = "Playback speed", tint = Color.White)
                            }
                            IconButton(onClick = {
                                val list = VideoAspectRatio.entries
                                aspectRatio = list[(list.indexOf(aspectRatio) + 1) % list.size]
                                zoomScale = 1f
                                gestureHud = "Aspect: ${aspectRatio.label}"
                            }) {
                                Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Subtitles & Sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { subPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Load External SRT / VTT / ASS")
                    }
                    if (subtitleUri != null) {
                        TextButton(onClick = { subtitleUri = null; parsedSubtitles = emptyList() }) { Text("Clear External Subtitle") }
                    }
                    Text("Sync Offset: ${String.format("%+.1fs", subtitleOffsetMs / 1000f)}", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = subtitleOffsetMs.toFloat(),
                        onValueChange = { subtitleOffsetMs = (it / 100f).toLong() * 100L },
                        valueRange = -5000f..5000f
                    )
                    if (embeddedSubChoices.isNotEmpty()) {
                        Text("Embedded Tracks", style = MaterialTheme.typography.titleSmall)
                        embeddedSubChoices.forEach { ch ->
                            TextButton(onClick = {
                                val group = player.currentTracks.groups.getOrNull(ch.groupIndex)
                                if (group != null) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, ch.trackIndex))
                                        .build()
                                }
                                showSubtitleDialog = false
                            }) { Text(ch.label + if (ch.isSelected) " ✓" else "") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSubtitleDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }

    if (showAudioTrackDialog) {
        AlertDialog(
            onDismissRequest = { showAudioTrackDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Audio Track") },
            text = {
                Column {
                    if (audioTrackChoices.isEmpty()) Text("Default audio track")
                    audioTrackChoices.forEach { ch ->
                        TextButton(onClick = {
                            val group = player.currentTracks.groups.getOrNull(ch.groupIndex)
                            if (group != null) {
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, ch.trackIndex))
                                    .build()
                            }
                            showAudioTrackDialog = false
                        }) { Text(ch.label + if (ch.isSelected) " ✓" else "") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAudioTrackDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Video Speed (${String.format("%.2fx", speed)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(value = speed, onValueChange = { speed = it; player.setPlaybackSpeed(it) }, valueRange = 0.25f..2.5f, steps = 8)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                            TextButton(onClick = { speed = s; player.setPlaybackSpeed(s) }) { Text("${s}x") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }
}
