package dev.sonara.player.data.loudness

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.audio.TrackLoudness
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStream
import javax.inject.Inject

/** Reads ReplayGain / R128 loudness from ID3v2 (MP3) and Vorbis comment (FLAC) headers. */
class LoudnessTagReader @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun read(documentUri: String): TrackLoudness? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(Uri.parse(documentUri))?.use { raw ->
                val input = BufferedInputStream(raw)
                val head = ByteArray(4)
                if (readFully(input, head, 4) < 4) return@use null
                when {
                    head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte() ->
                        readId3(input, head)
                    head[0] == 'f'.code.toByte() && head[1] == 'L'.code.toByte() &&
                        head[2] == 'a'.code.toByte() && head[3] == 'C'.code.toByte() ->
                        readFlac(input)
                    else -> null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun readId3(input: InputStream, first4: ByteArray): TrackLoudness? {
        val major = first4[3].toInt() and 0xFF
        if (major != 3 && major != 4) return null
        val rest = ByteArray(6)
        if (readFully(input, rest, 6) < 6) return null
        val header = ByteArray(10)
        System.arraycopy(first4, 0, header, 0, 4)
        System.arraycopy(rest, 0, header, 4, 6)
        val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
            ((header[7].toInt() and 0x7F) shl 14) or
            ((header[8].toInt() and 0x7F) shl 7) or
            (header[9].toInt() and 0x7F)
        if (tagSize <= 0 || tagSize > MAX_ID3_BYTES) return null
        val body = ByteArray(tagSize)
        val bodyRead = readFully(input, body, tagSize)
        val tag = ByteArray(10 + bodyRead)
        System.arraycopy(header, 0, tag, 0, 10)
        System.arraycopy(body, 0, tag, 10, bodyRead)
        return ReplayGainTags.gainFrom(ReplayGainTags.parseId3Txxx(tag))
    }

    private fun readFlac(input: InputStream): TrackLoudness? {
        var consumed = 0
        val blockHeader = ByteArray(4)
        while (consumed < MAX_FLAC_METADATA_BYTES) {
            if (readFully(input, blockHeader, 4) < 4) return null
            consumed += 4
            val b0 = blockHeader[0].toInt() and 0xFF
            val isLast = (b0 and 0x80) != 0
            val type = b0 and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (type == 127 || length < 0) return null
            if (consumed + length > MAX_FLAC_METADATA_BYTES) return null

            if (type == VORBIS_COMMENT_BLOCK) {
                if (length > MAX_ID3_BYTES) return null
                val block = ByteArray(length)
                if (readFully(input, block, length) < length) return null
                consumed += length
                val result = ReplayGainTags.gainFrom(ReplayGainTags.parseVorbisComments(block))
                if (result != null) return result
            } else {
                if (!skipFully(input, length)) return null
                consumed += length
            }
            if (isLast) return null
        }
        return null
    }

    private fun readFully(input: InputStream, buffer: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val read = input.read(buffer, total, length - total)
            if (read < 0) break
            total += read
        }
        return total
    }

    private fun skipFully(input: InputStream, length: Int): Boolean {
        var remaining = length.toLong()
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                if (input.read() < 0) return false
                remaining--
            }
        }
        return true
    }

    private companion object {
        const val VORBIS_COMMENT_BLOCK = 4
        const val MAX_ID3_BYTES = 4 * 1024 * 1024
        const val MAX_FLAC_METADATA_BYTES = 8 * 1024 * 1024
    }
}
