package dev.sonara.player.data.classifier

import dev.sonara.player.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleClassifierTest {
    private val classifier = StyleClassifier()

    private fun song(
        title: String,
        genre: String = "",
        folder: String = "Music",
    ) = Song(
        uri = "content://music/$title",
        title = title,
        artist = "Unknown Artist",
        album = "",
        albumArtist = "Unknown Artist",
        genre = genre,
        year = null,
        trackNumber = null,
        durationMs = 180_000L,
        sizeBytes = 1_000_000L,
        dateAdded = 1L,
        relativePath = "Music/$folder",
        folderName = folder,
        artPath = null,
        fingerprint = "fingerprint-$title",
    )

    @Test
    fun `uses tagged genre with high confidence`() {
        val prediction = classifier.predict(song("Track 1", genre = "Rock"))
        assertEquals("Rock", prediction.label)
        assertTrue(prediction.confidence > 0.9f)
        assertEquals(64, prediction.embedding.size)
    }

    @Test
    fun `infers style from folder tokens when tag is missing`() {
        val prediction = classifier.predict(song("Track 2", folder = "Jazz"))
        assertEquals("Jazz", prediction.label)
        assertTrue(prediction.confidence > 0.5f)
    }

    @Test
    fun `embedding is deterministic`() {
        val song = song("Track 3")
        assertEquals(classifier.embeddingOf(song).toList(), classifier.embeddingOf(song).toList())
    }
}
