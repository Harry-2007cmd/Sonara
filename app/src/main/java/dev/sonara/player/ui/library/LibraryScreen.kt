package dev.sonara.player.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.data.model.GroupItem
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.LocalWallpaperActive
import dev.sonara.player.ui.components.EmptyState
import dev.sonara.player.ui.components.GroupCard
import dev.sonara.player.ui.components.SongRow
import dev.sonara.player.ui.components.SonaraSearchField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    playlists: List<PlaylistInfo>,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onAddToPlaylist: (Long, List<Long>) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onImportMusic: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val styles by viewModel.styles.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()

    var selectedGroup by remember { mutableStateOf<Pair<LibraryTab, GroupItem>?>(null) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var pendingPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    val group = selectedGroup
    if (group != null) {
        GroupDetailScreen(
            title = group.second.displayName,
            tab = group.first,
            key = group.second.key,
            playlists = playlists,
            onBack = { selectedGroup = null },
            onPlaySong = onPlaySong,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onCreatePlaylist = onCreatePlaylist,
            onAddToPlaylist = onAddToPlaylist,
            onHideSongs = onHideSongs,
            onDeleteSongs = onDeleteSongs,
            viewModel = viewModel,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SonaraSearchField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            placeholder = "Search",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            onClear = { viewModel.query.value = "" },
        )

        ScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            edgePadding = 20.dp,
            containerColor = Color.Transparent,
        ) {
            LibraryTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { viewModel.selectedTab.value = tab },
                    text = { Text(tab.label) },
                )
            }
        }

        if (selectedTab == LibraryTab.SONGS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortChip("Title", sort == SongSort.TITLE) { viewModel.sort.value = SongSort.TITLE }
                SortChip("Artist", sort == SongSort.ARTIST) { viewModel.sort.value = SongSort.ARTIST }
                SortChip("Recently added", sort == SongSort.RECENTLY_ADDED) { viewModel.sort.value = SongSort.RECENTLY_ADDED }
            }
        }

        if (selectionMode) {
            val selectedSongs = songs.filter { it.id in selectedIds }
            SelectionBar(
                count = selectedSongs.size,
                onPlayNext = { onPlayNext(selectedSongs); exitSelection() },
                onAddToQueue = { onAddToQueue(selectedSongs); exitSelection() },
                onAddToPlaylist = { pendingPlaylistSongs = selectedSongs },
                onHide = { onHideSongs(selectedSongs); exitSelection() },
                onDelete = { onDeleteSongs(selectedSongs); exitSelection() },
                onClear = { exitSelection() },
            )
        }

        val list = when (selectedTab) {
            LibraryTab.SONGS -> null
            LibraryTab.ARTISTS -> artists
            LibraryTab.ALBUMS -> albums
            LibraryTab.GENRES -> styles
            LibraryTab.FOLDERS -> folders
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (selectedTab == LibraryTab.SONGS) 4.dp else 8.dp),
        ) {
            if (selectedTab == LibraryTab.SONGS) {
                if (songs.isEmpty()) {
                    item {
                        EmptyState(
                            title = if (query.isBlank()) "Your library is empty" else "No matches",
                            body = if (query.isBlank()) "Import a music folder from Settings to start building your offline library" else "Try a different search",
                            actionLabel = if (query.isBlank()) "Import music folder" else null,
                            onAction = if (query.isBlank()) onImportMusic else null,
                        )
                    }
                } else {
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        val selected = song.id in selectedIds
                        SongRow(
                            song = song,
                            selected = selected,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (selected) selectedIds - song.id else selectedIds + song.id
                                    if (selectedIds.isEmpty()) selectionMode = false
                                } else {
                                    onPlaySong(songs, index)
                                }
                            },
                            onLongClick = {
                                selectionMode = true
                                selectedIds = selectedIds + song.id
                            },
                            onPlayNext = { onPlayNext(listOf(song)) },
                            onAddToQueue = { onAddToQueue(listOf(song)) },
                            onAddToPlaylist = { pendingPlaylistSongs = listOf(song) },
                            onHide = { onHideSongs(listOf(song)) },
                            onDelete = { onDeleteSongs(listOf(song)) },
                        )
                    }
                }
            } else {
                val groups = list.orEmpty()
                if (groups.isEmpty()) {
                    item {
                        EmptyState(
                            title = "Nothing here yet",
                            body = "Import and scan music to see ${selectedTab.label.lowercase()}",
                            actionLabel = "Import music folder",
                            onAction = onImportMusic,
                        )
                    }
                } else {
                    items(groups, key = { it.key }) { item ->
                        GroupCard(item = item, onClick = { selectedGroup = selectedTab to item })
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (pendingPlaylistSongs.isNotEmpty()) {
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { pendingPlaylistSongs = emptyList() },
            onCreate = { name ->
                onCreatePlaylist(name, pendingPlaylistSongs.map { it.id })
                pendingPlaylistSongs = emptyList()
                exitSelection()
            },
            onSelect = { playlistId ->
                onAddToPlaylist(playlistId, pendingPlaylistSongs.map { it.id })
                pendingPlaylistSongs = emptyList()
                exitSelection()
            },
        )
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

/** Contextual action bar shown while songs are multi-selected. */
@Composable
private fun SelectionBar(
    count: Int,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
        ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$count ${if (count == 1) "song" else "songs"} selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = "Clear selection")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SelectionAction(Icons.Default.PlayArrow, "Play next", count > 0, onPlayNext)
                SelectionAction(Icons.AutoMirrored.Filled.QueueMusic, "Add to queue", count > 0, onAddToQueue)
                SelectionAction(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to playlist", count > 0, onAddToPlaylist)
                SelectionAction(Icons.Default.VisibilityOff, "Hide", count > 0, onHide)
                SelectionAction(Icons.Default.Delete, "Delete", count > 0, onDelete)
            }
        }
    }
}

@Composable
private fun SelectionAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.4f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupDetailScreen(
    title: String,
    tab: LibraryTab,
    key: String,
    playlists: List<PlaylistInfo>,
    onBack: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onAddToPlaylist: (Long, List<Long>) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    viewModel: LibraryViewModel,
) {
    val songsFlow = remember(tab, key) { viewModel.songsFor(tab, key) }
    val songs by songsFlow.collectAsStateWithLifecycle()
    var pendingPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    val chrome = if (LocalWallpaperActive.current) Color.Transparent else MaterialTheme.colorScheme.background
    Scaffold(
        containerColor = chrome,
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = chrome),
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> "${key}-${song.id}" }) { index, song ->
                SongRow(
                    song = song,
                    onClick = { onPlaySong(songs, index) },
                    onPlayNext = { onPlayNext(listOf(song)) },
                    onAddToQueue = { onAddToQueue(listOf(song)) },
                    onAddToPlaylist = { pendingPlaylistSongs = listOf(song) },
                    onHide = { onHideSongs(listOf(song)) },
                    onDelete = { onDeleteSongs(listOf(song)) },
                )
            }
        }
    }

    if (pendingPlaylistSongs.isNotEmpty()) {
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { pendingPlaylistSongs = emptyList() },
            onCreate = { name ->
                onCreatePlaylist(name, pendingPlaylistSongs.map { it.id })
                pendingPlaylistSongs = emptyList()
            },
            onSelect = { playlistId ->
                onAddToPlaylist(playlistId, pendingPlaylistSongs.map { it.id })
                pendingPlaylistSongs = emptyList()
            },
        )
    }
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistInfo>,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
    onSelect: (Long) -> Unit,
) {
    var newName by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                )
                playlists.forEach { playlist ->
                    TextButton(onClick = { onSelect(playlist.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${playlist.name} (${playlist.songCount})")
                    }
                }
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Create one above", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (newName.isNotBlank()) onCreate(newName) }, enabled = newName.isNotBlank()) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
