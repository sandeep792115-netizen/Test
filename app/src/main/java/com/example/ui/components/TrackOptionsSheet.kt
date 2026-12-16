package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.library.AudioUtils
import com.example.data.library.LrcParser
import com.example.model.AudioTrack
import com.example.model.DetailedAudioInfo
import com.example.model.FormatClassifier
import com.example.model.PlaylistInfo
import com.example.ui.theme.LocalAuralisExtended
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: AudioTrack,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onShowInfo: () -> Unit,
    onEditMetadata: () -> Unit,
    onEditLyrics: () -> Unit,
    onTrimAndRingtone: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ext.surfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    uri = track.artworkUri,
                    contentDescription = track.title,
                    decodeSizePx = 128,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(50.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} · ${track.shortTechLabel}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1)
                }
            }
            HorizontalDivider(color = ext.border.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 6.dp))

            SheetActionRow(Icons.Rounded.PlayArrow, "Play Next") { onPlayNext(); onDismiss() }
            SheetActionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Queue") { onAddToQueue(); onDismiss() }
            SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to Playlist") { onDismiss(); onAddToPlaylist() }
            SheetActionRow(
                if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (track.isFavorite) "Remove from Favorites" else "Add to Favorites"
            ) { onToggleFavorite(); onDismiss() }
            SheetActionRow(Icons.Rounded.Info, "Audio Info & Codec") { onDismiss(); onShowInfo() }
            SheetActionRow(Icons.Rounded.Edit, "Edit Metadata & Artwork") { onDismiss(); onEditMetadata() }
            SheetActionRow(Icons.Rounded.Lyrics, "Lyrics Editor / Import LRC") { onDismiss(); onEditLyrics() }
            SheetActionRow(Icons.Rounded.ContentCut, "Trim Audio & Set Ringtone") { onDismiss(); onTrimAndRingtone() }
            SheetActionRow(Icons.Rounded.Share, "Share Audio File") { onShare(); onDismiss() }
            SheetActionRow(
                if (track.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                if (track.isHidden) "Unhide Song" else "Hide Song"
            ) { onToggleHidden(); onDismiss() }
        }
    }
}

@Composable
private fun SheetActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun AudioInfoDialog(track: AudioTrack, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    var info by remember(track.id) { mutableStateOf<DetailedAudioInfo?>(null) }

    LaunchedEffect(track.id) {
        info = AudioUtils.inspectTrack(context, track)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text("Audio Information") },
        text = {
            val d = info
            if (d == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Inspecting stream headers…")
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    InfoRow("File", d.fileName)
                    InfoRow("Format", "${d.formatLabel} (${if (d.isLosslessDecode) "Lossless decode" else "Lossy"})")
                    InfoRow("Codec MIME", d.codecMime.ifBlank { d.mimeType })
                    InfoRow("Sample Rate", if (d.sampleRateHz > 0) "${d.sampleRateHz} Hz" else "—")
                    InfoRow("Bit Depth", if (d.bitDepth > 0) "${d.bitDepth}-bit" else "Encoded / Variable")
                    InfoRow("Bitrate", if (d.bitrateKbps > 0) "${d.bitrateKbps} kbps" else "—")
                    InfoRow("Channels", FormatClassifier.channelsLabel(d.channels))
                    InfoRow("Duration", AudioUtils.formatDuration(d.durationMs))
                    InfoRow("File Size", AudioUtils.formatSize(d.sizeBytes))
                    InfoRow("Folder", track.folderPath.ifBlank { track.folderName })
                    InfoRow("Play Count", "${track.playCount} plays")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.signal_path_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    val ext = LocalAuralisExtended.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, modifier = Modifier.weight(0.4f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(0.6f))
    }
}

@Composable
fun MetadataEditorDialog(
    track: AudioTrack,
    onSave: (title: String, artist: String, album: String, genre: String, year: Int?, artworkUri: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artist) }
    var album by remember { mutableStateOf(track.album) }
    var genre by remember { mutableStateOf(track.genre) }
    var year by remember { mutableStateOf(if (track.year > 0) track.year.toString() else "") }
    var artUri by remember { mutableStateOf(track.artworkUri) }

    val artPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            artUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text("Edit Metadata & Artwork") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtworkImage(uri = artUri, contentDescription = null, decodeSizePx = 144, modifier = Modifier.size(58.dp))
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        artPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Artwork")
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = year,
                    onValueChange = { if (it.length <= 4) year = it.filter(Char::isDigit) },
                    label = { Text("Year") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Stored locally in Auralis without altering or re-encoding your original audio file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            Button(onClick = { onSave(title, artist, album, genre, year.toIntOrNull(), artUri); onDismiss() }) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
fun LyricsEditorDialog(
    trackTitle: String,
    initialRaw: String,
    currentPositionMs: Long,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    var text by remember { mutableStateOf(initialRaw) }

    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()?.let { text = it }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text("Lyrics · $trackTitle", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { lrcPicker.launch(arrayOf("*/*")) }) { Text("Import .LRC") }
                    OutlinedButton(onClick = {
                        val stamp = LrcParser.formatTimestamp(currentPositionMs)
                        text = if (text.isBlank()) "$stamp " else "$text\n$stamp "
                    }) { Text("+ Timestamp") }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Plain or [mm:ss.xx] synced lyrics") },
                    minLines = 7,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            Button(onClick = { onSave(text); onDismiss() }) { Text(stringResource(R.string.action_save)) }
        }
    )
}

@Composable
fun AudioTrimmerDialog(
    track: AudioTrack,
    onTrimCompleted: (File) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    val scope = rememberCoroutineScope()
    val totalMs = track.durationMs.coerceAtLeast(1000L)
    var range by remember { mutableStateOf(0f..totalMs.toFloat()) }
    var busy by remember { mutableStateOf(false) }
    var lastFile by remember { mutableStateOf<File?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text("Trim & Ringtone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Start: ${AudioUtils.formatDuration(range.start.toLong())}", style = MaterialTheme.typography.labelSmall)
                    Text("End: ${AudioUtils.formatDuration(range.endInclusive.toLong())}", style = MaterialTheme.typography.labelSmall)
                }
                RangeSlider(
                    value = range,
                    onValueChange = { range = it },
                    valueRange = 0f..totalMs.toFloat()
                )
                Text(
                    "Selection: ${AudioUtils.formatDuration((range.endInclusive - range.start).toLong())} (original file untouched)",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Exporting trimmed clip…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                lastFile?.let { f ->
                    Text("Saved: ${f.name}", style = MaterialTheme.typography.bodySmall, color = ext.losslessColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            context.startActivity(Intent.createChooser(AudioUtils.shareFileIntent(context, f), "Share Clip"))
                        }) { Text("Share") }
                        Button(onClick = {
                            if (!Settings.System.canWrite(context)) {
                                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                                onMessage("Enable 'Modify system settings', then tap Set Ringtone again.")
                            } else {
                                scope.launch {
                                    val res = AudioUtils.saveAndSetRingtone(context, f, track.title)
                                    onMessage(res.getOrElse { it.message ?: "Failed to set ringtone." })
                                }
                            }
                        }) { Text("Set Ringtone") }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        val res = AudioUtils.trimAudioClip(context, track, range.start.toLong(), range.endInclusive.toLong())
                        busy = false
                        res.onSuccess { file ->
                            lastFile = file
                            onTrimCompleted(file)
                            onMessage("Trimmed clip saved to Trimmed Clips.")
                        }.onFailure { err ->
                            onMessage(err.message ?: "Trim failed.")
                        }
                    }
                }
            ) { Text("Export Clip") }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistInfo>,
    onSelect: (Long) -> Unit,
    onCreateNew: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text("Add to Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                playlists.filter { !it.isSmart }.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(pl.id); onDismiss() }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(pl.name, style = MaterialTheme.typography.titleSmall)
                        Text("${pl.trackIds.size}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    }
                }
                if (playlists.any { !it.isSmart }) HorizontalDivider(color = ext.border.copy(alpha = 0.5f))
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Or create new playlist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newDesc, onValueChange = { newDesc = it }, label = { Text("Description (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            Button(
                enabled = newName.isNotBlank(),
                onClick = { onCreateNew(newName, newDesc); onDismiss() }
            ) { Text("Create & Add") }
        }
    )
}
