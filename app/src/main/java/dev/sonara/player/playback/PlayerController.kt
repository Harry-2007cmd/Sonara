package dev.sonara.player.playback

import dev.sonara.player.data.model.PlayerUiState
import dev.sonara.player.data.model.Song
import kotlinx.coroutines.flow.StateFlow

/** UI-facing facade over Media3. All transport calls are safe to make before the service connects. */
interface PlayerController {
    val state: StateFlow<PlayerUiState>

    fun connect()
    fun disconnect()

    /** Called when the app's task is removed from Recent apps: flush position and drop the session. */
    fun onAppTaskRemoved()

    fun playSongs(songs: List<Song>, startIndex: Int = 0)
    fun shufflePlay(songs: List<Song>)
    fun addToQueue(songs: List<Song>)
    fun playNext(songs: List<Song>)
    fun removeFromQueue(index: Int)
    fun removeSongsByIds(songIds: Set<Long>)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun clearQueue()

    fun togglePlayPause()
    fun play()
    fun pause()
    fun skipNext()
    fun skipPrevious()
    fun seekTo(positionMs: Long)
    fun setShuffle(enabled: Boolean)
    fun cycleRepeatMode()

    /** Called when the current URI can no longer be opened (moved/deleted/revoked folder). */
    fun reportCurrentUnplayable()
}
