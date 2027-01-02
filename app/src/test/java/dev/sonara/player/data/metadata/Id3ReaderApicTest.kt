package dev.sonara.player.data.metadata

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class Id3ReaderApicTest {

    @Test
    fun `extracts image data after latin-1 description terminator`() {
        val image = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x01, 0x7F, 0x80.toByte(), 0x00, 0x02,
        )
        val body = buildList<Byte> {
            add(0) // ISO-8859-1
            addAll("image/png".toByteArray(Charsets.ISO_8859_1).toList())
            add(0) // MIME terminator
            add(3) // front cover
            addAll("Cover".toByteArray(Charsets.ISO_8859_1).toList())
            add(0) // description terminator
            addAll(image.toList())
        }.toByteArray()

        assertArrayEquals(image, decodeApicPicture(body))
    }

    @Test
    fun `extracts image data after utf-16 description terminator`() {
        val image = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x00, 0x10, 0x20, 0x00, 0x7F,
        )
        val description = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "Cover".toByteArray(Charsets.UTF_16LE)
        val body = buildList<Byte> {
            add(1) // UTF-16 with BOM
            addAll("image/jpeg".toByteArray(Charsets.ISO_8859_1).toList())
            add(0) // MIME terminator
            add(3) // front cover
            addAll(description.toList())
            add(0) // UTF-16 description terminator (two zero bytes)
            add(0)
            addAll(image.toList())
        }.toByteArray()

        assertArrayEquals(image, decodeApicPicture(body))
    }
}
