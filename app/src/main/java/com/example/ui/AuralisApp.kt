package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.model.AudioTrack
import com.example.model.NavLayoutStyle
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AudioInfoDialog
import com.example.ui.components.AudioTrimmerDialog
import com.example.ui.components.DrivingModeOverlay
import com.example.ui.components.LyricsEditorDialog
import com.example.ui.components.MetadataEditorDialog
import com.example.ui.components.MiniPlayer
import com.example.ui.components.QueueSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerOverlay
import com.example.ui.screens.VideoScreen
import com.example.ui.theme.AuralisTheme
import com.example.ui.theme.LocalAuralisExtended

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_STUDIO = "studio"
private const val ROUTE_VIDEO = "video"
private const val ROUTE_SETTINGS = "settings"

private data class NavDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    NavDest(ROUTE_LIBRARY, R.string.nav_library, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavDest(ROUTE_STUDIO, R.string.nav_studio, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    NavDest(ROUTE_VIDEO, R.string.nav_video, Icons.Filled.Movie, Icons.Outlined.Movie),
    NavDest(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun AuralisApp(
    viewModel: AuralisViewModel,
    onLightThemeChanged: (Boolean) -> Unit
) {
    val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
    val dynAccent by viewModel.dynamicAccentArgb.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val queueHistory by viewModel.queueHistoryTracks.collectAsStateWithLifecycle()
    val currentLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val showNowPlaying by viewModel.showNowPlaying.collectAsStateWithLifecycle()
    val activeVideo by viewModel.activeVideo.collectAsStateWithLifecycle()
    val showDrivingMode by viewModel.showDrivingMode.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()

    AuralisTheme(config = themeConfig, dynamicArtworkAccentArgb = dynAccent) {
        val ext = LocalAuralisExtended.current
        LaunchedEffect(ext.isLight) { onLightThemeChanged(ext.isLight) }

        val context = LocalContext.current
        val navController = rememberNavController()
        val backEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backEntry?.destination?.route ?: ROUTE_LIBRARY
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(Unit) {
            viewModel.messages.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        // Runtime permissions (Android 13+ READ_MEDIA_AUDIO & POST_NOTIFICATIONS)
        val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.refreshLibrary(showToast = true)
            else viewModel.emitMessage("Permission declined — you can still pick music folders anytime.")
        }
        val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

        // Ask notification permission once softly when user starts playing on API 33+
        var askedNotif by remember { mutableStateOf(false) }
        LaunchedEffect(playback.isPlaying) {
            if (playback.isPlaying && !askedNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askedNotif = true
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Zero-permission SAF & Photo Picker launchers
        val audioFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) viewModel.onAudioFolderPicked(uri)
        }
        val audioFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            viewModel.onAudioFilesPicked(uris)
        }
        val videoPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
            viewModel.onVideosPicked(uris)
        }
        val videoFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            viewModel.onVideosPicked(uris)
        }
        val videoFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) viewModel.onVideoFolderPicked(uri)
        }

        val requestScanMusic = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasAudioPermission()) {
                audioPermLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                audioFolderLauncher.launch(null)
            } else {
                viewModel.refreshLibrary(showToast = true)
            }
        }

        // Shared sheet/dialog states
        var showQueueSheet by remember { mutableStateOf(false) }
        var showSleepSheet by remember { mutableStateOf(false) }
        var showSaveQueueDialog by remember { mutableStateOf(false) }
        var optionsTrack by remember { mutableStateOf<AudioTrack?>(null) }
        var infoTrack by remember { mutableStateOf<AudioTrack?>(null) }
        var editMetaTrack by remember { mutableStateOf<AudioTrack?>(null) }
        var editLyricsTrack by remember { mutableStateOf<AudioTrack?>(null) }
        var trimTrack by remember { mutableStateOf<AudioTrack?>(null) }
        var addToPlaylistIds by remember { mutableStateOf<List<String>?>(null) }

        fun navigateTab(route: String) {
            if (currentRoute == route) return
            navController.navigate(route) {
                popUpTo(navController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ext.backgroundBrush)
        ) {
            val isWide = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(
                        containerColor = ext.surfaceElevated.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(0.2f))
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = stringResource(dest.labelRes)) },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = ext.mutedText,
                                    unselectedTextColor = ext.mutedText
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (playback.currentTrack != null) {
                                MiniPlayer(
                                    playback = playback,
                                    onOpenNowPlaying = { viewModel.openNowPlaying(true) },
                                    onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                                    onSkipNext = { viewModel.playback.skipNext() },
                                    onSkipPrevious = { viewModel.playback.skipPrevious() },
                                    onOpenQueue = { showQueueSheet = true },
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .let { if (isWide) it.navigationBarsPadding() else it }
                                )
                            }
                            if (!isWide) {
                                if (themeConfig.navLayoutStyle == NavLayoutStyle.FLOATING_PILL) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .navigationBarsPadding()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val pillShape = RoundedCornerShape(28.dp)
                                        Surface(
                                            shape = pillShape,
                                            color = ext.surfaceElevated.copy(alpha = 0.96f),
                                            shadowElevation = 10.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(pillShape)
                                                .border(1.dp, ext.border.copy(alpha = 0.7f), pillShape)
                                        ) {
                                            NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                                                topDestinations.forEach { dest ->
                                                    val selected = currentRoute == dest.route
                                                    NavigationBarItem(
                                                        selected = selected,
                                                        onClick = { navigateTab(dest.route) },
                                                        icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = stringResource(dest.labelRes)) },
                                                        label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                                        colors = NavigationBarItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                                            unselectedIconColor = ext.mutedText,
                                                            unselectedTextColor = ext.mutedText
                                                        ),
                                                        modifier = Modifier.testTag("nav_${dest.route}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    NavigationBar(
                                        containerColor = ext.surfaceElevated.copy(alpha = 0.96f),
                                        tonalElevation = 0.dp
                                    ) {
                                        topDestinations.forEach { dest ->
                                            val selected = currentRoute == dest.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { navigateTab(dest.route) },
                                                icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = stringResource(dest.labelRes)) },
                                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = ext.mutedText,
                                                    unselectedTextColor = ext.mutedText
                                                ),
                                                modifier = Modifier.testTag("nav_${dest.route}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_LIBRARY,
                            modifier = Modifier.fillMaxSize().widthIn(max = 920.dp)
                        ) {
                            composable(ROUTE_LIBRARY) {
                                LibraryScreen(
                                    viewModel = viewModel,
                                    onRequestScanMusic = requestScanMusic,
                                    onPickAudioFolder = { audioFolderLauncher.launch(null) },
                                    onPickAudioFiles = { audioFilesLauncher.launch(arrayOf("audio/*")) },
                                    onOpenStudio = { navigateTab(ROUTE_STUDIO) },
                                    onTrackMore = { optionsTrack = it },
                                    onAddMultipleToPlaylist = { addToPlaylistIds = it },
                                    onOpenNowPlaying = { viewModel.openNowPlaying(true) },
                                    contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                                )
                            }
                            composable(ROUTE_STUDIO) {
                                AudioStudioScreen(
                                    viewModel = viewModel,
                                    contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                                )
                            }
                            composable(ROUTE_VIDEO) {
                                VideoScreen(
                                    viewModel = viewModel,
                                    onPickVideosPhotoPicker = {
                                        videoPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    onBrowseVideoFiles = { videoFilesLauncher.launch(arrayOf("video/*", "*/*")) },
                                    onPickVideoFolder = { videoFolderLauncher.launch(null) },
                                    contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onPickAudioFolder = { audioFolderLauncher.launch(null) },
                                    onOpenNowPlaying = { viewModel.openNowPlaying(true) },
                                    contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
                                )
                            }
                        }
                    }
                }
            }

            // Full-screen Now Playing overlay
            AnimatedVisibility(
                visible = showNowPlaying && activeVideo == null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                NowPlayingScreen(
                    viewModel = viewModel,
                    onDismiss = { viewModel.openNowPlaying(false) },
                    onOpenEqualizer = { navigateTab(ROUTE_STUDIO) },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenSleepTimer = { showSleepSheet = true },
                    onEditLyrics = { editLyricsTrack = playback.currentTrack },
                    onOpenTrackMore = { optionsTrack = playback.currentTrack }
                )
            }

            // Full-screen Driving Mode overlay
            if (showDrivingMode) {
                BackHandler { viewModel.setDrivingMode(false) }
                DrivingModeOverlay(
                    playback = playback,
                    onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                    onPrevious = { viewModel.playback.skipPrevious() },
                    onNext = { viewModel.playback.skipNext() },
                    onToggleFavorite = { playback.currentTrack?.let { viewModel.toggleFavorite(it.id) } },
                    onDismiss = { viewModel.setDrivingMode(false) }
                )
            }

            // Full-screen Video Player overlay
            activeVideo?.let { video ->
                VideoPlayerOverlay(
                    video = video,
                    isInPipMode = isInPipMode,
                    onSaveProgress = { pos, dur, subUri, offset ->
                        viewModel.saveVideoProgress(video.id, pos, dur, subUri, offset)
                    },
                    onBackgroundAudioHandoff = { pos ->
                        viewModel.handoffVideoToBackgroundAudio(video, pos)
                    },
                    onClose = { viewModel.closeVideo() }
                )
            }
        }

        // Bottom sheets & utility dialogs
        if (showQueueSheet) {
            QueueSheet(
                playback = playback,
                historyTracks = queueHistory,
                onJumpTo = { viewModel.playback.jumpToQueueIndex(it) },
                onMove = { from, to -> viewModel.playback.moveQueueItem(from, to) },
                onRemove = { viewModel.playback.removeFromQueue(it) },
                onClear = { viewModel.playback.clearQueue() },
                onSaveQueueAsPlaylist = { showSaveQueueDialog = true },
                onPlayHistoryTrack = { t -> viewModel.playback.playQueue(listOf(t), 0); showQueueSheet = false },
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showSaveQueueDialog) {
            var qName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showSaveQueueDialog = false },
                containerColor = ext.surfaceElevated,
                title = { Text("Save Queue as Playlist") },
                text = { OutlinedTextField(value = qName, onValueChange = { qName = it }, label = { Text("Playlist Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                dismissButton = { TextButton(onClick = { showSaveQueueDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
                confirmButton = {
                    Button(enabled = qName.isNotBlank(), onClick = { viewModel.saveQueueAsPlaylist(qName); showSaveQueueDialog = false }) { Text(stringResource(R.string.action_save)) }
                }
            )
        }

        if (showSleepSheet) {
            SleepTimerSheet(
                state = sleepTimer,
                defaultFadeSec = settings.defaultSleepFadeSec,
                onStartMinutes = { m, f ->
                    viewModel.playback.sleepTimer.startDuration(m, f)
                    viewModel.updateSettings { it.copy(defaultSleepFadeSec = f) }
                    viewModel.emitMessage("Sleep timer set for $m min")
                },
                onStartEndOfTrack = { f ->
                    viewModel.playback.sleepTimer.startEndOfTrack(f)
                    viewModel.emitMessage("Playback will stop after current song")
                },
                onStartEndOfPlaylist = { f ->
                    viewModel.playback.sleepTimer.startEndOfPlaylist(f)
                    viewModel.emitMessage("Playback will stop after queue ends")
                },
                onExtend = { m -> viewModel.playback.sleepTimer.extend(m) },
                onCancel = { viewModel.playback.sleepTimer.cancel(); viewModel.emitMessage("Sleep timer cancelled") },
                onDismiss = { showSleepSheet = false }
            )
        }

        optionsTrack?.let { t ->
            TrackOptionsSheet(
                track = t,
                onPlayNext = { viewModel.playback.playNext(listOf(t)); viewModel.emitMessage("Playing next: ${t.title}") },
                onAddToQueue = { viewModel.playback.addToQueue(listOf(t)); viewModel.emitMessage("Added to queue") },
                onAddToPlaylist = { addToPlaylistIds = listOf(t.id) },
                onToggleFavorite = { viewModel.toggleFavorite(t.id) },
                onToggleHidden = { viewModel.setHidden(t.id, !t.isHidden) },
                onShowInfo = { infoTrack = t },
                onEditMetadata = { editMetaTrack = t },
                onEditLyrics = { editLyricsTrack = t },
                onTrimAndRingtone = { trimTrack = t },
                onShare = { viewModel.shareTrack(context, t) },
                onDismiss = { optionsTrack = null }
            )
        }

        infoTrack?.let { t -> AudioInfoDialog(track = t, onDismiss = { infoTrack = null }) }

        editMetaTrack?.let { t ->
            MetadataEditorDialog(
                track = t,
                onSave = { title, artist, album, genre, year, art ->
                    viewModel.updateTrackMetadata(t.id, title, artist, album, genre, year, art)
                },
                onDismiss = { editMetaTrack = null }
            )
        }

        editLyricsTrack?.let { t ->
            val initial = if (currentLyrics?.trackId == t.id) currentLyrics?.rawText ?: "" else ""
            LyricsEditorDialog(
                trackTitle = t.title,
                initialRaw = initial,
                currentPositionMs = if (playback.currentTrack?.id == t.id) playback.positionMs else 0L,
                onSave = { raw -> viewModel.saveLyrics(t.id, raw) },
                onDismiss = { editLyricsTrack = null }
            )
        }

        trimTrack?.let { t ->
            AudioTrimmerDialog(
                track = t,
                onTrimCompleted = { viewModel.refreshLibrary(showToast = false) },
                onMessage = { viewModel.emitMessage(it) },
                onDismiss = { trimTrack = null }
            )
        }

        addToPlaylistIds?.let { ids ->
            AddToPlaylistDialog(
                playlists = userPlaylists,
                onSelect = { pid -> viewModel.addTracksToPlaylist(pid, ids) },
                onCreateNew = { name, desc -> viewModel.createPlaylist(name, desc, ids) },
                onDismiss = { addToPlaylistIds = null }
            )
        }
    }
}
