package dev.sonara.player.ui.search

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.components.EmptyState
import dev.sonara.player.ui.components.SongRow
import dev.sonara.player.ui.components.SonaraSearchField

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            SonaraSearchField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                placeholder = "Search your library",
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                onClear = { viewModel.query.value = "" },
            )
        }

        when {
            query.isBlank() -> EmptyState(
                title = "Search your music",
                body = "Find songs by title, artist, or album.",
            )
            results.isEmpty() -> EmptyState(
                title = "No results",
                body = "Nothing matched \"$query\".",
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item {
                    Text(
                        "${results.size} ${if (results.size == 1) "result" else "results"} for '${query.trim()}'",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                itemsIndexed(results, key = { _, song -> "search-${song.id}" }) { index, song ->
                    SongRow(
                        song = song,
                        onClick = { onPlaySong(results, index) },
                        onPlayNext = { onPlayNext(listOf(song)) },
                        onAddToQueue = { onAddToQueue(listOf(song)) },
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        onHide = { onHideSongs(listOf(song)) },
                        onDelete = { onDeleteSongs(listOf(song)) },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
