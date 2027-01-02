package dev.sonara.player.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.sonara.player.data.model.PlayerUiState
import dev.sonara.player.data.model.Song
import dev.sonara.player.ui.LyricsUiState
import dev.sonara.player.ui.components.ArtworkImage
import dev.sonara.player.ui.components.SongArtwork
import dev.sonara.player.ui.components.formatDuration

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
) {
    val song = state.currentSong
    val colors = MaterialTheme.colorScheme
    var showPanel by remember { mutableStateOf(false) }
    var sliderPosition by remember(song?.id) { mutableFloatStateOf(0f) }
    var sliderActive by remember { mutableStateOf(false) }
    val duration = (state.durationMs.takeIf { it > 0 } ?: song?.durationMs ?: 0L).coerceAtLeast(1L)
    val progress = if (sliderActive) sliderPosition else (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onVerticalDrag = { _, amount -> drag += amount },
                    onDragEnd = {
                        if (drag < -72f) showPanel = true
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Now playing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            val artShape = RoundedCornerShape(16.dp)
            ArtworkImage(
                artPath = song?.artPath,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
                shape = artShape,
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = song?.title ?: "Nothing playing",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOfNotNull(song?.artist, song?.album)
                    .filter { it.isNotBlank() }
                    .joinToString(" \u00B7 ")
                    .ifBlank { "Pick a song from your library" },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(20.dp))
            Slider(
                value = progress,
                onValueChange = {
                    sliderActive = true
                    sliderPosition = it
                },
                onValueChangeFinished = {
                    sliderActive = false
                    onSeekTo((sliderPosition * duration.toFloat()).toLong())
                },
                enabled = song != null,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.outlineVariant,
                ),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration((progress * duration.toFloat()).toLong()), style = timeStyle, color = colors.onSurfaceVariant)
                Text(formatDuration(duration), style = timeStyle, color = colors.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onPrevious, enabled = song != null) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp))
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    enabled = song != null,
                    modifier = Modifier.size(72.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(32.dp),
                    )
                }
                IconButton(onClick = onNext, enabled = song != null) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    val icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                    Icon(
                        icon,
                        contentDescription = when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat one"
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            else -> "Repeat off"
                        },
                        tint = if (state.repeatMode != 0) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }

            state.error?.let { error ->
                Spacer(Modifier.height(12.dp))
                Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(16.dp))
        }

        // Quiet handle: swipe up or tap to open lyrics (and the explicit queue when it exists).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showPanel = true }
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.outlineVariant),
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Swipe up for lyrics",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Open lyrics",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    if (showPanel) {
        NowPlayingPanel(
            state = state,
            lyricsState = lyricsState,
            onDismiss = { showPanel = false },
            onMove = onMoveQueueItem,
            onRemove = onRemoveFromQueue,
            onHideSongs = onHideSongs,
            onDeleteSongs = onDeleteSongs,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingPanel(
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    onDismiss: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val lyrics = lyricsState.lyrics
    val activeIndex = if (lyrics?.synced == true) lyrics.activeIndex(state.positionMs) else -1

    LaunchedEffect(activeIndex, lyricsState.songId) {
        if (activeIndex >= 0) {
            // Header item occupies index 0.
            listState.animateScrollToItem(activeIndex + 1)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "lyrics-header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Lyrics", style = MaterialTheme.typography.titleLarge)
                    Text(
                        state.currentSong?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }

            when {
                lyricsState.loading -> item(key = "lyrics-loading") {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Loading lyrics\u2026", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }

                lyrics == null -> item(key = "lyrics-empty") {
                    Text(
                        "Lyrics not available",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Add a matching .lrc file next to the song or embed lyrics in its tags. Everything is read offline from this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                else -> itemsIndexed(
                    items = lyrics.lines,
                    key = { index, _ -> "lyric-${lyricsState.songId}-$index" },
                ) { index, line ->
                    val active = index == activeIndex
                    val sung = lyrics.synced && activeIndex >= 0 && index < activeIndex
                    Text(
                        text = line.text,
                        style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            active -> colors.primary
                            sung -> colors.onSurfaceVariant.copy(alpha = 0.65f)
                            else -> colors.onSurface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    )
                }
            }

            if (state.manualQueue.isNotEmpty()) {
                item(key = "queue-header") {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        HorizontalDivider(color = colors.outlineVariant)
                        Spacer(Modifier.height(14.dp))
                        Text("Up next", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "${state.manualQueue.size} ${if (state.manualQueue.size == 1) "song" else "songs"} in queue",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                itemsIndexed(
                    items = state.manualQueue,
                    key = { _, song -> "queue-${song.id}" },
                ) { index, song ->
                    QueueRow(
                        song = song,
                        index = index,
                        lastIndex = state.manualQueue.lastIndex,
                        onMove = onMove,
                        onRemove = onRemove,
                        onHideSongs = onHideSongs,
                        onDeleteSongs = onDeleteSongs,
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    song: Song,
    index: Int,
    lastIndex: Int,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onHideSongs: (List<Song>) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongArtwork(artPath = song.artPath, size = 40)
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    fontWeight = FontWeight.Medium,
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
            IconButton(
                onClick = { onMove(index, index - 1) },
                enabled = index > 0,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
            }
            IconButton(
                onClick = { onMove(index, index + 1) },
                enabled = index < lastIndex,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
            }
            IconButton(
                onClick = { onRemove(index) },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Remove from queue")
            }
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Song actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Hide from library") },
                        onClick = { menuOpen = false; onHideSongs(listOf(song)) },
                        leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete permanently") },
                        onClick = { menuOpen = false; onDeleteSongs(listOf(song)) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    )
                }
            }
        }
    }
}
