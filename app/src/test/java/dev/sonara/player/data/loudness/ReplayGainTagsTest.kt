package dev.sonara.player.data.loudness

import dev.sonara.player.audio.EbuR128
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ReplayGainTagsTest {

    private fun synchsafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    private fun bigEndian(value: Int): ByteArray = byteArrayOf(
        ((value shr 24) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    private fun id3Frame(id: String, body: ByteArray, major: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id.toByteArray(Charsets.US_ASCII))
        out.write(if (major == 4) synchsafe(body.size) else bigEndian(body.size))
        out.write(byteArrayOf(0, 0))
        out.write(body)
        return out.toByteArray()
    }

    private fun txxx(description: String, value: String, encoding: Int = 0): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(encoding)
        val charset = if (encoding == 0) Charsets.ISO_8859_1 else Charsets.UTF_8
        out.write(description.toByteArray(charset))
        out.write(0)
        out.write(value.toByteArray(charset))
        return out.toByteArray()
    }

    private fun id3Tag(major: Int, vararg frames: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        frames.forEach { body.write(it) }
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(major.toByte(), 0, 0))
        out.write(synchsafe(body.size()))
        out.write(body.toByteArray())
        return out.toByteArray()
    }

    private fun vorbisComments(vararg comments: String, vendor: String = "test"): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeLe(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF)
            out.write((value shr 24) and 0xFF)
        }
        writeLe(vendor.length)
        out.write(vendor.toByteArray(Charsets.UTF_8))
        writeLe(comments.size)
        comments.forEach { comment ->
            val bytes = comment.toByteArray(Charsets.UTF_8)
            writeLe(bytes.size)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    @Test
    fun `parses ID3v2_3 TXXX gain and peak`() {
        val tag = id3Tag(
            3,
            id3Frame("TXXX", txxx("REPLAYGAIN_TRACK_GAIN", "-6.50 dB"), 3),
            id3Frame("TXXX", txxx("REPLAYGAIN_TRACK_PEAK", "0.500000"), 3),
        )
        val result = ReplayGainTags.gainFrom(ReplayGainTags.parseId3Txxx(tag))
        assertEquals(-6.5f, result!!.gainDb, 0.001f)
        assertEquals(-6.02f, result.peakDb!!, 0.02f)
    }

    @Test
    fun `parses Vorbis comments and prefers ReplayGain over R128`() {
        val tag = vorbisComments(
            "replaygain_track_gain=+2.25 dB",
            "replaygain_track_peak=0.900000",
            "r128_track_gain=256",
        )
        val result = ReplayGainTags.gainFrom(ReplayGainTags.parseVorbisComments(tag))
        assertEquals(2.25f, result!!.gainDb, 0.001f)
        assertEquals(-0.92f, result.peakDb!!, 0.02f)
    }

    @Test
    fun `R128 only converts from minus 23 to minus 18 reference`() {
        val tags = ReplayGainTags.parseVorbisComments(vorbisComments("r128_track_gain=256"))
        val result = ReplayGainTags.gainFrom(tags)
        assertEquals(6.0f, result!!.gainDb, 0.001f)
        assertNull(result.peakDb)
        assertEquals(0f, EbuR128.effectiveGainDb(result.gainDb, result.peakDb), 0.001f)
    }

    @Test
    fun `malformed or absent tags yield null and never throw`() {
        assertNull(ReplayGainTags.gainFrom(mapOf("REPLAYGAIN_TRACK_GAIN" to "- dB")))
        assertTrue(ReplayGainTags.parseId3Txxx("not an id3 tag".toByteArray()).isEmpty())
        assertTrue(ReplayGainTags.parseVorbisComments(byteArrayOf(1, 2, 3)).isEmpty())

        val truncatedFrame = id3Frame("TXXX", txxx("REPLAYGAIN_TRACK_GAIN", "-6.50 dB"), 3)
        val truncatedTag = ByteArray(10 + 5) // header + partial frame header/body
        System.arraycopy(id3Tag(3, truncatedFrame), 0, truncatedTag, 0, truncatedTag.size)
        assertTrue(ReplayGainTags.parseId3Txxx(truncatedTag).isEmpty())

        assertNull(ReplayGainTags.gainFrom(mapOf("SOME_OTHER_TAG" to "1.0")))
    }

    @Test
    fun `huge declared lengths in malformed tags never throw`() {
        val hugeId3 = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(3, 0, 0))
            write(synchsafe(20))
            write("TXXX".toByteArray(Charsets.US_ASCII))
            write(bigEndian(Int.MAX_VALUE))
            write(byteArrayOf(0, 0))
            write(ByteArray(10))
        }.toByteArray()
        assertTrue(ReplayGainTags.parseId3Txxx(hugeId3).isEmpty())

        val hugeVorbis = ByteArrayOutputStream().apply {
            fun writeLe(value: Int) {
                write(value and 0xFF)
                write((value shr 8) and 0xFF)
                write((value shr 16) and 0xFF)
                write((value shr 24) and 0xFF)
            }
            writeLe(0)
            writeLe(1)
            writeLe(Int.MAX_VALUE)
            write("a=b".toByteArray(Charsets.UTF_8))
        }.toByteArray()
        assertTrue(ReplayGainTags.parseVorbisComments(hugeVorbis).isEmpty())
    }

    @Test
    fun `skips other ID3 frames before TXXX`() {
        val title = ByteArray(1 + 4) { if (it == 0) 0 else 'S'.code.toByte() }
        val tag = id3Tag(
            4,
            id3Frame("TIT2", title, 4),
            id3Frame("TXXX", txxx("replaygain_track_gain", "-3.0 dB"), 4),
        )
        val result = ReplayGainTags.gainFrom(ReplayGainTags.parseId3Txxx(tag))
        assertEquals(-3.0f, result!!.gainDb, 0.001f)
        assertNull(result.peakDb)
    }
}
