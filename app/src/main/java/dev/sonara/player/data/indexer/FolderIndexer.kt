package dev.sonara.player.data.indexer

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.data.metadata.MetadataReader
import dev.sonara.player.data.model.IndexResult
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.data.repository.MusicRepository
import dev.sonara.player.util.Fingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Walks the saved SAF trees, indexes new audio files and re-marks known files as present. */
class FolderIndexer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences,
    private val repository: MusicRepository,
    private val metadataReader: MetadataReader,
) {
    suspend fun index(): IndexResult = withContext(Dispatchers.IO) {
        var discovered = 0
        var inserted = 0
        var skipped = 0
        var failed = 0

        val treeUris = runCatching { prefs.prefs.first().treeUris }.getOrDefault(emptySet())
        val existing = runCatching { repository.allFingerprints().toHashSet() }
            .getOrElse { HashSet<String>() }
        val hiddenUris = runCatching { repository.hiddenUris().toHashSet() }
            .getOrElse { HashSet<String>() }
        val seen = HashSet<String>()
        val pending = ArrayList<Song>()

        for (uriString in treeUris) {
            val treeUri = try {
                Uri.parse(uriString)
            } catch (t: Throwable) {
                continue
            }
            val root = try {
                DocumentFile.fromTreeUri(context, treeUri)
            } catch (e: SecurityException) {
                continue // This tree's persisted permission has been revoked.
            } catch (t: Throwable) {
                continue
            } ?: continue

            // relativePath starts at the tree root and ends with the file's containing folder.
            val treeName = root.name ?: treeUri.lastPathSegment ?: DEFAULT_TREE_NAME
            val audioFiles = collectAudioFiles(root, treeName)

            for (entry in audioFiles) {
                discovered++
                try {
                    val documentUri = entry.file.uri.toString()
                    val displayName = entry.file.name
                        ?: entry.file.uri.lastPathSegment
                        ?: UNKNOWN_NAME
                    val sizeBytes = entry.file.length()
                    val fingerprint = Fingerprint.of(documentUri, sizeBytes, displayName)
                    seen.add(fingerprint)

                    if (fingerprint in existing || documentUri in hiddenUris) {
                        skipped++
                    } else {
                        pending.add(
                            metadataReader.read(
                                documentUri = documentUri,
                                displayName = displayName,
                                relativePath = entry.relativePath,
                                mimeType = entry.file.type,
                                sizeBytes = sizeBytes,
                                fingerprint = fingerprint,
                            ),
                        )
                    }
                } catch (e: SecurityException) {
                    failed++
                } catch (t: Throwable) {
                    failed++
                }
            }
        }

        for (batch in pending.chunked(BATCH_SIZE)) {
            try {
                repository.upsertSongs(batch)
                inserted += batch.size
            } catch (t: Throwable) {
                failed += batch.size
            }
        }

        try {
            repository.markPresent(seen.toList())
        } catch (t: Throwable) {
            failed++
        }

        IndexResult(
            discovered = discovered,
            inserted = inserted,
            updated = 0,
            skipped = skipped,
            failed = failed,
        )
    }

    private fun collectAudioFiles(root: DocumentFile, treeName: String): List<AudioFile> {
        val result = ArrayList<AudioFile>()
        val stack = ArrayDeque<Pair<DocumentFile, List<String>>>()
        stack.addLast(root to listOf(treeName))

        while (stack.isNotEmpty()) {
            val (directory, segments) = stack.removeLast()
            val children = try {
                directory.listFiles()
            } catch (e: SecurityException) {
                continue
            } catch (t: Throwable) {
                continue
            }

            for (child in children) {
                val name = child.name
                if (child.isDirectory) {
                    if (name?.equals(NOMEDIA, ignoreCase = true) == true) continue
                    val nextSegments = if (name.isNullOrBlank()) segments else segments + name
                    stack.addLast(child to nextSegments)
                } else if (isAudioFile(child, name)) {
                    result.add(AudioFile(child, segments.joinToString("/")))
                }
            }
        }
        return result
    }

    private fun isAudioFile(file: DocumentFile, name: String?): Boolean {
        val type = try { file.type } catch (t: Throwable) { null }
        if (type?.startsWith("audio/", ignoreCase = true) == true) return true
        val extension = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return extension in AUDIO_EXTENSIONS
    }

    private data class AudioFile(
        val file: DocumentFile,
        /** Tree-root-to-folder path, excluding the file name. */
        val relativePath: String,
    )

    private companion object {
        const val BATCH_SIZE = 100
        const val NOMEDIA = ".nomedia"
        const val UNKNOWN_NAME = "unknown"
        const val DEFAULT_TREE_NAME = "Music"
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "oga")
    }
}
