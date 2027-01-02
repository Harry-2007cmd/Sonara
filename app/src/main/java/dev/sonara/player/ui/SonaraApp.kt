package dev.sonara.player.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.sonara.player.data.model.PlayerUiState
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.components.SongArtwork
import dev.sonara.player.ui.home.HomeScreen
import dev.sonara.player.ui.library.AddToPlaylistDialog
import dev.sonara.player.ui.library.LibraryScreen
import dev.sonara.player.ui.player.PlayerScreen
import dev.sonara.player.ui.playlists.PlaylistsScreen
import dev.sonara.player.ui.search.SearchScreen
import dev.sonara.player.ui.settings.AppearanceScreen
import dev.sonara.player.ui.settings.SettingsScreen
import dev.sonara.player.ui.theme.OliveSage

private sealed class RootRoute(val route: String, val label: String) {
    data object Home : RootRoute("home", "Home")
    data object Library : RootRoute("library", "Library")
    data object Playlists : RootRoute("playlists", "Playlists")
    data object Settings : RootRoute("settings", "Settings")
    data object Search : RootRoute("search", "Search")
    data object Appearance : RootRoute("appearance", "Appearance")
    data object NowPlaying : RootRoute("now_playing/{songId}", "Now Playing") {
        fun create(songId: Long? = null) = "now_playing/${songId ?: -1L}"
    }
}

private val bottomRoutes = listOf(RootRoute.Home, RootRoute.Library, RootRoute.Playlists, RootRoute.Settings)

/** True only while a wallpaper is drawn behind the app; screens drop opaque fills only then. */
val LocalWallpaperActive = staticCompositionLocalOf { false }

@Composable
fun SonaraApp(
    modifier: Modifier = Modifier,
    wallpaperActive: Boolean = false,
) {
    val navController = rememberNavController()
    val scaffoldBackground = if (wallpaperActive) Color.Transparent else MaterialTheme.colorScheme.background
    val viewModel: SonaraViewModel = hiltViewModel()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyrics.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var pendingHideSongs by remember { mutableStateOf<List<Song>?>(null) }
    var pendingDeleteSongs by remember { mutableStateOf<List<Song>?>(null) }

    LaunchedEffect(playerState.error) {
        val error = playerState.error
        if (!error.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(message = error, actionLabel = "Re-import")
            if (result == SnackbarResult.ActionPerformed) {
                navController.navigate(RootRoute.Settings.route) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val message = snackbarMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showChrome = currentRoute != RootRoute.NowPlaying.route
    val showBottomBar = showChrome && currentRoute != RootRoute.Appearance.route
    // Only Home carries the global "Sonara" header; every other screen draws its own title.
    val showHomeHeader = currentRoute == RootRoute.Home.route
    val needsStatusInset = showChrome && !showHomeHeader

    CompositionLocalProvider(LocalWallpaperActive provides wallpaperActive) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = scaffoldBackground,
        topBar = {
            if (showHomeHeader) {
                HomeHeader(
                    onSearch = { navController.navigate(RootRoute.Search.route) { launchSingleTop = true } },
                    background = scaffoldBackground,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.background(scaffoldBackground)) {
                    playerState.currentSong?.let { song ->
                        MiniPlayer(
                            state = playerState,
                            song = song,
                            onOpen = { navController.navigate(RootRoute.NowPlaying.create(song.id)) { launchSingleTop = true } },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::skipNext,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = scaffoldBackground,
                        tonalElevation = 0.dp,
                    ) {
                        bottomRoutes.forEach { route ->
                            val selected = currentRoute == route.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(route.icon(), contentDescription = route.label) },
                                label = { Text(route.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { inner ->
        NavHost(
            navController = navController,
            startDestination = RootRoute.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .then(if (needsStatusInset) Modifier.statusBarsPadding() else Modifier),
            enterTransition = {
                fadeIn(tween(200)) + slideInVertically(tween(200), initialOffsetY = { it / 28 })
            },
            exitTransition = {
                fadeOut(tween(150)) + slideOutVertically(tween(150), targetOffsetY = { -it / 40 })
            },
            popEnterTransition = {
                fadeIn(tween(200)) + slideInVertically(tween(200), initialOffsetY = { -it / 40 })
            },
            popExitTransition = {
                fadeOut(tween(150)) + slideOutVertically(tween(150), targetOffsetY = { it / 28 })
            },
        ) {
            composable(RootRoute.Home.route) {
                HomeScreen(
                    onShuffleAll = viewModel::shuffleAll,
                    onPlaySong = { songs, index -> viewModel.playSongs(songs, index) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { pendingPlaylistSong = it },
                    onHideSongs = { pendingHideSongs = it },
                    onDeleteSongs = { pendingDeleteSongs = it },
                    onImportMusic = {
                        navController.navigate(RootRoute.Settings.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onPlayStyle = viewModel::playStyle,
                    onAddStyleToQueue = viewModel::addStyleToQueue,
                    queueSongIds = playerState.manualQueue.map { it.id }.toSet(),
                )
            }
            composable(RootRoute.Library.route) {
                LibraryScreen(
                    playlists = playlists,
                    onPlaySong = { songs, index -> viewModel.playSongs(songs, index) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onCreatePlaylist = { name, ids -> viewModel.createPlaylist(name, ids) },
                    onAddToPlaylist = { playlistId, ids -> viewModel.addSongsToPlaylist(playlistId, ids) },
                    onHideSongs = { pendingHideSongs = it },
                    onDeleteSongs = { pendingDeleteSongs = it },
                    onImportMusic = {
                        navController.navigate(RootRoute.Settings.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(RootRoute.Playlists.route) {
                PlaylistsScreen(
                    queueSongs = playerState.manualQueue,
                    onPlaySong = { songs, index -> viewModel.playSongs(songs, index) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { playlistId, ids -> viewModel.addSongsToPlaylist(playlistId, ids) },
                    onHideSongs = { pendingHideSongs = it },
                    onDeleteSongs = { pendingDeleteSongs = it },
                )
            }
            composable(RootRoute.Settings.route) {
                SettingsScreen(
                    onMessage = viewModel::showMessage,
                    onOpenAppearance = {
                        navController.navigate(RootRoute.Appearance.route) { launchSingleTop = true }
                    },
                )
            }
            composable(RootRoute.Appearance.route) {
                AppearanceScreen(
                    onBack = { navController.popBackStack() },
                    onMessage = viewModel::showMessage,
                )
            }
            composable(RootRoute.Search.route) {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onPlaySong = { songs, index -> viewModel.playSongs(songs, index) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { pendingPlaylistSong = it },
                    onHideSongs = { pendingHideSongs = it },
                    onDeleteSongs = { pendingDeleteSongs = it },
                )
            }
            composable(
                route = RootRoute.NowPlaying.route,
                arguments = listOf(navArgument("songId") { type = NavType.LongType; defaultValue = -1L }),
            ) {
                PlayerScreen(
                    state = playerState,
                    lyricsState = lyricsState,
                    onBack = { navController.popBackStack() },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = { viewModel.setShuffle(!playerState.shuffle) },
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onHideSongs = { pendingHideSongs = it },
                    onDeleteSongs = { pendingDeleteSongs = it },
                )
            }
        }
    }
    }

    pendingPlaylistSong?.let { song ->
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { pendingPlaylistSong = null },
            onCreate = { name ->
                viewModel.createPlaylist(name, listOf(song.id))
                pendingPlaylistSong = null
            },
            onSelect = { playlistId ->
                viewModel.addSongsToPlaylist(playlistId, listOf(song.id))
                pendingPlaylistSong = null
            },
        )
    }

    pendingHideSongs?.let { songs ->
        ConfirmDialog(
            title = "Hide from library?",
            body = {
                Text(
                    if (songs.size == 1) {
                        "\"${songs.first().title}\" will be hidden from your library, playlists, and queue. You can restore it in Settings > Hidden songs."
                    } else {
                        "${songs.size} songs will be hidden from your library, playlists, and queue. You can restore them in Settings > Hidden songs."
                    },
                )
            },
            confirmLabel = "Hide",
            onConfirm = {
                viewModel.hideSongs(songs)
                pendingHideSongs = null
            },
            onDismiss = { pendingHideSongs = null },
        )
    }

    pendingDeleteSongs?.let { songs ->
        ConfirmDialog(
            title = "Delete permanently?",
            body = {
                Text(
                    if (songs.size == 1) {
                        "\"${songs.first().title}\" will be deleted from this device. This cannot be undone."
                    } else {
                        "${songs.size} songs will be deleted from this device. This cannot be undone."
                    },
                )
            },
            confirmLabel = "Delete permanently",
            onConfirm = {
                viewModel.deleteSongsPermanently(songs)
                pendingDeleteSongs = null
            },
            onDismiss = { pendingDeleteSongs = null },
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: @Composable () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = body,
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun HomeHeader(
    onSearch: () -> Unit,
    background: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Sonara", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.width(8.dp))
        OfflinePill()
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch) {
            Icon(Icons.Default.Search, contentDescription = "Search")
        }
    }
}

@Composable
private fun OfflinePill() {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(OliveSage),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "Offline",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MiniPlayer(
    state: PlayerUiState,
    song: Song,
    onOpen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val duration = (state.durationMs.takeIf { it > 0 } ?: song.durationMs).coerceAtLeast(1L)
    val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.clickable(onClick = onOpen)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongArtwork(artPath = song.artPath, size = 36)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(song.title) }
                        if (song.artist.isNotBlank()) append("  ·  ${song.artist}")
                    },
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next")
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
            )
        }
    }
}

private fun RootRoute.icon() = when (this) {
    RootRoute.Home -> Icons.Default.Home
    RootRoute.Library -> Icons.Default.LibraryMusic
    RootRoute.Playlists -> Icons.AutoMirrored.Filled.PlaylistPlay
    RootRoute.Settings -> Icons.Default.Settings
    RootRoute.Search -> Icons.Default.Search
    RootRoute.Appearance -> Icons.Default.Palette
    RootRoute.NowPlaying -> Icons.Default.PlayArrow
}
