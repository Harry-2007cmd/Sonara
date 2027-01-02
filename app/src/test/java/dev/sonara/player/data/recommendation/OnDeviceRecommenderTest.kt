package dev.sonara.player.data.recommendation

import dev.sonara.player.data.classifier.StyleClassifier
import dev.sonara.player.data.model.PlayEventModel
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnDeviceRecommenderTest {
    private val recommender = OnDeviceRecommender(StyleClassifier())

    private fun song(id: Long, artist: String, genre: String) = Song(
        id = id,
        uri = "content://music/$id",
        title = "Song $id",
        artist = artist,
        album = "",
        albumArtist = artist,
        genre = genre,
        year = null,
        trackNumber = null,
        durationMs = 180_000L,
        sizeBytes = 1_000_000L,
        dateAdded = id * 1_000L,
        relativePath = "Music/$genre",
        folderName = genre,
        artPath = null,
        fingerprint = "fingerprint-$id",
    )

    private val songs = listOf(
        song(1, "Artist A", "Rock"),
        song(2, "Artist B", "Rock"),
        song(3, "Artist C", "Jazz"),
        song(4, "Artist D", "Jazz"),
    )

    @Test
    fun `recommends similar style after a completed play`() {
        val events = listOf(
            PlayEventModel(songId = 1, type = "complete", timestamp = System.currentTimeMillis(), completionRatio = 1f, hourOfDay = 12),
            PlayEventModel(songId = 1, type = "play", timestamp = System.currentTimeMillis(), completionRatio = 0f, hourOfDay = 12),
        )
        val sections = recommender.rank(songs, events, emptyList(), AppPrefs(aiEnabled = true))

        assertTrue(sections.forYou.isNotEmpty())
        val because = sections.becauseYouPlayed ?: error("Expected a because-you-played section")
        assertEquals("Rock", because.style)
        assertTrue(because.songs.any { it.id == 2L })
        assertTrue(sections.styles.contains("Rock"))
    }

    @Test
    fun `disabled AI ignores listening history`() {
        val events = listOf(
            PlayEventModel(songId = 1, type = "complete", timestamp = System.currentTimeMillis(), completionRatio = 1f, hourOfDay = 12),
        )
        val sections = recommender.rank(songs, events, emptyList(), AppPrefs(aiEnabled = false))
        assertNull(sections.becauseYouPlayed)
        assertTrue(sections.forYou.isNotEmpty())
    }

    @Test
    fun `cold start still returns a diverse library selection`() {
        val sections = recommender.rank(songs, emptyList(), emptyList(), AppPrefs(aiEnabled = true))
        assertTrue(sections.forYou.isNotEmpty())
        assertTrue(sections.styles.isNotEmpty())
        assertFalse(sections.forYou.map { it.id }.toSet().size != sections.forYou.size)
    }

    @Test
    fun `cold start prefers chosen styles even when AI is disabled`() {
        val sections = recommender.rank(
            songs,
            emptyList(),
            emptyList(),
            AppPrefs(aiEnabled = false, preferredStyles = setOf("Jazz")),
        )
        assertEquals(setOf("Jazz"), sections.forYou.take(2).map { it.genre }.toSet())
    }

    @Test
    fun `learned history outranks chosen styles once listening begins`() {
        val events = listOf(
            PlayEventModel(songId = 1, type = "complete", timestamp = System.currentTimeMillis(), completionRatio = 1f, hourOfDay = 12),
        )
        val sections = recommender.rank(
            songs,
            events,
            emptyList(),
            AppPrefs(aiEnabled = true, preferredStyles = setOf("Jazz")),
        )
        assertEquals("Rock", sections.forYou.first().genre)
    }
}
