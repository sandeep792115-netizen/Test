package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.library.AudioUtils
import com.example.model.AlbumInfo
import com.example.model.ArtistInfo
import com.example.model.AudioTrack
import com.example.model.EnhancementMode
import com.example.model.FolderInfo
import com.example.model.GenreInfo
import com.example.model.LibrarySection
import com.example.model.PlaylistInfo
import com.example.model.SortDirection
import com.example.model.SortOption
import com.example.ui.AuralisViewModel
import com.example.ui.components.ArtworkImage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended

private data class CollectionDetail(
    val title: String,
    val subtitle: String,
    val artworkUri: String?,
    val tracks: List<AudioTrack>,
    val playlist: PlaylistInfo? = null
)

@Composable
fun LibraryScreen(
    viewModel: AuralisViewModel,
    onRequestScanMusic: () -> Unit,
    onPickAudioFolder: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onOpenStudio: () -> Unit,
    onTrackMore: (AudioTrack) -> Unit,
    onAddMultipleToPlaylist: (List<String>) -> Unit,
    onOpenNowPlaying: () -> Unit,
    contentBottomPadding: PaddingValues
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    val visibleTracks by viewModel.visibleTracks.collectAsStateWithLifecycle()
    val hiddenTracks by viewModel.hiddenTracks.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylists.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val dsp by viewModel.dspConfig.collectAsStateWithLifecycle()
    val device by viewModel.currentDevice.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    var section by rememberSaveable { mutableStateOf(LibrarySection.ALL_SONGS) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOption by rememberSaveable { mutableStateOf(SortOption.TITLE) }
    var sortDir by rememberSaveable { mutableStateOf(SortDirection.ASCENDING) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var importMenuOpen by remember { mutableStateOf(false) }
    var multiSelectIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var detail by remember { mutableStateOf<CollectionDetail?>(null) }

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistInfo?>(null) }
    var mergingPlaylist by remember { mutableStateOf<PlaylistInfo?>(null) }
    var exportM3uTarget by remember { mutableStateOf<PlaylistInfo?>(null) }

    val m3uExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val target = exportM3uTarget
        exportM3uTarget = null
        if (uri != null && target != null) viewModel.exportPlaylistM3u(target, uri)
    }
    val m3uImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPlaylistM3u(uri)
    }

    val inMultiSelect = multiSelectIds.isNotEmpty()
    BackHandler(enabled = inMultiSelect || detail != null || searchOpen) {
        when {
            inMultiSelect -> multiSelectIds = emptySet()
            detail != null -> detail = null
            searchOpen -> { searchOpen = false; searchQuery = "" }
        }
    }

    val filteredTracks = remember(visibleTracks, searchQuery, sortOption, sortDir) {
        val q = searchQuery.trim().lowercase()
        val base = if (q.isEmpty()) visibleTracks else visibleTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.genre.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
        val sorted = when (sortOption) {
            SortOption.TITLE -> base.sortedBy { it.title.lowercase() }
            SortOption.ARTIST -> base.sortedBy { it.artist.lowercase() }
            SortOption.ALBUM -> base.sortedBy { it.album.lowercase() }
            SortOption.DURATION -> base.sortedBy { it.durationMs }
            SortOption.DATE_ADDED -> base.sortedBy { it.dateAddedSec }
            SortOption.PLAY_COUNT -> base.sortedBy { it.playCount }
            SortOption.YEAR -> base.sortedBy { it.year }
        }
        if (sortDir == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    val albums = remember(filteredTracks) {
        filteredTracks.groupBy { "${it.album.lowercase()}::${it.artist.lowercase()}" }.map { (k, ts) ->
            val first = ts.first()
            AlbumInfo(k, first.album, first.artist, first.year, ts.firstOrNull { it.artworkUri != null }?.artworkUri, ts.sortedBy { it.trackNumber })
        }.sortedBy { it.title.lowercase() }
    }
    val artists = remember(filteredTracks) {
        filteredTracks.groupBy { it.artist }.map { (name, ts) ->
            ArtistInfo(name, ts.map { it.album }.distinct().size, ts.firstOrNull { it.artworkUri != null }?.artworkUri, ts)
        }.sortedBy { it.name.lowercase() }
    }
    val genres = remember(filteredTracks) {
        filteredTracks.groupBy { it.genre }.map { (g, ts) -> GenreInfo(g, ts) }.sortedBy { it.name.lowercase() }
    }
    val folders = remember(filteredTracks) {
        filteredTracks.groupBy { it.folderPath.ifBlank { it.folderName } }.map { (p, ts) ->
            FolderInfo(p, ts.first().folderName, ts)
        }.sortedBy { it.name.lowercase() }
    }

    // Keep playlist detail synchronized if tracks are edited
    val activeDetail = detail?.let { d ->
        val pl = d.playlist
        if (pl != null && !pl.isSmart) {
            val latest = userPlaylists.firstOrNull { it.id == pl.id }
            if (latest == null) null else {
                val byId = visibleTracks.associateBy { it.id }
                d.copy(
                    title = latest.name,
                    subtitle = latest.description.ifBlank { "${latest.trackIds.size} tracks" },
                    artworkUri = latest.artworkUri ?: latest.trackIds.firstNotNullOfOrNull { byId[it]?.artworkUri },
                    tracks = latest.trackIds.mapNotNull { byId[it] },
                    playlist = latest
                )
            }
        } else d
    }

    val bottomPad = contentBottomPadding.calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (inMultiSelect) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { multiSelectIds = emptySet() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                }
                Text("${multiSelectIds.size} selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val chosenTracks = visibleTracks.filter { it.id in multiSelectIds }
                IconButton(onClick = {
                    viewModel.playback.playQueue(chosenTracks, 0)
                    multiSelectIds = emptySet()
                }) { Icon(Icons.Rounded.PlayArrow, contentDescription = "Play selected") }
                IconButton(onClick = {
                    viewModel.playback.addToQueue(chosenTracks)
                    multiSelectIds = emptySet()
                }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Add selected to queue") }
                IconButton(onClick = {
                    onAddMultipleToPlaylist(multiSelectIds.toList())
                    multiSelectIds = emptySet()
                }) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add selected to playlist") }
                IconButton(onClick = {
                    multiSelectIds.forEach { viewModel.setHidden(it, section != LibrarySection.HIDDEN) }
                    multiSelectIds = emptySet()
                }) { Icon(Icons.Rounded.VisibilityOff, contentDescription = "Toggle hide") }
            }
        } else if (activeDetail != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { detail = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(activeDetail.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val pl = activeDetail.playlist
                if (pl != null && !pl.isSmart) {
                    var plMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { plMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more_options))
                        }
                        DropdownMenu(expanded = plMenu, onDismissRequest = { plMenu = false }) {
                            DropdownMenuItem(text = { Text("Edit Playlist") }, onClick = { plMenu = false; editingPlaylist = pl })
                            DropdownMenuItem(text = { Text("Duplicate") }, onClick = { plMenu = false; viewModel.duplicatePlaylist(pl.id) })
                            DropdownMenuItem(text = { Text("Merge Into…") }, onClick = { plMenu = false; mergingPlaylist = pl })
                            DropdownMenuItem(text = { Text("Export M3U") }, onClick = {
                                plMenu = false
                                exportM3uTarget = pl
                                m3uExportLauncher.launch("${pl.name}.m3u")
                            })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = {
                                plMenu = false
                                viewModel.deletePlaylist(pl.id)
                                detail = null
                            })
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }, modifier = Modifier.testTag("library_search_btn")) {
                    Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                }
                Box {
                    IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.testTag("library_sort_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort tracks")
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (opt == sortOption) "${opt.label} (${if (sortDir == SortDirection.ASCENDING) "↑" else "↓"})" else opt.label,
                                        color = if (opt == sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    if (sortOption == opt) {
                                        sortDir = if (sortDir == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING
                                    } else {
                                        sortOption = opt
                                        sortDir = SortDirection.ASCENDING
                                    }
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { importMenuOpen = true }, modifier = Modifier.testTag("library_import_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add or scan music")
                    }
                    DropdownMenu(expanded = importMenuOpen, onDismissRequest = { importMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_scan_music)) },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                            onClick = { importMenuOpen = false; onRequestScanMusic() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_add_folder)) },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                            onClick = { importMenuOpen = false; onPickAudioFolder() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_add_files)) },
                            leadingIcon = { Icon(Icons.Rounded.LibraryMusic, null) },
                            onClick = { importMenuOpen = false; onPickAudioFiles() }
                        )
                        DropdownMenuItem(
                            text = { Text("Import M3U Playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                            onClick = { importMenuOpen = false; m3uImportLauncher.launch(arrayOf("*/*")) }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search songs, artists, albums, folders…") },
                    singleLine = true,
                    shape = RoundedCornerShape(ext.cornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("library_search_input")
                )
            }
        }

        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
        }

        // Collection detail view
        if (activeDetail != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPad + 16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            uri = activeDetail.artworkUri,
                            contentDescription = activeDetail.title,
                            decodeSizePx = 320,
                            modifier = Modifier.size(104.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(activeDetail.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(activeDetail.subtitle, style = MaterialTheme.typography.bodyMedium, color = ext.mutedText, maxLines = 2)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.playback.playQueue(activeDetail.tracks, 0)
                                        onOpenNowPlaying()
                                    },
                                    enabled = activeDetail.tracks.isNotEmpty()
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val shuffled = activeDetail.tracks.shuffled()
                                        viewModel.playback.playQueue(shuffled, 0)
                                        onOpenNowPlaying()
                                    },
                                    enabled = activeDetail.tracks.isNotEmpty()
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                if (activeDetail.tracks.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            Text("No tracks in this collection yet.", color = ext.mutedText)
                        }
                    }
                } else {
                    itemsIndexed(activeDetail.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                        TrackListRow(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            showBadge = settings.showFormatBadges,
                            inMultiSelect = inMultiSelect,
                            isSelected = track.id in multiSelectIds,
                            onClick = {
                                if (inMultiSelect) {
                                    multiSelectIds = multiSelectIds.toggle(track.id)
                                } else {
                                    viewModel.playback.playQueue(activeDetail.tracks, idx)
                                    onOpenNowPlaying()
                                }
                            },
                            onLongClick = { multiSelectIds = multiSelectIds + track.id },
                            onMore = { onTrackMore(track) }
                        )
                    }
                }
            }
        } else if (visibleTracks.isEmpty() && hiddenTracks.isEmpty() && section != LibrarySection.PLAYLISTS) {
            // Empty library state
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                item {
                    SectionFilterRail(section = section, onSelect = { section = it })
                    Spacer(Modifier.height(16.dp))
                    EmptyLibraryCard(
                        onScan = onRequestScanMusic,
                        onAddFolder = onPickAudioFolder,
                        onAddFiles = onPickAudioFiles
                    )
                    Spacer(Modifier.height(bottomPad + 20.dp))
                }
            }
        } else {
            SectionFilterRail(section = section, onSelect = { section = it })

            when (section) {
                LibrarySection.ALBUMS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 152.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad + 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(albums, key = { it.key }) { album ->
                            AlbumGridCard(album) {
                                detail = CollectionDetail(
                                    title = album.title,
                                    subtitle = "${album.artist} · ${album.tracks.size} tracks",
                                    artworkUri = album.artworkUri,
                                    tracks = album.tracks
                                )
                            }
                        }
                    }
                }
                LibrarySection.ARTISTS -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPad + 16.dp)) {
                        items(artists, key = { it.name }) { artist ->
                            GroupRow(
                                icon = Icons.Rounded.Person,
                                title = artist.name,
                                subtitle = "${artist.albumCount} album${if (artist.albumCount == 1) "" else "s"} · ${artist.tracks.size} songs",
                                artworkUri = artist.artworkUri,
                                onClick = {
                                    detail = CollectionDetail(artist.name, "${artist.tracks.size} songs", artist.artworkUri, artist.tracks)
                                }
                            )
                        }
                    }
                }
                LibrarySection.GENRES -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPad + 16.dp)) {
                        items(genres, key = { it.name }) { g ->
                            GroupRow(
                                icon = Icons.Rounded.Tag,
                                title = g.name,
                                subtitle = "${g.tracks.size} songs",
                                artworkUri = null,
                                onClick = { detail = CollectionDetail(g.name, "${g.tracks.size} songs", null, g.tracks) }
                            )
                        }
                    }
                }
                LibrarySection.FOLDERS -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPad + 16.dp)) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = onPickAudioFolder, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_add_folder))
                                }
                            }
                        }
                        items(folders, key = { it.path }) { f ->
                            GroupRow(
                                icon = Icons.Rounded.Folder,
                                title = f.name,
                                subtitle = "${f.path} · ${f.tracks.size} songs",
                                artworkUri = null,
                                onClick = { detail = CollectionDetail(f.name, f.path, null, f.tracks) }
                            )
                        }
                    }
                }
                LibrarySection.PLAYLISTS -> {
                    val byId = remember(visibleTracks) { visibleTracks.associateBy { it.id } }
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPad + 16.dp)) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(onClick = { showCreatePlaylist = true }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_create_playlist))
                                }
                                OutlinedButton(onClick = { m3uImportLauncher.launch(arrayOf("*/*")) }) {
                                    Text("Import M3U")
                                }
                            }
                            Text(
                                "Smart Playlists",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.mutedText,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(smartPlaylists, key = { it.id }) { sp ->
                                    val tracks = sp.trackIds.mapNotNull { byId[it] }
                                    Surface(
                                        onClick = {
                                            detail = CollectionDetail(sp.name, sp.description, tracks.firstOrNull()?.artworkUri, tracks, sp)
                                        },
                                        shape = RoundedCornerShape(ext.cornerRadius),
                                        color = ext.surfaceElevated,
                                        modifier = Modifier
                                            .width(156.dp)
                                            .border(1.dp, ext.border.copy(alpha = 0.6f), RoundedCornerShape(ext.cornerRadius))
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(sp.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(sp.description, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            Text(
                                "Your Playlists (${userPlaylists.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.mutedText,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
                            )
                        }
                        if (userPlaylists.isEmpty()) {
                            item {
                                Text(
                                    "Create unlimited offline playlists or import existing .m3u files.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.mutedText,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            items(userPlaylists, key = { it.id }) { pl ->
                                val tracks = pl.trackIds.mapNotNull { byId[it] }
                                GroupRow(
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    title = pl.name,
                                    subtitle = pl.description.ifBlank { "${tracks.size} track${if (tracks.size == 1) "" else "s"}" },
                                    artworkUri = pl.artworkUri ?: tracks.firstOrNull()?.artworkUri,
                                    onClick = {
                                        detail = CollectionDetail(
                                            pl.name,
                                            pl.description.ifBlank { "${tracks.size} tracks" },
                                            pl.artworkUri ?: tracks.firstOrNull()?.artworkUri,
                                            tracks,
                                            pl
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                else -> {
                    val list = remember(section, filteredTracks, hiddenTracks) {
                        when (section) {
                            LibrarySection.FAVORITES -> filteredTracks.filter { it.isFavorite }
                            LibrarySection.RECENTLY_PLAYED -> filteredTracks.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }
                            LibrarySection.MOST_PLAYED -> filteredTracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
                            LibrarySection.RECENTLY_ADDED -> filteredTracks.sortedByDescending { it.dateAddedSec }
                            LibrarySection.HIDDEN -> hiddenTracks
                            else -> filteredTracks
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomPad + 16.dp)
                    ) {
                        if (section == LibrarySection.ALL_SONGS && searchQuery.isBlank() && visibleTracks.isNotEmpty()) {
                            item {
                                StudioHeroBannerCard(
                                    trackCount = visibleTracks.size,
                                    losslessCount = visibleTracks.count { it.isLosslessFormat },
                                    mode = dsp.mode,
                                    deviceName = device.type.label,
                                    onShuffleAll = {
                                        viewModel.playback.playQueue(visibleTracks.shuffled(), 0)
                                        onOpenNowPlaying()
                                    },
                                    onOpenStudio = onOpenStudio
                                )
                            }
                        }
                        if (list.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(stringResource(R.string.empty_section_title), style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(6.dp))
                                    Text(stringResource(R.string.empty_section_body), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                            }
                        } else {
                            itemsIndexed(list, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                                TrackListRow(
                                    track = track,
                                    isCurrent = playback.currentTrack?.id == track.id,
                                    showBadge = settings.showFormatBadges,
                                    inMultiSelect = inMultiSelect,
                                    isSelected = track.id in multiSelectIds,
                                    onClick = {
                                        if (inMultiSelect) {
                                            multiSelectIds = multiSelectIds.toggle(track.id)
                                        } else {
                                            viewModel.playback.playQueue(list, idx)
                                            onOpenNowPlaying()
                                        }
                                    },
                                    onLongClick = { multiSelectIds = multiSelectIds + track.id },
                                    onMore = { onTrackMore(track) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist || editingPlaylist != null) {
        val editing = editingPlaylist
        PlaylistEditorDialog(
            initialName = editing?.name ?: "",
            initialDesc = editing?.description ?: "",
            initialArtUri = editing?.artworkUri,
            title = if (editing == null) "New Playlist" else "Edit Playlist",
            onSave = { name, desc, art ->
                if (editing == null) viewModel.createPlaylist(name, desc, artworkUri = art)
                else viewModel.updatePlaylistMeta(editing.id, name, desc, art)
                showCreatePlaylist = false
                editingPlaylist = null
            },
            onDismiss = { showCreatePlaylist = false; editingPlaylist = null }
        )
    }

    mergingPlaylist?.let { src ->
        val targets = userPlaylists.filter { it.id != src.id }
        AlertDialog(
            onDismissRequest = { mergingPlaylist = null },
            containerColor = ext.surfaceElevated,
            title = { Text("Merge \"${src.name}\" into…") },
            text = {
                if (targets.isEmpty()) Text("Create another playlist first to merge into.")
                else Column {
                    targets.forEach { t ->
                        TextButton(
                            onClick = { viewModel.mergePlaylists(src.id, t.id); mergingPlaylist = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(t.name, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { mergingPlaylist = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun SectionFilterRail(section: LibrarySection, onSelect: (LibrarySection) -> Unit) {
    val ext = LocalAuralisExtended.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(LibrarySection.entries) { item ->
            val selected = item == section
            FilterChip(
                selected = selected,
                onClick = { onSelect(item) },
                label = { Text(item.label, style = MaterialTheme.typography.labelLarge) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = ext.surfaceElevated,
                    labelColor = ext.mutedText
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = ext.border.copy(alpha = 0.6f)
                )
            )
        }
    }
}

@Composable
private fun StudioHeroBannerCard(
    trackCount: Int,
    losslessCount: Int,
    mode: EnhancementMode,
    deviceName: String,
    onShuffleAll: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val shape = RoundedCornerShape(ext.cornerRadius + 4.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(148.dp)
            .clip(shape)
            .border(1.dp, ext.border.copy(alpha = 0.7f), shape)
    ) {
        Image(
            painter = painterResource(R.drawable.img_studio_banner_1797422626117),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xE60A0B0E),
                            Color(0xB30A0B0E),
                            Color(0x550A0B0E)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = mode.shortLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Headphones, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(deviceName, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                }
            }
            Column {
                Text(
                    "$trackCount Track${if (trackCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Text(
                    if (losslessCount > 0) "$losslessCount lossless · original files preserved" else "Offline-first · gapless playback",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.74f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onShuffleAll,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("shuffle_all_btn")
                ) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_shuffle_all))
                }
                OutlinedButton(
                    onClick = onOpenStudio,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("EQ Studio")
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    onScan: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val shape = RoundedCornerShape(ext.cornerRadius + 6.dp)
    Surface(
        shape = shape,
        color = ext.surfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.border.copy(alpha = 0.7f), shape)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.img_empty_library_1797422628934),
                contentDescription = "Audiophile headphones and volume dial",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.empty_library_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.empty_library_body), style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth().testTag("empty_scan_music_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_scan_music))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onAddFolder, modifier = Modifier.weight(1f).testTag("empty_add_folder_btn")) {
                        Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_folder))
                    }
                    OutlinedButton(onClick = onAddFiles, modifier = Modifier.weight(1f).testTag("empty_add_files_btn")) {
                        Icon(Icons.Rounded.LibraryMusic, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_files))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackListRow(
    track: AudioTrack,
    isCurrent: Boolean,
    showBadge: Boolean,
    inMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                    else -> Color.Transparent
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (inMultiSelect) {
            Icon(
                if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else ext.mutedText,
                modifier = Modifier.padding(end = 10.dp).size(22.dp)
            )
        }
        ArtworkImage(
            uri = track.artworkUri,
            contentDescription = track.title,
            cornerRadius = (ext.config.cornerRadiusDp * 0.55f).dp,
            decodeSizePx = 128,
            modifier = Modifier.size(50.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isFavorite) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showBadge) {
                    val badgeColor = when {
                        track.isHiRes -> MaterialTheme.colorScheme.primary
                        track.isLosslessFormat -> ext.losslessColor
                        else -> ext.mutedText
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (track.isHiRes) "HI-RES" else track.formatLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeColor
                        )
                    }
                }
                Text(
                    text = "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = AudioUtils.formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            modifier = Modifier.padding(start = 6.dp)
        )
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more_options), tint = ext.mutedText, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AlbumGridCard(album: AlbumInfo, onClick: () -> Unit) {
    val ext = LocalAuralisExtended.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ext.cornerRadius))
            .background(ext.surfaceElevated)
            .border(1.dp, ext.border.copy(alpha = 0.45f), RoundedCornerShape(ext.cornerRadius))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ArtworkImage(
            uri = album.artworkUri,
            contentDescription = album.title,
            cornerRadius = (ext.config.cornerRadiusDp * 0.7f).dp,
            decodeSizePx = 320,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
        )
        Column {
            Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${album.artist} · ${album.tracks.size}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    artworkUri: String?,
    onClick: () -> Unit
) {
    val ext = LocalAuralisExtended.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (artworkUri != null) {
            ArtworkImage(uri = artworkUri, contentDescription = title, cornerRadius = 10.dp, decodeSizePx = 128, modifier = Modifier.size(48.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.surfaceElevated)
                    .border(1.dp, ext.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaylistEditorDialog(
    initialName: String,
    initialDesc: String,
    initialArtUri: String?,
    title: String,
    onSave: (String, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalAuralisExtended.current
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDesc) }
    var art by remember { mutableStateOf(initialArtUri) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            art = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceElevated,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtworkImage(uri = art, contentDescription = null, decodeSizePx = 144, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cover Art")
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSave(name, desc, art) }) { Text(stringResource(R.string.action_save)) }
        }
    )
}

private fun Set<String>.toggle(id: String): Set<String> = if (id in this) this - id else this + id
