package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.library.AudioUtils
import com.example.model.AudioSignalPathInfo
import com.example.model.AudioTrack
import com.example.model.FormatClassifier
import com.example.model.PlaybackUiState
import com.example.model.SleepTimerMode
import com.example.model.SleepTimerState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import kotlin.math.roundToInt

@Composable
fun SignalPathDialog(
    info: AudioSignalPathInfo,
    onDismiss: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val srText = if (info.sourceSampleRateHz > 0) String.format("%.1f kHz", info.sourceSampleRateHz / 1000.0) else "—"
    val bitText = if (info.sourceBitDepth > 0) "${info.sourceBitDepth}-bit" else if (info.sourceBitrateKbps > 0) "${info.sourceBitrateKbps} kbps" else "—"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.signal_path_title), style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SignalNode(
                    icon = Icons.Rounded.Memory,
                    step = "1 · SOURCE",
                    title = "${info.sourceFormat} · $srText · $bitText",
                    subtitle = "${FormatClassifier.channelsLabel(info.sourceChannels)} · ${if (info.sourceLossless) "Lossless container" else "Lossy container"}",
                    accent = if (info.sourceLossless) ext.losslessColor else MaterialTheme.colorScheme.primary
                )
                SignalNode(
                    icon = Icons.Rounded.Memory,
                    step = "2 · DECODER",
                    title = if (info.sourceLossless) "Lossless File Decode" else "Native Decode",
                    subtitle = info.decoderSummary,
                    accent = if (info.sourceLossless) ext.losslessColor else ext.mutedText
                )
                SignalNode(
                    icon = Icons.Rounded.GraphicEq,
                    step = "3 · AURALIS DSP",
                    title = info.dspInternalPrecision,
                    subtitle = info.dspSummary,
                    accent = if (info.dspPassThrough) ext.losslessColor else ext.enhanceColor
                )
                SignalNode(
                    icon = if (info.outputDeviceType.key == "speaker") Icons.Rounded.Speaker else Icons.Rounded.Headphones,
                    step = "4 · OUTPUT ROUTE",
                    title = info.outputDeviceName,
                    subtitle = info.outputStatus,
                    accent = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = ext.surfaceHigh,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = info.endToEndNote + "\n\n" + stringResource(R.string.signal_path_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun SignalNode(
    icon: ImageVector,
    step: String,
    title: String,
    subtitle: String,
    accent: Color
) {
    val ext = LocalAuralisExtended.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ext.backgroundStart.copy(alpha = 0.7f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(step, style = MaterialTheme.typography.labelSmall, color = accent)
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    state: SleepTimerState,
    defaultFadeSec: Int,
    onStartMinutes: (Int, Int) -> Unit,
    onStartEndOfTrack: (Int) -> Unit,
    onStartEndOfPlaylist: (Int) -> Unit,
    onExtend: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fadeSec by remember { mutableFloatStateOf((if (state.isActive) state.fadeDurationSec else defaultFadeSec).toFloat()) }
    var customMinutes by remember { mutableStateOf("") }
    val presets = listOf(5, 10, 15, 20, 30, 45, 60, 90)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.action_sleep_timer), style = MaterialTheme.typography.headlineSmall)
            }

            if (state.isActive) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val headline = when (state.mode) {
                            SleepTimerMode.DURATION -> AudioUtils.formatDuration(state.remainingMs)
                            SleepTimerMode.END_OF_TRACK -> "Stop after current song"
                            SleepTimerMode.END_OF_PLAYLIST -> "Stop after queue ends"
                        }
                        Text(
                            text = headline,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = if (state.mode == SleepTimerMode.DURATION) 32.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (state.isFading) {
                            Text("Fading volume down gently…", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.mode == SleepTimerMode.DURATION) {
                                OutlinedButton(onClick = { onExtend(5) }) { Text("+5 min") }
                                OutlinedButton(onClick = { onExtend(15) }) { Text("+15 min") }
                            }
                            Button(onClick = onCancel) { Text("Turn Off") }
                        }
                    }
                }
            }

            Text("Quick Duration", style = MaterialTheme.typography.titleSmall, color = ext.mutedText)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { m ->
                    FilterChip(
                        selected = false,
                        onClick = { onStartMinutes(m, fadeSec.roundToInt()); onDismiss() },
                        label = { Text("$m min") }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { if (it.length <= 3) customMinutes = it.filter(Char::isDigit) },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val v = customMinutes.toIntOrNull()
                        if (v != null && v in 1..720) {
                            onStartMinutes(v, fadeSec.roundToInt())
                            onDismiss()
                        }
                    },
                    enabled = (customMinutes.toIntOrNull() ?: 0) > 0
                ) {
                    Text("Set")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onStartEndOfTrack(fadeSec.roundToInt()); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) { Text("End of Song", maxLines = 1) }
                OutlinedButton(
                    onClick = { onStartEndOfPlaylist(fadeSec.roundToInt()); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) { Text("End of Queue", maxLines = 1) }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Gradual Fade-Out", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${fadeSec.roundToInt()} sec",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = fadeSec,
                    onValueChange = { fadeSec = it },
                    valueRange = 0f..60f,
                    steps = 11
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    playback: PlaybackUiState,
    historyTracks: List<AudioTrack>,
    onJumpTo: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    onSaveQueueAsPlaylist: () -> Unit,
    onPlayHistoryTrack: (AudioTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Up Next (${playback.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSaveQueueAsPlaylist, enabled = playback.queue.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Save queue as playlist")
                }
                IconButton(onClick = onClear, enabled = playback.queue.isNotEmpty()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear queue")
                }
            }
            TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Queue") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History") })
            }
            HorizontalDivider(color = ext.border.copy(alpha = 0.5f))

            if (selectedTab == 0) {
                if (playback.queue.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Queue is empty", color = ext.mutedText)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                            val isCurrent = idx == playback.currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable { onJumpTo(idx) }
                                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkImage(
                                    uri = track.artworkUri,
                                    contentDescription = track.title,
                                    decodeSizePx = 112,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.size(42.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (idx > 0) {
                                    IconButton(onClick = { onMove(idx, idx - 1) }) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (idx < playback.queue.lastIndex) {
                                    IconButton(onClick = { onMove(idx, idx + 1) }) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onRemove(idx) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                if (historyTracks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No listening history yet", color = ext.mutedText)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(historyTracks, key = { idx, t -> "hist_${t.id}_$idx" }) { _, track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlayHistoryTrack(track) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkImage(
                                    uri = track.artworkUri,
                                    contentDescription = track.title,
                                    decodeSizePx = 112,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.size(42.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrivingModeOverlay(
    playback: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    val track = playback.currentTrack
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("driving_mode_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DRIVING MODE", style = MaterialTheme.typography.labelSmall, color = primary, letterSpacing = 1.6.sp)
            OutlinedButton(onClick = onDismiss) {
                Text("Exit", fontSize = 18.sp)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = track?.title ?: "Nothing Playing",
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track?.artist ?: "Select music from library",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onPrevious,
                shape = CircleShape,
                color = Color(0xFF1A1C22),
                modifier = Modifier.size(86.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.action_previous), tint = Color.White, modifier = Modifier.size(46.dp))
                }
            }
            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = primary,
                modifier = Modifier.size(116.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playback.isPlaying) R.string.action_pause else R.string.action_play),
                        tint = Color.Black,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
            Surface(
                onClick = onNext,
                shape = CircleShape,
                color = Color(0xFF1A1C22),
                modifier = Modifier.size(86.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.action_next), tint = Color.White, modifier = Modifier.size(46.dp))
                }
            }
        }

        OutlinedButton(
            onClick = onToggleFavorite,
            enabled = track != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Icon(
                if (track?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (track?.isFavorite == true) primary else Color.White,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(if (track?.isFavorite == true) "Favorited" else "Add to Favorites", fontSize = 20.sp, color = Color.White)
        }
    }
}
