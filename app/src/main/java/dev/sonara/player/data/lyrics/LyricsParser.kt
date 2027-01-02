package dev.sonara.player.data.lyrics

/** One displayed lyric row. [timeMs] is null for unsynced lyrics. */
data class LyricLine(
    val timeMs: Long?,
    val text: String,
)

data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
) {
    /** Index of the timed line active at [positionMs], or -1 before the first line / when unsynced. */
    fun activeIndex(positionMs: Long): Int {
        if (!synced) return -1
        var active = -1
        for (index in lines.indices) {
            val time = lines[index].timeMs ?: continue
            if (time <= positionMs) active = index else break
        }
        return active
    }
}

/**
 * Offline lyric parsing: LRC sidecars/embedded text plus ID3v2 USLT/SYLT frames.
 * Hinglish and other mixed-language lyrics are preserved exactly as stored. Pure Kotlin for JVM tests.
 */
object LyricsParser {
    private val TIMESTAMP = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
    private val META = Regex("^\\[(ti|ar|al|by|offset|re|ve|length|lang|tool):([^]]*)]$", RegexOption.IGNORE_CASE)
    private val ENHANCED_WORD_TAG = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")
    private val OFFSET = Regex("^\\[offset:([+-]?\\d+)]$", RegexOption.IGNORE_CASE)

    fun parse(raw: String): Lyrics? {
        if (raw.isBlank()) return null
        val sourceLines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var offsetMs = 0L
        for (line in sourceLines) {
            val trimmed = line.trim()
            if (META.matches(trimmed)) {
                OFFSET.find(trimmed)?.groupValues?.get(1)?.toLongOrNull()?.let { offsetMs = it }
            }
        }

        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<String>()
        for (rawLine in sourceLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (META.matches(trimmed)) continue

            val stamps = TIMESTAMP.findAll(trimmed).toList()
            if (stamps.isEmpty()) {
                val text = cleanText(trimmed)
                if (text.isNotEmpty()) plain.add(text)
            } else {
                val text = cleanText(TIMESTAMP.replace(trimmed, ""))
                if (text.isEmpty()) continue
                for (stamp in stamps) {
                    val time = parseTimestamp(stamp) + offsetMs
                    timed.add(LyricLine(time.coerceAtLeast(0L), text))
                }
            }
        }

        if (timed.isNotEmpty()) {
            return Lyrics(timed.sortedBy { it.timeMs ?: 0L }, synced = true)
        }
        if (plain.isEmpty()) return null
        return Lyrics(plain.map { LyricLine(null, it) }, synced = false)
    }

    private fun parseTimestamp(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fractionRaw = match.groupValues[3]
        val fractionMs = when (fractionRaw.length) {
            0 -> 0L
            1 -> fractionRaw.toLong() * 100L
            2 -> fractionRaw.toLong() * 10L
            else -> fractionRaw.take(3).toLong()
        }
        return minutes * 60_000L + seconds * 1_000L + fractionMs
    }

    private fun cleanText(raw: String): String =
        ENHANCED_WORD_TAG.replace(raw, "").trim()

    /** Extracts lyrics from an ID3v2.3/2.4 tag; SYLT timestamps win over plain USLT text. */
    fun parseId3(tag: ByteArray): Lyrics? {
        if (tag.size < 10) return null
        if (String(tag, 0, 3, Charsets.US_ASCII) != "ID3") return null
        val major = tag[3].toInt() and 0xFF
        if (major != 3 && major != 4) return null
        val flags = tag[5].toInt() and 0xFF
        var tagSize = synchSafe(tag, 6)
        var offset = 10
        if (flags and 0x40 != 0) {
            val extLength = if (major == 3) 4 else 6
            if (tag.size >= offset + extLength) {
                val extSize = if (major == 3) bigEndian(tag, offset) else synchSafe(tag, offset)
                if (extSize <= 0L || extSize > tagSize || extSize > Int.MAX_VALUE) return null
                val consumed = if (major == 3) extSize + 4 else extSize
                offset += consumed.toInt()
                tagSize -= consumed
            }
        }
        val end = minOf(offset + tagSize, tag.size.toLong()).toInt()
        var unsynced: Lyrics? = null
        var synced: Lyrics? = null
        while (offset + 10 <= end) {
            val frameId = String(tag, offset, 4, Charsets.US_ASCII)
            if (frameId.isEmpty() || frameId[0] == '\u0000') break
            val frameSize = if (major == 4) synchSafe(tag, offset + 4) else bigEndian(tag, offset + 4)
            if (frameSize <= 0L || frameSize > Int.MAX_VALUE) break
            val bodyStart = offset + 10
            val bodyEnd = bodyStart + frameSize.toInt()
            if (bodyEnd > end) break
            when (frameId) {
                "USLT" -> if (unsynced == null) unsynced = parseUslt(tag, bodyStart, bodyEnd)
                "SYLT" -> if (synced == null) synced = parseSylt(tag, bodyStart, bodyEnd)
            }
            offset = bodyEnd
        }
        return synced ?: unsynced
    }

    fun fromVorbisTags(tags: Map<String, String>): Lyrics? {
        val raw = tags["LYRICS"] ?: tags["UNSYNCEDLYRICS"] ?: tags["SYNCEDLYRICS"] ?: return null
        return parse(raw)
    }

    private fun parseUslt(tag: ByteArray, start: Int, end: Int): Lyrics? {
        if (end - start < 4) return null
        val encoding = tag[start].toInt() and 0xFF
        val descriptorStart = start + 4 // skip encoding + 3-byte language
        val (_, afterDescriptor) = readTerminated(tag, descriptorStart, end, encoding)
        if (afterDescriptor >= end) return null
        val text = decode(tag, afterDescriptor, end, encoding).trim('\u0000').trim()
        return parse(text)
    }

    private fun parseSylt(tag: ByteArray, start: Int, end: Int): Lyrics? {
        if (end - start < 6) return null
        val encoding = tag[start].toInt() and 0xFF
        val timestampFormat = tag[start + 4].toInt() and 0xFF
        if (timestampFormat != 2) return null // 1 = MPEG frames; only milliseconds are portable offline
        val pos = readTerminated(tag, start + 6, end, encoding).second
        val lines = ArrayList<LyricLine>()
        var cursor = pos
        while (cursor < end) {
            val (text, afterText) = readTerminated(tag, cursor, end, encoding)
            if (afterText + 4 > end) break
            val timeMs = bigEndian(tag, afterText).coerceAtLeast(0L)
            val cleaned = text.trim('\u0000').trim()
            if (cleaned.isNotEmpty()) lines.add(LyricLine(timeMs, cleaned))
            cursor = afterText + 4
        }
        if (lines.isEmpty()) return null
        return Lyrics(lines.sortedBy { it.timeMs ?: 0L }, synced = true)
    }

    private fun readTerminated(bytes: ByteArray, start: Int, end: Int, encoding: Int): Pair<String, Int> {
        val wide = encoding == 1 || encoding == 2
        var index = start
        if (wide) {
            while (index + 1 < end && !(bytes[index].toInt() == 0 && bytes[index + 1].toInt() == 0)) index += 2
            val text = decode(bytes, start, index, encoding).trim('\u0000')
            return text to minOf(end, index + 2)
        }
        while (index < end && bytes[index].toInt() != 0) index++
        val text = decode(bytes, start, index, encoding)
        return text to minOf(end, index + 1)
    }

    private fun decode(bytes: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (end <= start) return ""
        val slice = bytes.copyOfRange(start, end)
        return when (encoding) {
            0 -> String(slice, Charsets.ISO_8859_1)
            1 -> {
                val hasBom = slice.size >= 2 &&
                    ((slice[0] == 0xFF.toByte() && slice[1] == 0xFE.toByte()) ||
                        (slice[0] == 0xFE.toByte() && slice[1] == 0xFF.toByte()))
                if (hasBom) String(slice, Charsets.UTF_16) else String(slice, Charsets.UTF_16BE)
            }
            2 -> String(slice, Charsets.UTF_16BE)
            else -> String(slice, Charsets.UTF_8)
        }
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
}
