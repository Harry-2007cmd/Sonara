package dev.sonara.player.data.metadata

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.InputStream
import javax.inject.Inject

/**
 * Small ID3v2.3/2.4 + ID3v1 reader used only to fill gaps left by MediaMetadataRetriever.
 *
 * It never copies the audio file. ID3v2 lives at the start of the file and ID3v1 at the end, so
 * only those small regions are read. Random access is used when the SAF provider exposes a
 * seekable descriptor; otherwise a bounded stream skip is used as a fallback.
 */
class Id3Reader @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    data class Tags(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val albumArtist: String? = null,
        val genre: String? = null,
        val year: Int? = null,
        val trackNumber: Int? = null,
        val artBytes: ByteArray? = null,
    ) {
        fun isEmpty(): Boolean = title == null && artist == null && album == null &&
            albumArtist == null && genre == null && year == null && trackNumber == null &&
            artBytes == null
    }

    suspend fun read(documentUri: String, sizeBytes: Long): Tags = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(documentUri) }.getOrNull() ?: return@withContext Tags()
        val v2 = runCatching { readV2(uri) }.getOrDefault(Tags())
        val v1 = runCatching { readV1(uri, sizeBytes) }.getOrDefault(Tags())
        Tags(
            title = v2.title ?: v1.title,
            artist = v2.artist ?: v1.artist,
            album = v2.album ?: v1.album,
            albumArtist = v2.albumArtist,
            genre = v2.genre ?: v1.genre,
            year = v2.year ?: v1.year,
            trackNumber = v2.trackNumber ?: v1.trackNumber,
            artBytes = v2.artBytes,
        )
    }

    private fun readV2(uri: Uri): Tags {
        val input = context.contentResolver.openInputStream(uri) ?: return Tags()
        input.use { stream ->
            val header = ByteArray(10)
            if (!readFully(stream, header)) return Tags()
            if (String(header, 0, 3, Charsets.US_ASCII) != "ID3") return Tags()

            val major = header[3].toInt() and 0xFF
            if (major !in 3..4) return Tags()

            val tagSize = synchSafe(header, 6)
            if (tagSize <= 0L) return Tags()
            val total = minOf(10L + tagSize, MAX_ID3V2_BYTES.toLong()).toInt()

            val bytes = ByteArray(total)
            System.arraycopy(header, 0, bytes, 0, 10)
            var read = 10
            while (read < total) {
                val count = stream.read(bytes, read, total - read)
                if (count < 0) break
                read += count
            }
            return parseV2(bytes.copyOf(read))
        }
    }

    private fun readV1(uri: Uri, sizeBytes: Long): Tags {
        if (sizeBytes < 128L) return Tags()

        val descriptor = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")
        }.getOrNull()

        if (descriptor != null) {
            try {
                val length = if (descriptor.length >= 0L) {
                    descriptor.length
                } else {
                    descriptor.parcelFileDescriptor.statSize
                }
                if (length >= 128L) {
                    val offset = descriptor.startOffset + length - 128L
                    FileInputStream(descriptor.parcelFileDescriptor.fileDescriptor).use { input ->
                        input.channel.position(offset)
                        val tag = ByteArray(128)
                        if (readFully(input, tag)) return parseV1(tag)
                    }
                }
            } catch (t: Throwable) {
                // Pipe-backed providers are not seekable; try the streaming fallback below.
            } finally {
                runCatching { descriptor.close() }
            }
        }

        // Avoid scanning very large non-seekable documents just for a legacy 128-byte tag.
        val toSkip = sizeBytes - 128L
        if (toSkip < 0L || toSkip > MAX_TAIL_SCAN_BYTES) return Tags()

        val input = context.contentResolver.openInputStream(uri) ?: return Tags()
        input.use { stream ->
            if (!skipExactly(stream, toSkip)) return Tags()
            val tag = ByteArray(128)
            if (!readFully(stream, tag)) return Tags()
            return parseV1(tag)
        }
    }

    private fun parseV2(bytes: ByteArray): Tags {
        if (bytes.size < 10) return Tags()
        if (String(bytes, 0, 3, Charsets.US_ASCII) != "ID3") return Tags()

        val major = bytes[3].toInt() and 0xFF
        if (major !in 3..4) return Tags()
        val flags = bytes[5].toInt() and 0xFF

        var tagSize = synchSafe(bytes, 6)
        var offset = 10
        if (flags and 0x40 != 0) {
            val extLength = if (major == 3) 4 else 6
            if (bytes.size >= offset + extLength) {
                val extSize = if (major == 3) bigEndian(bytes, offset) else synchSafe(bytes, offset)
                if (extSize <= 0L || extSize > tagSize || extSize > Int.MAX_VALUE) return Tags()
                offset += extSize.toInt()
                tagSize -= extSize
            }
        }
        val end = minOf(offset + tagSize, bytes.size.toLong()).toInt()

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var genre: String? = null
        var year: Int? = null
        var trackNumber: Int? = null
        var artBytes: ByteArray? = null

        while (offset + 10 <= end) {
            val id = String(bytes, offset, 4, Charsets.US_ASCII)
            if (id.isEmpty() || id[0] == '\u0000') break

            val frameSize = if (major == 4) synchSafe(bytes, offset + 4) else bigEndian(bytes, offset + 4)
            if (frameSize <= 0L || frameSize > Int.MAX_VALUE) break
            val bodyStart = offset + 10
            val bodyEnd = bodyStart + frameSize.toInt()
            if (bodyEnd > end) break
            val body = bytes.copyOfRange(bodyStart, bodyEnd)

            when (id) {
                "TIT2" -> title = decodeText(body)
                "TPE1" -> artist = decodeText(body)
                "TALB" -> album = decodeText(body)
                "TPE2" -> albumArtist = decodeText(body)
                "TCON" -> genre = normalizeGenre(decodeText(body))
                "TYER" -> year = decodeText(body)?.let { firstNumber(it) }
                "TDRC" -> year = decodeText(body)?.let { firstNumber(it) }
                "TRCK" -> trackNumber = decodeText(body)?.substringBefore('/')?.let { firstNumber(it) }
                "APIC" -> if (artBytes == null) artBytes = decodeApicPicture(body)
            }
            offset = bodyEnd
        }

        return Tags(title, artist, album, albumArtist, genre, year, trackNumber, artBytes)
    }

    private fun parseV1(tag: ByteArray): Tags {
        if (tag.size < 128) return Tags()
        if (String(tag, 0, 3, Charsets.US_ASCII) != "TAG") return Tags()

        val title = cleanIso(tag, 3, 30)
        val artist = cleanIso(tag, 33, 30)
        val album = cleanIso(tag, 63, 30)
        val year = firstNumber(cleanIso(tag, 93, 4))
        val comment = tag.copyOfRange(97, 127)
        val trackNumber = if (comment[28] == 0.toByte()) {
            (comment[29].toInt() and 0xFF).takeIf { it > 0 }
        } else {
            null
        }
        val genre = ID3_V1_GENRES.getOrNull(tag[127].toInt() and 0xFF)
        return Tags(title, artist, album, null, genre, year, trackNumber)
    }

    private fun decodeText(body: ByteArray): String? {
        if (body.isEmpty()) return null
        val encoding = body[0].toInt() and 0xFF
        val bytes = body.copyOfRange(1, body.size)
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                Charsets.UTF_16LE
            } else {
                Charsets.UTF_16BE
            }
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        val decoded = String(bytes, charset).replace("\u0000", "").trim()
        return decoded.takeIf { it.isNotBlank() }
    }

    private fun cleanIso(bytes: ByteArray, start: Int, length: Int): String? =
        String(bytes, start, length, Charsets.ISO_8859_1)
            .substringBefore("\u0000")
            .trim()
            .takeIf { it.isNotBlank() }

    private fun normalizeGenre(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val numeric = Regex("\\((\\d+)\\)").find(value)?.groupValues?.get(1)
            ?: value.takeIf { it.all(Char::isDigit) }
        return numeric?.toIntOrNull()?.let { ID3_V1_GENRES.getOrNull(it) } ?: value
    }

    private fun firstNumber(value: String?): Int? =
        value?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val count = input.read(buffer, offset, buffer.size - offset)
            if (count < 0) return false
            offset += count
        }
        return true
    }

    private fun skipExactly(input: InputStream, count: Long): Boolean {
        var remaining = count
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else if (input.read() < 0) {
                return false
            } else {
                remaining--
            }
        }
        return true
    }

    private fun synchSafe(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0x7F) shl 21) or
            ((bytes[offset + 1].toLong() and 0x7F) shl 14) or
            ((bytes[offset + 2].toLong() and 0x7F) shl 7) or
            (bytes[offset + 3].toLong() and 0x7F)

    private fun bigEndian(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFF) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
            (bytes[offset + 3].toLong() and 0xFF)

    private companion object {
        const val MAX_ID3V2_BYTES = 4 * 1024 * 1024
        const val MAX_TAIL_SCAN_BYTES = 64L * 1024L * 1024L
        val ID3_V1_GENRES = listOf(
            "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk", "Grunge", "Hip-Hop",
            "Jazz", "Metal", "New Age", "Oldies", "Other", "Pop", "R&B", "Rap", "Reggae", "Rock",
            "Techno", "Industrial", "Alternative", "Ska", "Death Metal", "Pranks", "Soundtrack",
            "Euro-Techno", "Ambient", "Trip-Hop", "Vocal", "Jazz+Funk", "Fusion", "Trance",
            "Classical", "Instrumental", "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise",
            "Alternative Rock", "Bass", "Soul", "Punk", "Space", "Meditative", "Instrumental Pop",
            "Instrumental Rock", "Ethnic", "Gothic", "Darkwave", "Techno-Industrial", "Electronic",
            "Pop-Folk", "Eurodance", "Dream", "Southern Rock", "Comedy", "Cult", "Gangsta", "Top 40",
            "Christian Rap", "Pop/Funk", "Jungle", "Native American", "Cabaret", "New Wave",
            "Psychedelic", "Rave", "Showtunes", "Trailer", "Lo-Fi", "Tribal", "Acid Punk", "Acid Jazz",
            "Polka", "Retro", "Musical", "Rock & Roll", "Hard Rock",
        )
    }
}

/** Extracts the picture data from an ID3v2 APIC frame body. */
internal fun decodeApicPicture(body: ByteArray): ByteArray? {
    if (body.isEmpty()) return null
    val encoding = body[0].toInt() and 0xFF

    // MIME type is always an ISO-8859-1 string with a single-byte terminator.
    var pos = findTerminator(body, 1, wide = false)
    if (pos >= body.size) return null
    pos++ // MIME terminator

    // Skip the single picture type byte.
    if (pos >= body.size) return null
    pos++

    val wide = encoding == 1 || encoding == 2
    pos = findTerminator(body, pos, wide)
    if (pos >= body.size) return null
    pos += if (wide) 2 else 1

    if (pos > body.size) return null
    return body.copyOfRange(pos, body.size).takeIf { it.isNotEmpty() }
}

private fun findTerminator(body: ByteArray, start: Int, wide: Boolean): Int {
    var index = start
    if (wide) {
        while (index + 1 < body.size && !(body[index] == 0.toByte() && body[index + 1] == 0.toByte())) {
            index += 2
        }
    } else {
        while (index < body.size && body[index] != 0.toByte()) index++
    }
    return index
}
