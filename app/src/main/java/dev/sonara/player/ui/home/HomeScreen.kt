package dev.sonara.player.ui.home

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.components.ArtworkImage
import dev.sonara.player.ui.components.EmptyState
import dev.sonara.player.ui.components.PaperCard
import dev.sonara.player.ui.components.SectionHeader
import dev.sonara.player.ui.components.SongRow

@Composable
fun HomeScreen(
    onShuffleAll: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    onImportMusic: () -> Unit,
    onPlayStyle: (String) -> Unit,
    onAddStyleToQueue: (String) -> Unit,
    queueSongIds: Set<Long> = emptySet(),
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recentSongs.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                Text("Good to hear you.", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (songCount > 0) "$songCount songs in your offline library, ready to play." else "Your offline library, ready to play.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onShuffleAll,
                    enabled = songCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Shuffle all", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Made for you", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "On-device picks. Nothing leaves your phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (recommendations.styles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recommendations.styles, key = { "style-$it" }) { style ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onPlayStyle(style) },
                                    label = { Text("Because you like $style") },
                                    leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        iconColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    } else {
                        Text(
                            "Play a few songs and Sonara will learn your taste, right here on your phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        recommendationSection(
            title = "Recommended for you",
            songs = recommendations.forYou,
            onAddAll = { onAddToQueue(recommendations.forYou) },
            onPlaySong = onPlaySong,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onHideSongs = onHideSongs,
            onDeleteSongs = onDeleteSongs,
            keyPrefix = "rec",
        )

        recommendations.becauseYouPlayed?.let { section ->
            item {
                Spacer(Modifier.height(14.dp))
                SectionHeader(
                    title = "Because you played ${section.seed.title}",
                    actionLabel = "Add all",
                    onAction = { onAddStyleToQueue(section.style) },
                )
                Text(
                    "More ${section.style.lowercase()} from your library.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            recommendationSection(
                title = null,
                songs = section.songs,
                onAddAll = { onAddToQueue(section.songs) },
                onPlaySong = onPlaySong,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onHideSongs = onHideSongs,
                onDeleteSongs = onDeleteSongs,
                keyPrefix = "because-${section.seed.id}",
            )
        }

        recommendationSection(
            title = "Next up",
            songs = recommendations.nextUp.filterNot { it.id in queueSongIds },
            onAddAll = { onAddToQueue(recommendations.nextUp.filterNot { it.id in queueSongIds }) },
            onPlaySong = onPlaySong,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onHideSongs = onHideSongs,
            onDeleteSongs = onDeleteSongs,
            keyPrefix = "next",
        )

        item {
            Spacer(Modifier.height(14.dp))
            SectionHeader(title = "Recently played")
        }

        if (recent.isEmpty()) {
            item {
                if (songCount == 0) {
                    EmptyState(
                        title = "No music yet",
                        body = "Import a folder to build your offline library. Sonara indexes files in place and never uploads anything.",
                        actionLabel = "Import music folder",
                        onAction = onImportMusic,
                    )
                } else {
                    Text(
                        "Play a song and it will show up here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        } else {
            item {
                val shown = recent.take(12)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp),
                ) {
                    itemsIndexed(shown, key = { _, song -> "recent-${song.id}" }) { index, song ->
                        RecentTile(song = song, onClick = { onPlaySong(shown, index) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTile(song: Song, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ArtworkImage(
            artPath = song.artPath,
            modifier = Modifier.size(108.dp),
            shape = shape,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            song.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun LazyListScope.recommendationSection(
    title: String?,
    songs: List<Song>,
    onAddAll: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    keyPrefix: String,
) {
    if (songs.isEmpty()) return
    if (title != null) {
        item {
            SectionHeader(
                title = title,
                modifier = Modifier.padding(top = 6.dp),
                actionLabel = "Add all",
                onAction = onAddAll,
            )
        }
    }
    itemsIndexed(songs.take(4), key = { _, song -> "$keyPrefix-${song.id}" }) { index, song ->
        SongRow(
            song = song,
            onClick = { onPlaySong(songs, index) },
            onPlayNext = { onPlayNext(listOf(song)) },
            onAddToQueue = { onAddToQueue(listOf(song)) },
            onAddToPlaylist = { onAddToPlaylist(song) },
            onHide = { onHideSongs(listOf(song)) },
            onDelete = { onDeleteSongs(listOf(song)) },
        )
    }
}
