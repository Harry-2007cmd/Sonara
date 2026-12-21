package dev.sonara.player.data.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.data.model.Song
import dev.sonara.player.util.Fingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Reads tags from a SAF document URI, falling back to the filename and then folder names. */
class MetadataReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val artCache: ArtCache,
    private val id3Reader: Id3Reader,
) {
    suspend fun read(
        documentUri: String,
        displayName: String,
        relativePath: String,
        mimeType: String?,
        sizeBytes: Long,
        fingerprint: String? = null,
    ): Song = withContext(Dispatchers.IO) {
        val effectiveFingerprint = fingerprint ?: runCatching {
            Fingerprint.of(documentUri, sizeBytes, displayName)
        }.getOrElse { "$documentUri|$sizeBytes|$displayName" }
        try {
            readSong(documentUri, displayName, relativePath, mimeType, sizeBytes, effectiveFingerprint)
        } catch (t: Throwable) {
            // Last resort: always hand back a usable, playable song.
            Song(
                id = 0,
                uri = documentUri,
                title = displayName.ifBlank { UNKNOWN_TITLE },
                artist = UNKNOWN_ARTIST,
                album = "",
                albumArtist = UNKNOWN_ARTIST,
                genre = "",
                year = null,
                trackNumber = null,
                durationMs = 0L,
                sizeBytes = sizeBytes,
                dateAdded = System.currentTimeMillis(),
                relativePath = relativePath,
                folderName = lastFolderName(relativePath),
                artPath = null,
                fingerprint = effectiveFingerprint,
                isPlayable = true,
                metadataSource = "filename",
            )
        }
    }

    private suspend fun readSong(
        documentUri: String,
        displayName: String,
        relativePath: String,
        mimeType: String?,
        sizeBytes: Long,
        fingerprint: String,
    ): Song {
        val folderName = lastFolderName(relativePath)
        val fallbackTitle = nameWithoutExtension(displayName, mimeType)
        val hints = folderHints(relativePath)

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var genre: String? = null
        var year: Int? = null
        var trackNumber: Int? = null
        var durationMs = 0L
        var artPath: String? = null
        var retrieverScore = 0
        var id3Score = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(documentUri))

            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).clean()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).clean()
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).clean()
            albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).clean()
            genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).clean()
            year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.trim()?.toIntOrNull()
            trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.trim()?.substringBefore('/')?.toIntOrNull()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

            retrieverScore = listOf(title, artist, album, albumArtist, genre).count { !it.isNullOrBlank() } +
                (if (year != null) 1 else 0) +
                (if (trackNumber != null) 1 else 0) +
                (if (durationMs > 0L) 1 else 0)

            val picture = retriever.embeddedPicture
            if (picture != null && picture.isNotEmpty()) artPath = artCache.save(fingerprint, picture)
        } catch (t: Throwable) {
            // Missing or unreadable tags are normal; fall through to the other sources.
        } finally {
            try {
                retriever.release()
            } catch (t: Throwable) {
                // Nothing else we can do; release is best-effort.
            }
        }

        // ID3 is only consulted for fields the platform retriever could not provide.
        val needsId3 = title.isNullOrBlank() || artist.isNullOrBlank() || album.isNullOrBlank() ||
            albumArtist.isNullOrBlank() || genre.isNullOrBlank() || year == null ||
            trackNumber == null || artPath == null
        val id3 = if (needsId3) {
            runCatching { id3Reader.read(documentUri, sizeBytes) }.getOrDefault(Id3Reader.Tags())
        } else {
            Id3Reader.Tags()
        }
        fun fill(current: String?, value: String?, assign: (String) -> Unit): String? {
            if (!current.isNullOrBlank()) return current
            if (!value.isNullOrBlank()) {
                assign(value)
                id3Score++
            }
            return value
        }
        title = fill(title, id3.title) { title = it }
        artist = fill(artist, id3.artist) { artist = it }
        album = fill(album, id3.album) { album = it }
        albumArtist = fill(albumArtist, id3.albumArtist) { albumArtist = it }
        genre = fill(genre, id3.genre) { genre = it }
        if (year == null && id3.year != null) {
            year = id3.year
            id3Score++
        }
        if (trackNumber == null && id3.trackNumber != null) {
            trackNumber = id3.trackNumber
            id3Score++
        }
        if (artPath == null && id3.artBytes != null) {
            artPath = artCache.save(fingerprint, id3.artBytes)
            id3Score++
        }

        val effectiveTitle = title ?: fallbackTitle.takeIf { it.isNotBlank() } ?: UNKNOWN_TITLE
        val effectiveArtist = artist ?: albumArtist ?: hints.artist ?: UNKNOWN_ARTIST
        val effectiveGenre = genre ?: hints.genre ?: ""

        val filenameScore = if (fallbackTitle.isNotBlank()) 1 else 0
        val folderScore = listOfNotNull(hints.artist, hints.genre).size
        val best = maxOf(retrieverScore, id3Score, filenameScore, folderScore)
        val source = when {
            retrieverScore == best && retrieverScore > 0 -> "retriever"
            id3Score == best && id3Score > 0 -> "id3"
            folderScore == best && folderScore > 0 -> "folder"
            else -> "filename"
        }

        return Song(
            id = 0,
            uri = documentUri,
            title = effectiveTitle,
            artist = effectiveArtist,
            album = album ?: "",
            albumArtist = albumArtist ?: effectiveArtist,
            genre = effectiveGenre,
            year = year,
            trackNumber = trackNumber,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateAdded = System.currentTimeMillis(),
            relativePath = relativePath,
            folderName = folderName,
            artPath = artPath,
            fingerprint = fingerprint,
            isPlayable = true,
            metadataSource = source,
        )
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun pathSegments(relativePath: String): List<String> =
        relativePath.split('/').map { it.trim() }.filter { it.isNotEmpty() && it != "." }

    private fun lastFolderName(relativePath: String): String =
        pathSegments(relativePath).lastOrNull() ?: UNKNOWN_FOLDER

    private fun nameWithoutExtension(displayName: String, mimeType: String?): String {
        val dot = displayName.lastIndexOf('.')
        if (dot > 0) return displayName.substring(0, dot).trim()
        // Some document providers omit the extension; use the MIME subtype when it is a suffix.
        val subtype = mimeType?.substringAfter('/', "")?.takeIf { it.isNotBlank() }
        if (!subtype.isNullOrBlank() && displayName.length > subtype.length &&
            displayName.endsWith(subtype, ignoreCase = true)
        ) {
            return displayName.dropLast(subtype.length).trim()
        }
        return displayName.trim()
    }

    private data class FolderHints(val artist: String?, val genre: String?)

    private fun folderHints(relativePath: String): FolderHints {
        val segments = pathSegments(relativePath)
        val genre = segments.firstOrNull { normalize(it) in GENRE_FOLDERS }
        val artist = segments.firstOrNull { normalize(it) !in GENERIC_FOLDERS }
        return FolderHints(artist, genre)
    }

    private fun normalize(value: String): String = value.lowercase().replace(NON_ALNUM, "")

    private companion object {
        const val UNKNOWN_TITLE = "Unknown Title"
        const val UNKNOWN_ARTIST = "Unknown Artist"
        const val UNKNOWN_FOLDER = "Unknown Folder"
        val NON_ALNUM = Regex("[^a-z0-9]")
        val GENRE_FOLDERS = setOf(
            "rock", "jazz", "hiphop", "classical", "pop", "electronic",
            "metal", "country", "blues", "folk", "ambient",
        )
        val GENERIC_FOLDERS = setOf(
            "music", "songs", "audio", "media", "download", "downloads",
            "sdcard", "storage", "playlist", "playlists",
        )
    }
}
