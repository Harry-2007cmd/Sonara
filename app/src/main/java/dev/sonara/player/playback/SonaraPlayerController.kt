package dev.sonara.player.playback

import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.data.model.PlayerUiState
import dev.sonara.player.data.model.QueueSnapshot
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.recommendation.RankingTrainer
import dev.sonara.player.data.repository.MusicRepository
import dev.sonara.player.util.QueueOps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@UnstableApi
class SonaraPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MusicRepository,
    private val trainer: RankingTrainer,
) : PlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerUiState())
    override val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var connectFuture: ListenableFuture<MediaController>? = null
    private var tickerJob: Job? = null
    private var persistJob: Job? = null
    private var queueSongs: List<Song> = emptyList()
    private var explicitIds: Set<Long> = emptySet()
    private var activeSongId: Long? = null

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            disconnect()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            controller?.let { mc ->
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    activeSongId?.let { logEvent(it, "complete", 1f) }
                }
                publish(mc)
                persistQueue(mc)
                currentSong()?.let { song -> logEvent(song.id, "play", 0f) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                activeSongId?.let { logEvent(it, "complete", 1f) }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            controller?.let { mc ->
                publish(mc)
                updateTicker(isPlaying)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            controller?.let { mc ->
                publish(mc)
                persistQueue(mc)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            controller?.let { mc ->
                publish(mc)
                persistQueue(mc)
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            reportCurrentUnplayable()
        }
    }

    override fun connect() {
        if (controller != null || connectFuture != null) return
        val future = MediaController.Builder(context, PlaybackService.sessionToken(context))
            .setListener(controllerListener)
            .buildAsync()
        connectFuture = future
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener(
            {
                try {
                    val mc = future.get()
                    connectFuture = null
                    controller = mc
                    mc.addListener(playerListener)
                    scope.launch {
                        restoreQueue(mc)
                        updateTicker(mc.isPlaying)
                    }
                } catch (t: Throwable) {
                    _state.update { it.copy(error = t.message ?: "Could not connect to the player") }
                    connectFuture = null
                }
            },
            executor,
        )
    }

    override fun disconnect() {
        tickerJob?.cancel()
        tickerJob = null
        val mc = controller
        controller = null
        mc?.removeListener(playerListener)
        mc?.release()
        connectFuture?.let { MediaController.releaseFuture(it) }
        connectFuture = null
        _state.value = PlayerUiState()
    }

    override fun onAppTaskRemoved() {
        val mc = controller
        if (mc != null) {
            // Save first while the queue/index/position are still intact.
            persistQueue(mc, immediate = true)
            // Stop the session player right away. This also makes the task-removal stop work even
            // if the service's onTaskRemoved callback is not delivered by an OEM skin; the service
            // cleanup releases the session and notification.
            mc.removeListener(playerListener)
            mc.pause()
            mc.stop()
            mc.clearMediaItems()
        }
        disconnect()
    }

    override fun playSongs(songs: List<Song>, startIndex: Int) {
        val mc = controller ?: return
        val playable = songs.filter { it.isPlayable && !it.isHidden }
        if (playable.isEmpty()) return
        val index = startIndex.coerceIn(0, playable.lastIndex)
        queueSongs = playable
        explicitIds = emptySet()
        mc.setMediaItems(playable.map(::toMediaItem), index, 0L)
        mc.prepare()
        mc.play()
        publish(mc)
        persistQueue(mc)
    }

    override fun shufflePlay(songs: List<Song>) {
        val mc = controller ?: return
        val playable = songs.filter { it.isPlayable && !it.isHidden }
        if (playable.isEmpty()) return
        queueSongs = playable
        explicitIds = emptySet()
        mc.setMediaItems(playable.map(::toMediaItem), 0, 0L)
        mc.repeatMode = Player.REPEAT_MODE_OFF
        mc.shuffleModeEnabled = true
        mc.prepare()
        mc.play()
        publish(mc)
        persistQueue(mc)
    }

    override fun addToQueue(songs: List<Song>) {
        val mc = controller ?: return
        val playable = songs.filter { it.isPlayable && !it.isHidden }
        // The queue holds each song once; adding a duplicate to the player would desync it.
        val added = QueueOps.notIn(queueSongs, playable) { it.id }
        if (added.isEmpty()) return
        queueSongs = queueSongs + added
        explicitIds = explicitIds + added.map { it.id }
        mc.addMediaItems(added.map(::toMediaItem))
        publish(mc)
        persistQueue(mc)
    }

    override fun playNext(songs: List<Song>) {
        val mc = controller ?: return
        val playable = songs.filter { it.isPlayable && !it.isHidden }
        if (playable.isEmpty()) return
        // Songs already queued are moved up; the one that is playing stays where it is.
        val currentId = queueSongs.getOrNull(mc.currentMediaItemIndex)?.id
        val next = playable.distinctBy { it.id }.filter { it.id != currentId }
        if (next.isEmpty()) return
        removeFromPlayer(mc, next.map { it.id }.toSet())
        val insertAt = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        queueSongs = QueueOps.insertAt(queueSongs, insertAt, next)
        explicitIds = explicitIds + next.map { it.id }
        mc.addMediaItems(insertAt, next.map(::toMediaItem))
        publish(mc)
        persistQueue(mc)
    }

    override fun removeFromQueue(index: Int) {
        val mc = controller ?: return
        val upcoming = QueueOps.explicitUpcomingIds(queueSongs.map { it.id }, explicitIds, mc.currentMediaItemIndex)
        val songId = upcoming.getOrNull(index) ?: return
        val playbackIndex = queueSongs.indexOfFirst { it.id == songId }
        if (playbackIndex !in 0 until mc.mediaItemCount) return
        queueSongs = QueueOps.remove(queueSongs, playbackIndex)
        explicitIds = explicitIds - songId
        mc.removeMediaItem(playbackIndex)
        publish(mc)
        persistQueue(mc)
    }

    override fun removeSongsByIds(songIds: Set<Long>) {
        if (songIds.isEmpty()) return
        val mc = controller ?: return
        if (!removeFromPlayer(mc, songIds)) return
        publish(mc)
        persistQueue(mc)
    }

    private fun removeFromPlayer(mc: MediaController, songIds: Set<Long>): Boolean {
        val updated = QueueOps.removeByIds(queueSongs, songIds) { it.id }
        var changed = updated !== queueSongs
        queueSongs = updated
        explicitIds = explicitIds - songIds
        for (index in mc.mediaItemCount - 1 downTo 0) {
            if (mc.getMediaItemAt(index).mediaId.toLongOrNull() in songIds) {
                mc.removeMediaItem(index)
                changed = true
            }
        }
        return changed
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        val upcoming = QueueOps.explicitUpcomingIds(queueSongs.map { it.id }, explicitIds, mc.currentMediaItemIndex)
        val fromId = upcoming.getOrNull(fromIndex) ?: return
        val toId = upcoming.getOrNull(toIndex) ?: return
        if (fromId == toId) return
        val fromPlayback = queueSongs.indexOfFirst { it.id == fromId }
        val toPlayback = queueSongs.indexOfFirst { it.id == toId }
        if (fromPlayback !in 0 until mc.mediaItemCount || toPlayback !in 0 until mc.mediaItemCount) return
        mc.moveMediaItem(fromPlayback, toPlayback)
        queueSongs = QueueOps.move(queueSongs, fromPlayback, toPlayback)
        publish(mc)
        persistQueue(mc)
    }

    override fun clearQueue() {
        val mc = controller ?: return
        mc.clearMediaItems()
        queueSongs = emptyList()
        explicitIds = emptySet()
        publish(mc)
        persistQueue(mc)
    }

    override fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
        publish(mc)
    }

    override fun play() {
        controller?.let { it.play(); publish(it) }
    }

    override fun pause() {
        controller?.let { it.pause(); publish(it) }
    }

    override fun skipNext() {
        controller?.let { mc ->
            logCurrent("skip")
            mc.seekToNextMediaItem()
            publish(mc)
        }
    }

    override fun skipPrevious() {
        controller?.let { mc ->
            logCurrent("skip")
            mc.seekToPreviousMediaItem()
            publish(mc)
        }
    }

    override fun seekTo(positionMs: Long) {
        controller?.let { mc ->
            mc.seekTo(positionMs.coerceAtLeast(0L))
            publish(mc)
            persistQueue(mc)
        }
    }

    override fun setShuffle(enabled: Boolean) {
        // Shuffle and repeat are exclusive: turning one on turns the other off.
        controller?.let { mc ->
            if (enabled) mc.repeatMode = Player.REPEAT_MODE_OFF
            mc.shuffleModeEnabled = enabled
        }
    }

    override fun cycleRepeatMode() {
        controller?.let { mc ->
            val next = when (mc.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            if (next != Player.REPEAT_MODE_OFF) mc.shuffleModeEnabled = false
            mc.repeatMode = next
        }
    }

    override fun reportCurrentUnplayable() {
        val mc = controller ?: return
        val index = mc.currentMediaItemIndex
        val song = queueSongs.getOrNull(index) ?: return
        scope.launch { repository.markMissing(listOf(song.id)) }
        queueSongs = QueueOps.remove(queueSongs, index)
        explicitIds = explicitIds - song.id
        mc.removeMediaItem(index)
        publish(mc)
        persistQueue(mc)
        _state.update { it.copy(error = "This file is unavailable. Re-import the folder to relocate it.") }
    }

    private suspend fun restoreQueue(mc: MediaController) {
        val snapshot = repository.observeQueue().first()
        val ids = snapshot.songIds.ifEmpty {
            (0 until mc.mediaItemCount).mapNotNull { index ->
                mc.getMediaItemAt(index).mediaId.toLongOrNull()
            }
        }
        val songs = repository.getSongs(ids).filter { it.isPlayable && !it.isHidden }
        queueSongs = songs
        val restoredExplicit = snapshot.explicitSongIds.toSet()
        explicitIds = songs.mapNotNullTo(HashSet()) { song -> song.id.takeIf { it in restoredExplicit } }
        if (songs.isNotEmpty() && mc.mediaItemCount == 0) {
            // Find the saved song again: songs hidden or missing since then shift the indexes.
            val currentId = ids.getOrNull(snapshot.currentIndex)
            val found = songs.indexOfFirst { it.id == currentId }
            val index = found.coerceAtLeast(0)
            val position = if (found >= 0) snapshot.positionMs else 0L
            mc.setMediaItems(songs.map(::toMediaItem), index, position)
            mc.shuffleModeEnabled = snapshot.shuffle
            // A queue saved by an older version may have both on; shuffle wins.
            mc.repeatMode = if (snapshot.shuffle) Player.REPEAT_MODE_OFF else snapshot.repeatMode
            mc.prepare()
        }
        publish(mc)
    }

    /** The progress ticker only runs while audio is playing, avoiding idle UI recomposition. */
    private fun updateTicker(playing: Boolean) {
        if (!playing) {
            tickerJob?.cancel()
            tickerJob = null
            return
        }
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                controller?.let(::publish)
                delay(500L)
            }
        }
    }

    private fun currentSong(): Song? = queueSongs.getOrNull(controller?.currentMediaItemIndex ?: -1)

    private fun logCurrent(type: String) {
        val mc = controller ?: return
        val song = currentSong() ?: return
        val ratio = if (mc.duration > 0L) mc.currentPosition.toFloat() / mc.duration else 0f
        logEvent(song.id, type, ratio.coerceIn(0f, 1f))
    }

    private fun logEvent(songId: Long, type: String, ratio: Float) {
        scope.launch {
            runCatching { repository.logPlayEvent(songId, type, ratio) }
            runCatching { trainer.record(type) }
        }
    }

    private fun publish(mc: MediaController) {
        val index = mc.currentMediaItemIndex
        activeSongId = queueSongs.getOrNull(index)?.id
        val playbackIds = queueSongs.map { it.id }
        val upcoming = QueueOps.explicitUpcomingIds(playbackIds, explicitIds, index)
        explicitIds = upcoming.toSet()
        val songsById = queueSongs.associateBy { it.id }
        val next = PlayerUiState(
            isConnected = true,
            currentSong = queueSongs.getOrNull(index),
            currentIndex = index,
            isPlaying = mc.isPlaying,
            positionMs = mc.currentPosition.coerceAtLeast(0L),
            durationMs = if (mc.duration == C.TIME_UNSET) 0L else mc.duration,
            shuffle = mc.shuffleModeEnabled,
            repeatMode = mc.repeatMode,
            queue = queueSongs,
            manualQueue = upcoming.mapNotNull { songsById[it] },
        )
        // StateFlow skips equal values; avoid allocating/emitting a new state when nothing changed.
        if (next != _state.value) _state.value = next
    }

    private fun persistQueue(mc: MediaController, immediate: Boolean = false) {
        persistJob?.cancel()
        val snapshot = QueueSnapshot(
            songIds = queueSongs.map { it.id },
            currentIndex = mc.currentMediaItemIndex,
            shuffle = mc.shuffleModeEnabled,
            repeatMode = mc.repeatMode,
            positionMs = mc.currentPosition,
            explicitSongIds = explicitIds.toList(),
        )
        persistJob = scope.launch {
            if (!immediate) delay(300L)
            repository.saveQueue(snapshot)
        }
    }

    private fun toMediaItem(song: Song): MediaItem = MediaItem.Builder()
        .setUri(Uri.parse(song.uri))
        .setMediaId(song.id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .apply {
                    song.artPath?.let { setArtworkUri(Uri.fromFile(File(it))) }
                }
                .build(),
        )
        .build()
}
