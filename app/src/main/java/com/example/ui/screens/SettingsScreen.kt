package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.library.AudioUtils
import com.example.model.AppThemeId
import com.example.model.ArtworkStyle
import com.example.model.AudioTrack
import com.example.model.FontChoice
import com.example.model.NavLayoutStyle
import com.example.model.PlayerLayout
import com.example.model.VisualizerStyle
import com.example.ui.AuralisViewModel
import com.example.ui.theme.AccentSwatchOptions
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import com.example.ui.theme.paletteFor
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: AuralisViewModel,
    onPickAudioFolder: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    contentBottomPadding: PaddingValues
) {
    val ext = LocalAuralisExtended.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val bottomPad = contentBottomPadding.calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("settings_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Settings, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text("Settings & Themes", style = MaterialTheme.typography.headlineSmall)
        }

        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Themes") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Insights") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Playback") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Backup") })
        }
        HorizontalDivider(color = ext.border.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = bottomPad + 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (tab) {
                0 -> ThemesTab(viewModel)
                1 -> InsightsTab(viewModel, onOpenNowPlaying)
                2 -> PlaybackSettingsTab(viewModel, onPickAudioFolder)
                3 -> BackupAndPrivacyTab(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemesTab(viewModel: AuralisViewModel) {
    val ext = LocalAuralisExtended.current
    val theme by viewModel.themeConfig.collectAsStateWithLifecycle()
    val savedThemes by viewModel.savedThemes.collectAsStateWithLifecycle()
    var showSaveTheme by remember { mutableStateOf(false) }

    val exportThemes = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportThemes(uri)
    }
    val importThemes = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importThemes(uri)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Built-In Themes (15)", style = MaterialTheme.typography.titleMedium)
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(AppThemeId.entries, key = { it.key }) { id ->
            val pal = paletteFor(id)
            val selected = theme.themeId == id && theme.customBackgroundArgb == null
            Column(
                modifier = Modifier
                    .width(104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(pal.background, pal.backgroundEnd)))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) pal.primary else pal.border,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        viewModel.updateTheme {
                            it.copy(themeId = id, customAccentArgb = null, customBackgroundArgb = null, customGradientEndArgb = null)
                        }
                    }
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(pal.primary))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(pal.secondary))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(pal.surfaceElevated))
                }
                Text(
                    id.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = pal.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // Custom Accent Swatches
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Custom Accent Color", style = MaterialTheme.typography.titleSmall)
            if (theme.customAccentArgb != null) {
                TextButton(onClick = { viewModel.updateTheme { it.copy(customAccentArgb = null) } }) { Text("Reset") }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AccentSwatchOptions.forEach { (label, argb) ->
                val active = theme.customAccentArgb == argb
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.updateTheme { it.copy(customAccentArgb = argb) } },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(argb.toInt()))
                            .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else ext.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) Icon(Icons.Rounded.Check, contentDescription = label, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    // Custom Background Gradient presets
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Custom Background / Gradient", style = MaterialTheme.typography.titleSmall)
            if (theme.customBackgroundArgb != null) {
                TextButton(onClick = { viewModel.updateTheme { it.copy(customBackgroundArgb = null, customGradientEndArgb = null) } }) { Text("Reset") }
            }
        }
        val bgPresets = listOf(
            Triple("Obsidian", 0xFF0A0B0EL, 0xFF141820L),
            Triple("Deep Void", 0xFF000000L, 0xFF000000L),
            Triple("Indigo Dusk", 0xFF0B0D24L, 0xFF1C1030L),
            Triple("Pine Mist", 0xFF071410L, 0xFF0E241EL),
            Triple("Espresso", 0xFF140E0BL, 0xFF241712L),
            Triple("Slate Blue", 0xFF0A141EL, 0xFF14283BL)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            bgPresets.forEach { (name, s, e) ->
                FilterChip(
                    selected = theme.customBackgroundArgb == s && theme.customGradientEndArgb == e,
                    onClick = { viewModel.updateTheme { it.copy(customBackgroundArgb = s, customGradientEndArgb = e) } },
                    label = { Text(name) }
                )
            }
        }
    }

    // Typography, Corner Radius, Artwork Style, Nav Layout, Player Layout, Visualizer
    StudioCard {
        Text("Typography", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FontChoice.entries.forEach { fc ->
                FilterChip(selected = theme.fontChoice == fc, onClick = { viewModel.updateTheme { it.copy(fontChoice = fc) } }, label = { Text(fc.label) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Corner Radius", style = MaterialTheme.typography.titleSmall)
            Text("${theme.cornerRadiusDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = theme.cornerRadiusDp, onValueChange = { v -> viewModel.updateTheme { it.copy(cornerRadiusDp = v) } }, valueRange = 0f..28f)
    }

    StudioCard {
        Text("Artwork Style", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ArtworkStyle.entries.forEach { st ->
                FilterChip(selected = theme.artworkStyle == st, onClick = { viewModel.updateTheme { it.copy(artworkStyle = st) } }, label = { Text(st.label) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Navigation Bar Style", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavLayoutStyle.entries.forEach { nav ->
                FilterChip(selected = theme.navLayoutStyle == nav, onClick = { viewModel.updateTheme { it.copy(navLayoutStyle = nav) } }, label = { Text(nav.label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Smooth Animations & Spinning Vinyl", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Switch(checked = theme.animationsEnabled, onCheckedChange = { v -> viewModel.updateTheme { it.copy(animationsEnabled = v) } })
        }
    }

    StudioCard {
        Text("Now Playing Layout (7)", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayerLayout.entries.forEach { pl ->
                FilterChip(selected = theme.playerLayout == pl, onClick = { viewModel.updateTheme { it.copy(playerLayout = pl) } }, label = { Text(pl.label) })
            }
        }
        if (theme.playerLayout == PlayerLayout.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            val c = theme.customPlayerLayout
            CustomLayoutToggle("Show Album Name", c.showAlbumName) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showAlbumName = v)) } }
            CustomLayoutToggle("Show Audio Format Badge", c.showTechBadge) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showTechBadge = v)) } }
            CustomLayoutToggle("Show Signal Path Chip", c.showSignalPathChip) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showSignalPathChip = v)) } }
            CustomLayoutToggle("Show Instant A/B Button", c.showAbCompare) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showAbCompare = v)) } }
            CustomLayoutToggle("Show Bottom Utility Row", c.showExtraActionRow) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showExtraActionRow = v)) } }
            CustomLayoutToggle("Show Visualizer", c.showVisualizer) { v -> viewModel.updateTheme { it.copy(customPlayerLayout = c.copy(showVisualizer = v)) } }
        }
        Spacer(Modifier.height(10.dp))
        Text("Visualizer Style", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            VisualizerStyle.entries.forEach { vs ->
                FilterChip(selected = theme.visualizerStyle == vs, onClick = { viewModel.updateTheme { it.copy(visualizerStyle = vs) } }, label = { Text(vs.label) })
            }
        }
    }

    // Saved / Import / Export Themes
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Saved Custom Themes (${savedThemes.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { showSaveTheme = true }) { Icon(Icons.Rounded.Save, contentDescription = "Save current theme") }
            IconButton(onClick = { exportThemes.launch("auralis_themes.json") }, enabled = savedThemes.isNotEmpty()) { Icon(Icons.Rounded.Upload, contentDescription = "Export themes") }
            IconButton(onClick = { importThemes.launch(arrayOf("application/json", "*/*")) }) { Icon(Icons.Rounded.Download, contentDescription = "Import themes") }
        }
        savedThemes.forEach { st ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { viewModel.updateTheme { st.config } }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(st.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(st.config.themeId.label, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                IconButton(onClick = { viewModel.deleteCustomTheme(st.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete theme", modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showSaveTheme) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveTheme = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Save Custom Theme") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Theme Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            dismissButton = { TextButton(onClick = { showSaveTheme = false }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = { viewModel.saveCustomTheme(name); showSaveTheme = false }) { Text(stringResource(R.string.action_save)) }
            }
        )
    }
}

@Composable
private fun CustomLayoutToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InsightsTab(viewModel: AuralisViewModel, onOpenNowPlaying: () -> Unit) {
    val ext = LocalAuralisExtended.current
    val stats by viewModel.listeningStats.collectAsStateWithLifecycle()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Insights, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Smart Listening (100% On-Device)", style = MaterialTheme.typography.titleMedium)
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatBox("Listening Time", AudioUtils.formatListenTime(stats.totalListenMs), Modifier.weight(1f))
        StatBox("Total Plays", "${stats.totalPlays}", Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatBox("Lossless Tracks", "${stats.losslessTracks} / ${stats.totalTracks}", Modifier.weight(1f))
        StatBox("Favorites", "${stats.favoriteTracks}", Modifier.weight(1f))
    }

    if (stats.topArtists.isNotEmpty()) {
        StudioCard {
            Text("Top Artists", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            stats.topArtists.forEach { (artist, plays) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("$plays plays", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    MiniTrackListCard("Most Played", stats.mostPlayed, "Play tracks to see your most-played favorites.") { list, idx ->
        viewModel.playback.playQueue(list, idx); onOpenNowPlaying()
    }
    MiniTrackListCard("Recently Forgotten Favorites", stats.forgottenFavorites, "Favorites you haven't played in 14+ days appear here.") { list, idx ->
        viewModel.playback.playQueue(list, idx); onOpenNowPlaying()
    }
    MiniTrackListCard("Local Recommendations", stats.recommendations, "Unplayed tracks matching artists & genres you enjoy appear here.") { list, idx ->
        viewModel.playback.playQueue(list, idx); onOpenNowPlaying()
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    val ext = LocalAuralisExtended.current
    val shape = RoundedCornerShape(ext.cornerRadius)
    Surface(
        shape = shape,
        color = ext.surfaceElevated,
        modifier = modifier.border(1.dp, ext.border.copy(alpha = 0.55f), shape)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
            Spacer(Modifier.height(4.dp))
            Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MiniTrackListCard(
    title: String,
    tracks: List<AudioTrack>,
    emptyText: String,
    onPlay: (List<AudioTrack>, Int) -> Unit
) {
    val ext = LocalAuralisExtended.current
    StudioCard {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        if (tracks.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        } else {
            tracks.take(6).forEachIndexed { idx, t ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onPlay(tracks, idx) }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1)
                    }
                    if (t.playCount > 0) {
                        Text("${t.playCount}×", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackSettingsTab(viewModel: AuralisViewModel, onPickAudioFolder: () -> Unit) {
    val ext = LocalAuralisExtended.current
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val sources by viewModel.scannedSources.collectAsStateWithLifecycle()

    StudioCard {
        SettingSwitch("Gapless Playback", "Seamless transitions between album tracks (disables crossfade)", settings.gaplessPlayback) { v ->
            viewModel.updateSettings { it.copy(gaplessPlayback = v) }
        }
        if (!settings.gaplessPlayback) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Crossfade Duration", style = MaterialTheme.typography.bodyMedium)
                Text("${settings.crossfadeSec} sec", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = settings.crossfadeSec.toFloat(), onValueChange = { v -> viewModel.updateSettings { it.copy(crossfadeSec = v.roundToInt()) } }, valueRange = 0f..12f, steps = 11)
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Seek Interval", style = MaterialTheme.typography.bodyMedium)
            Text("${settings.seekIntervalSec} sec", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = settings.seekIntervalSec.toFloat(), onValueChange = { v -> viewModel.updateSettings { it.copy(seekIntervalSec = v.roundToInt()) } }, valueRange = 5f..30f, steps = 4)
        SettingSwitch("Resume Last Session on Launch", "Restores queue and track position", settings.resumeOnStartup) { v ->
            viewModel.updateSettings { it.copy(resumeOnStartup = v) }
        }
        SettingSwitch("Auto-Revert Smart Enhance", "Automatically restore Original output if clipping/degradation rises", settings.autoRevertDsp) { v ->
            viewModel.updateSettings { it.copy(autoRevertDsp = v) }
        }
        SettingSwitch("Swipe Artwork to Skip", "Horizontal swipe gesture on Now Playing artwork", settings.swipeArtworkToSkip) { v ->
            viewModel.updateSettings { it.copy(swipeArtworkToSkip = v) }
        }
        SettingSwitch("Show Format Badges", "Display FLAC, WAV, HI-RES, MP3 tags in library rows", settings.showFormatBadges) { v ->
            viewModel.updateSettings { it.copy(showFormatBadges = v) }
        }
    }

    OutlinedButton(onClick = { viewModel.setDrivingMode(true) }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.DirectionsCar, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Launch Driving Mode")
    }

    // Linked Folders Manager
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Linked Media Folders (${sources.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { viewModel.scheduleBackgroundScan() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Background rescan")
            }
            IconButton(onClick = onPickAudioFolder) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add folder")
            }
        }
        if (sources.isEmpty()) {
            Text("No SAF folders or files linked yet. Add local folders above.", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        } else {
            sources.forEach { src ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(src.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${src.mediaKind.uppercase()} · ${if (src.isTree) "Folder" else "File"}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    }
                    IconButton(onClick = { viewModel.removeSource(src.uri) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove source", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val ext = LocalAuralisExtended.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun BackupAndPrivacyTab(viewModel: AuralisViewModel) {
    val ext = LocalAuralisExtended.current
    val exportFull = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportFullBackup(uri)
    }
    val importFull = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importFullBackup(uri)
    }
    val exportEq = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportEqTemplates(uri)
    }
    val importEq = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importEqTemplates(uri)
    }
    val exportTh = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportThemes(uri)
    }
    val importTh = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importThemes(uri)
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Backup, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Full App Backup", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))
        Text("Saves playlists, favorites, EQ templates, custom themes, per-device audio profiles, and settings into a single portable JSON file.", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { exportFull.launch("auralis_backup.json") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
            OutlinedButton(onClick = { importFull.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore")
            }
        }
    }

    StudioCard {
        Text("Selective Backups", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { exportEq.launch("auralis_eq.json") }, modifier = Modifier.weight(1f)) { Text("Export EQ") }
            OutlinedButton(onClick = { importEq.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) { Text("Import EQ") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { exportTh.launch("auralis_themes.json") }, modifier = Modifier.weight(1f)) { Text("Export Themes") }
            OutlinedButton(onClick = { importTh.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) { Text("Import Themes") }
        }
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = ext.losslessColor)
            Spacer(Modifier.width(8.dp))
            Text("Privacy & Audio Integrity", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.privacy_statement), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.signal_path_disclaimer), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
    }
}
