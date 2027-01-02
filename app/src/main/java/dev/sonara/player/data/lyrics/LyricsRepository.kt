package dev.sonara.player.data.lyrics

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.data.loudness.ReplayGainTags
import dev.sonara.player.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads local lyrics only: first a sibling `.lrc` file (when the SAF provider exposes it), then
 * embedded ID3 USLT/SYLT or Vorbis LYRICS/UNSYNCEDLYRICS tags. Never touches the network.
 */
@Singleton
class LyricsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun load(song: Song): Lyrics? = withContext(Dispatchers.IO) {
        runCatching { loadSidecar(song) }.getOrNull()
            ?: runCatching { loadEmbedded(song) }.getOrNull()
    }

    private fun loadSidecar(song: Song): Lyrics? {
        val uri = Uri.parse(song.uri)
        val uris = buildList {
            if (uri.scheme == "file") {
                val file = uri.path?.let(::File) ?: return@buildList
                val base = file.name.substringBeforeLast('.', file.name)
                add(Uri.fromFile(File(file.parentFile, "$base.lrc")))
            } else {
                findSiblingLrc(uri)?.let(::add)
            }
        }
        for (lrcUri in uris) {
            if (lrcUri.scheme == "file" && !File(lrcUri.path ?: "").isFile) continue
            val bytes = openBytes(lrcUri, MAX_SIDECAR_BYTES) ?: continue
            val text = decodeText(bytes)
            LyricsParser.parse(text)?.let { return it }
        }
        return null
    }

    private fun findSiblingLrc(documentUri: Uri): Uri? {
        val displayName = queryDisplayName(documentUri) ?: return null
        val base = displayName.substringBeforeLast('.', displayName)
        val docId = runCatching { DocumentsContract.getDocumentId(documentUri) }.getOrNull() ?: return null
        val parentId = docId.substringBeforeLast('/', missingDelimiterValue = "")
        if (parentId.isEmpty()) return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(documentUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (name.equals("$base.lrc", ignoreCase = true)) {
                        val childId = cursor.getString(0) ?: return null
                        return DocumentsContract.buildDocumentUriUsingTree(documentUri, childId)
                    }
                }
            }
        }
        return null
    }

    private fun queryDisplayName(documentUri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return runCatching {
            context.contentResolver.query(documentUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun loadEmbedded(song: Song): Lyrics? {
        val bytes = openBytes(Uri.parse(song.uri), MAX_EMBEDDED_BYTES) ?: return null
        if (bytes.size >= 10 && String(bytes, 0, 3, Charsets.US_ASCII) == "ID3") {
            return LyricsParser.parseId3(bytes)
        }
        if (bytes.size >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "fLaC") {
            return parseFlacComments(bytes)
        }
        return parseOggComments(bytes)
    }

    private fun parseFlacComments(bytes: ByteArray): Lyrics? {
        var offset = 4
        while (offset + 4 <= bytes.size) {
            val header = bytes[offset].toInt() and 0xFF
            val isLast = header and 0x80 != 0
            val type = header and 0x7F
            val length = ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
            val start = offset + 4
            val end = (start + length).coerceAtMost(bytes.size)
            if (type == 4 && end > start) {
                val comments = ReplayGainTags.parseVorbisComments(bytes.copyOfRange(start, end))
                LyricsParser.fromVorbisTags(comments)?.let { return it }
            }
            if (isLast) break
            offset = end
        }
        return null
    }

    private fun parseOggComments(bytes: ByteArray): Lyrics? {
        val vorbis = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val opus = "OpusTags".toByteArray(Charsets.US_ASCII)
        for (marker in listOf(vorbis, opus)) {
            val index = indexOf(bytes, marker)
            if (index < 0) continue
            val start = index + marker.size
            if (start >= bytes.size) continue
            val comments = ReplayGainTags.parseVorbisComments(bytes.copyOfRange(start, bytes.size))
            LyricsParser.fromVorbisTags(comments)?.let { return it }
        }
        return null
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun openBytes(uri: Uri, limit: Int): ByteArray? {
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull() ?: return null
        return input.use { readUpTo(it, limit) }
    }

    private fun readUpTo(input: InputStream, limit: Int): ByteArray {
        val buffer = ByteArray(limit)
        var total = 0
        while (total < limit) {
            val count = input.read(buffer, total, limit - total)
            if (count < 0) break
            total += count
        }
        return buffer.copyOf(total)
    }

    private fun decodeText(bytes: ByteArray): String = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
            String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        else -> String(bytes, Charsets.UTF_8)
    }

    private companion object {
        const val MAX_SIDECAR_BYTES = 512 * 1024
        const val MAX_EMBEDDED_BYTES = 2 * 1024 * 1024
    }
}
