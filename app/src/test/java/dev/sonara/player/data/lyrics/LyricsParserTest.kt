package dev.sonara.player.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class LyricsParserTest {
    @Test
    fun `parses lrc timestamps offset and multiple stamps per line`() {
        val lrc = """
            [ar:Test Artist]
            [ti:Test Song]
            [offset:500]
            [00:01.50]Pehla line
            [00:05.000][00:10.000]Doosra line
            [01:02]Plain seconds
        """.trimIndent()
        val lyrics = LyricsParser.parse(lrc)
        assertNotNull(lyrics)
        lyrics!!
        assertTrue(lyrics.synced)
        assertEquals(4, lyrics.lines.size)
        assertEquals(2000L, lyrics.lines[0].timeMs)
        assertEquals("Pehla line", lyrics.lines[0].text)
        assertEquals(5500L, lyrics.lines[1].timeMs)
        assertEquals(10500L, lyrics.lines[2].timeMs)
        assertEquals("Doosra line", lyrics.lines[2].text)
        assertEquals(62500L, lyrics.lines[3].timeMs)

        assertEquals(-1, lyrics.activeIndex(1999L))
        assertEquals(0, lyrics.activeIndex(2000L))
        assertEquals(0, lyrics.activeIndex(5499L))
        assertEquals(1, lyrics.activeIndex(5500L))
        assertEquals(2, lyrics.activeIndex(11000L))
    }

    @Test
    fun `unsynced lyrics keep plain lines and parsed language content intact`() {
        val raw = "Tum ho to ghar hai\n\u0924\u0941\u092E \u0939\u094B \u0924\u094B \u0918\u0930 \u0939\u0948\n\n"
        val lyrics = LyricsParser.parse(raw)
        assertNotNull(lyrics)
        lyrics!!
        assertFalse(lyrics.synced)
        assertEquals(listOf("Tum ho to ghar hai", "\u0924\u0941\u092E \u0939\u094B \u0924\u094B \u0918\u0930 \u0939\u0948"), lyrics.lines.map { it.text })
        assertEquals(-1, lyrics.activeIndex(999_999L))
    }

    @Test
    fun `blank or metadata-only input yields null`() {
        assertNull(LyricsParser.parse(""))
        assertNull(LyricsParser.parse("   \n\t "))
        assertNull(LyricsParser.parse("[ar:Only metadata]\n[ti:Nope]"))
    }

    @Test
    fun `extracts uslt lyrics from id3v2 tag`() {
        val lyricsText = "[00:01.00]Hello\n[00:03.50]Duniya"
        val tag = id3v23(
            frame("USLT", byteArrayOf(3) + "eng".toByteArray(Charsets.US_ASCII) + byteArrayOf(0) + lyricsText.toByteArray(Charsets.UTF_8)),
        )
        val lyrics = LyricsParser.parseId3(tag)
        assertNotNull(lyrics)
        lyrics!!
        assertTrue(lyrics.synced)
        assertEquals(2, lyrics.lines.size)
        assertEquals("Hello", lyrics.lines[0].text)
        assertEquals("Duniya", lyrics.lines[1].text)
    }

    @Test
    fun `extracts millisecond sylt lyrics and prefers them over uslt`() {
        val out = ByteArrayOutputStream()
        out.write(3) // UTF-8
        out.write("eng".toByteArray(Charsets.US_ASCII))
        out.write(2) // millisecond timestamps
        out.write(1) // lyric content type
        out.write(0) // empty descriptor terminator
        fun entry(text: String, timeMs: Int) {
            out.write(text.toByteArray(Charsets.UTF_8))
            out.write(0)
            out.write((timeMs shr 24) and 0xFF)
            out.write((timeMs shr 16) and 0xFF)
            out.write((timeMs shr 8) and 0xFF)
            out.write(timeMs and 0xFF)
        }
        entry("First", 1_000)
        entry("Second", 4_250)
        val tag = id3v23(
            frame("USLT", byteArrayOf(3) + "eng".toByteArray(Charsets.US_ASCII) + byteArrayOf(0) + "fallback".toByteArray(Charsets.UTF_8)) +
                frame("SYLT", out.toByteArray()),
        )
        val lyrics = LyricsParser.parseId3(tag)
        assertNotNull(lyrics)
        lyrics!!
        assertTrue(lyrics.synced)
        assertEquals(listOf("First", "Second"), lyrics.lines.map { it.text })
        assertEquals(listOf(1_000L, 4_250L), lyrics.lines.map { it.timeMs })
        assertEquals(1, lyrics.activeIndex(4_250L))
    }

    @Test
    fun `vorbis comments provide lyrics tags case sensitively keyed`() {
        val lyrics = LyricsParser.fromVorbisTags(mapOf("LYRICS" to "[00:02.00]Vorbis line"))
        assertNotNull(lyrics)
        assertEquals("Vorbis line", lyrics!!.lines.single().text)
        assertNotNull(LyricsParser.fromVorbisTags(mapOf("UNSYNCEDLYRICS" to "Plain line")))
        assertNull(LyricsParser.fromVorbisTags(mapOf("TITLE" to "No lyrics")))
    }

    private fun id3v23(vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { acc, frame -> acc + frame }
        val size = body.size
        val header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, 0,
            ((size shr 21) and 0x7F).toByte(),
            ((size shr 14) and 0x7F).toByte(),
            ((size shr 7) and 0x7F).toByte(),
            (size and 0x7F).toByte(),
        )
        return header + body
    }

    private fun frame(id: String, body: ByteArray): ByteArray {
        val size = body.size
        val header = byteArrayOf(
            id[0].code.toByte(), id[1].code.toByte(), id[2].code.toByte(), id[3].code.toByte(),
            ((size shr 24) and 0xFF).toByte(),
            ((size shr 16) and 0xFF).toByte(),
            ((size shr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
            0, 0,
        )
        return header + body
    }
}
