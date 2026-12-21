package dev.sonara.player.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.data.model.GroupItem
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.components.EmptyState
import dev.sonara.player.ui.components.GroupCard
import dev.sonara.player.ui.components.SongRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    playlists: List<PlaylistInfo>,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onAddToPlaylist: (Long, List<Long>) -> Unit,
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
            viewModel = viewModel,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search songs, artists, albums") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
        )

        ScrollableTabRow(selectedTabIndex = selectedTab.ordinal, edgePadding = 16.dp) {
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedTab == LibraryTab.SONGS) {
                if (songs.isEmpty()) {
                    item {
                        EmptyState(
                            title = if (query.isBlank()) "Your library is empty" else "No matches",
                            body = if (query.isBlank()) "Import a music folder from Settings to start building your offline library." else "Try a different search.",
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
                        )
                    }
                }
            } else {
                val groups = list.orEmpty()
                if (groups.isEmpty()) {
                    item {
                        EmptyState(
                            title = "Nothing here yet",
                            body = "Import and scan music to see ${selectedTab.label.lowercase()}.",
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
            item { Spacer(Modifier.height(80.dp)) }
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
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun SelectionBar(
    count: Int,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text("$count selected", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onPlayNext, enabled = count > 0) { Text("Play next") }
            TextButton(onClick = onAddToQueue, enabled = count > 0) { Text("Add to queue") }
            TextButton(onClick = onAddToPlaylist, enabled = count > 0) { Text("Add to playlist") }
            TextButton(onClick = onClear) { Text("Clear") }
        }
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
    viewModel: LibraryViewModel,
) {
    val songsFlow = remember(tab, key) { viewModel.songsFor(tab, key) }
    val songs by songsFlow.collectAsStateWithLifecycle()
    var pendingPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> "${key}-${song.id}" }) { index, song ->
                SongRow(
                    song = song,
                    onClick = { onPlaySong(songs, index) },
                    onPlayNext = { onPlayNext(listOf(song)) },
                    onAddToQueue = { onAddToQueue(listOf(song)) },
                    onAddToPlaylist = { pendingPlaylistSongs = listOf(song) },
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
        title = { Text("Add to playlist") },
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
                    Text("No playlists yet. Create one above.", style = MaterialTheme.typography.bodySmall)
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
