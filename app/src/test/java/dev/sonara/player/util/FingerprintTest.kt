package dev.sonara.player.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerprintTest {

    @Test
    fun `same inputs produce identical fingerprint`() {
        val a = Fingerprint.of(
            documentUri = "content://com.example/tree/primary%3AMusic/song.mp3",
            sizeBytes = 12345L,
            displayName = "song.mp3",
        )
        val b = Fingerprint.of(
            documentUri = "content://com.example/tree/primary%3AMusic/song.mp3",
            sizeBytes = 12345L,
            displayName = "song.mp3",
        )

        assertEquals(a, b)
    }

    @Test
    fun `different name size or uri produce different values`() {
        val base = Fingerprint.of("content://tree/a.mp3", 100L, "a.mp3")
        val differentName = Fingerprint.of("content://tree/a.mp3", 100L, "b.mp3")
        val differentSize = Fingerprint.of("content://tree/a.mp3", 101L, "a.mp3")
        val differentUri = Fingerprint.of("content://tree/b.mp3", 100L, "a.mp3")

        assertNotEquals(base, differentName)
        assertNotEquals(base, differentSize)
        assertNotEquals(base, differentUri)
    }

    @Test
    fun `output is lowercase hex and length at most 40`() {
        val fingerprint = Fingerprint.of("content://tree/song.mp3", 42L, "song.mp3")

        assertTrue("Expected length <= 40 but was ${fingerprint.length}", fingerprint.length <= 40)
        assertTrue("Expected non-empty fingerprint", fingerprint.isNotEmpty())
        assertTrue(
            "Expected lowercase hex but was $fingerprint",
            fingerprint.matches(Regex("^[0-9a-f]+$")),
        )
    }

    @Test
    fun `empty display name still works`() {
        val fingerprint = Fingerprint.of("content://tree/song.mp3", 0L, "")

        assertTrue(fingerprint.isNotEmpty())
        assertTrue(fingerprint.length <= 40)
        assertTrue(fingerprint.matches(Regex("^[0-9a-f]+$")))

        // Still deterministic for the same empty-name input.
        val again = Fingerprint.of("content://tree/song.mp3", 0L, "")
        assertEquals(fingerprint, again)
    }
}
