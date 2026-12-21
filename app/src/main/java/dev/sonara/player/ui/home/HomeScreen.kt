package dev.sonara.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.recommendation.OnDeviceRecommender
import dev.sonara.player.ui.components.EmptyState
import dev.sonara.player.ui.components.SongRow

@Composable
fun HomeScreen(
    onShuffleAll: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (List<Song>) -> Unit,
    onAddToQueue: (List<Song>) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                                ),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(99.dp),
                        ) {
                            Text(
                                "OFFLINE • PRIVATE",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text("Good to hear you", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Your local library, tuned for the moment.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = onShuffleAll,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                            ) {
                                Icon(Icons.Default.Shuffle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Shuffle all")
                            }
                            Text(
                                "$songCount songs",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                            Box(Modifier.padding(8.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column {
                            Text("Made for you", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("On-device picks. Nothing leaves your phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        iconColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        recommendationSection(
            title = "Recommended for you",
            songs = recommendations.forYou,
            onAddAll = { onAddToQueue(recommendations.forYou) },
            onPlaySong = onPlaySong,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            keyPrefix = "rec",
        )

        recommendations.becauseYouPlayed?.let { section ->
            item {
                Text(
                    "Because you played ${section.seed.title}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "More ${section.style.lowercase()} from your library.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onAddStyleToQueue(section.style) }) {
                    Text("Add all ${section.style} to queue")
                }
            }
            recommendationSection(
                title = null,
                songs = section.songs,
                onAddAll = { onAddToQueue(section.songs) },
                onPlaySong = onPlaySong,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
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
            keyPrefix = "next",
        )

        item {
            Text("Recently played", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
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
            itemsIndexed(recent, key = { _, song -> "recent-${song.id}" }) { index, song ->
                SongRow(
                    song = song,
                    onClick = { onPlaySong(recent, index) },
                    onPlayNext = { onPlayNext(listOf(song)) },
                    onAddToQueue = { onAddToQueue(listOf(song)) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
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
    keyPrefix: String,
) {
    if (songs.isEmpty()) return
    if (title != null) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onAddAll) { Text("Add all") }
            }
        }
    }
    itemsIndexed(songs.take(4), key = { _, song -> "$keyPrefix-${song.id}" }) { index, song ->
        SongRow(
            song = song,
            onClick = { onPlaySong(songs, index) },
            onPlayNext = { onPlayNext(listOf(song)) },
            onAddToQueue = { onAddToQueue(listOf(song)) },
            onAddToPlaylist = { onAddToPlaylist(song) },
        )
    }
}
