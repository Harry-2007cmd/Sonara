package dev.sonara.player.data.loudness

import dev.sonara.player.audio.EbuR128
import dev.sonara.player.audio.TrackLoudness
import kotlin.math.log10

/**
 * Parses ReplayGain 2.0 and R128 loudness tags out of ID3v2 TXXX frames and Vorbis comments.
 * Pure byte parsing (no Android classes) so it can be unit tested on the JVM.
 */
object ReplayGainTags {
    private const val TAG_GAIN = "REPLAYGAIN_TRACK_GAIN"
    private const val TAG_PEAK = "REPLAYGAIN_TRACK_PEAK"
    private const val TAG_R128 = "R128_TRACK_GAIN"
    private const val R128_REFERENCE_OFFSET = 23f // R128 tags are relative to -23 LUFS

    fun parseId3Txxx(tag: ByteArray): Map<String, String> {
        if (tag.size < 10 || tag[0] != 'I'.code.toByte() || tag[1] != 'D'.code.toByte() || tag[2] != '3'.code.toByte()) {
            return emptyMap()
        }
        val major = tag[3].toInt() and 0xFF
        if (major != 3 && major != 4) return emptyMap()
        val tagSize = synchsafeInt(tag, 6)
        val end = minOf(tag.size, 10 + tagSize)
        val result = LinkedHashMap<String, String>()

        var offset = 10
        while (offset + 10 <= end) {
            val idValid = (0 until 4).all { i ->
                val c = tag[offset + i].toInt() and 0xFF
                c in 'A'.code..'Z'.code || c in '0'.code..'9'.code
            }
            if (!idValid) break
            val frameId = String(tag, offset, 4, Charsets.US_ASCII)
            val frameSize = if (major == 4) synchsafeInt(tag, offset + 4) else bigEndianInt(tag, offset + 4)
            if (frameSize <= 0 || offset + 10 + frameSize > end) break
            val bodyStart = offset + 10
            if (frameId == "TXXX") {
                parseTxxx(tag, bodyStart, frameSize)?.let { (description, value) ->
                    result[description.uppercase()] = value
                }
            }
            offset = bodyStart + frameSize
        }
        return result
    }

    fun parseVorbisComments(block: ByteArray): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var offset = 0
        val vendorLen = readLittleEndian(block, offset) ?: return emptyMap()
        if (vendorLen < 0 || offset + 4 + vendorLen > block.size) return emptyMap()
        offset += 4 + vendorLen
        val count = readLittleEndian(block, offset) ?: return emptyMap()
        if (count < 0) return emptyMap()
        offset += 4

        for (i in 0 until count) {
            val len = readLittleEndian(block, offset) ?: return emptyMap()
            if (len < 0 || offset + 4 + len > block.size) return emptyMap()
            offset += 4
            val comment = String(block, offset, len, Charsets.UTF_8)
            offset += len
            val eq = comment.indexOf('=')
            if (eq <= 0) continue
            val key = comment.substring(0, eq).trim().uppercase()
            if (key.isNotEmpty()) result[key] = comment.substring(eq + 1).trim()
        }
        return result
    }

    fun gainFrom(tags: Map<String, String>): TrackLoudness? {
        if (tags.isEmpty()) return null
        val normalized = HashMap<String, String>(tags.size)
        for ((key, value) in tags) normalized[key.trim().uppercase()] = value

        val replayGain = parseGainDb(normalized[TAG_GAIN])
        if (replayGain != null) {
            val peak = normalized[TAG_PEAK]?.let(::parsePeakDb)
            return TrackLoudness(replayGain, peak)
        }

        val r128Raw = normalized[TAG_R128]
        if (r128Raw != null) {
            val q7 = r128Raw.trim().toFloatOrNull()
            if (q7 != null && q7.isFinite()) {
                val gainDb = q7 / 256f + (EbuR128.TARGET_LUFS + R128_REFERENCE_OFFSET)
                return TrackLoudness(gainDb, null)
            }
        }
        return null
    }

    private fun parseGainDb(raw: String?): Float? {
        if (raw == null) return null
        val trimmed = raw.trim()
        val number = if (trimmed.endsWith("db", ignoreCase = true)) {
            trimmed.dropLast(2).trim()
        } else {
            trimmed
        }
        val value = number.toFloatOrNull() ?: return null
        return if (value.isFinite()) value else null
    }

    private fun parsePeakDb(raw: String?): Float? {
        val linear = raw?.trim()?.toFloatOrNull() ?: return null
        if (!linear.isFinite() || linear <= 0f) return null
        return (20.0 * log10(linear.toDouble())).toFloat()
    }

    private fun parseTxxx(tag: ByteArray, start: Int, size: Int): Pair<String, String>? {
        if (size < 2) return null
        val encoding = tag[start].toInt() and 0xFF
        val bodyStart = start + 1
        val bodyEnd = start + size
        val wide = encoding == 1 || encoding == 2

        var terminator = -1
        var i = bodyStart
        while (i < bodyEnd) {
            if (wide) {
                if (i + 1 < bodyEnd && tag[i].toInt() == 0 && tag[i + 1].toInt() == 0) {
                    terminator = i
                    break
                }
                i += 2
            } else {
                if (tag[i].toInt() == 0) {
                    terminator = i
                    break
                }
                i += 1
            }
        }
        if (terminator < 0) return null
        val descriptionBytes = tag.copyOfRange(bodyStart, terminator)
        val valueStart = terminator + if (wide) 2 else 1
        if (valueStart > bodyEnd) return null
        val valueBytes = tag.copyOfRange(valueStart, bodyEnd)
        if (descriptionBytes.isEmpty() || valueBytes.isEmpty()) return null

        val description = decodeText(descriptionBytes, encoding).trimEnd('\u0000')
        val value = decodeText(valueBytes, encoding).trimEnd('\u0000')
        if (description.isEmpty() || value.isEmpty()) return null
        return description to value.trim()
    }

    private fun decodeText(bytes: ByteArray, encoding: Int): String = when (encoding) {
        0 -> String(bytes, Charsets.ISO_8859_1)
        1 -> {
            val hasBom = bytes.size >= 2 &&
                ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
                    (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
            if (hasBom) String(bytes, Charsets.UTF_16) else String(bytes, Charsets.UTF_16BE)
        }
        2 -> String(bytes, Charsets.UTF_16BE)
        3 -> String(bytes, Charsets.UTF_8)
        else -> String(bytes, Charsets.ISO_8859_1)
    }

    private fun synchsafeInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun bigEndianInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun readLittleEndian(bytes: ByteArray, offset: Int): Int? {
        if (offset < 0 || offset + 4 > bytes.size) return null
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
