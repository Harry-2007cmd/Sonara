package dev.sonara.player.appearance

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

class WallpaperImportException(userMessage: String) : Exception(userMessage)

/**
 * Copies user-selected wallpaper media into app-private no-backup storage. Nothing from a
 * content URI is rendered in place; files are validated and size-limited before use.
 */
@Singleton
class WallpaperStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val directory = File(context.noBackupFilesDir, "wallpapers").apply { mkdirs() }

    fun staticFile(): File? = findFile(WallpaperKind.STATIC)

    fun liveFile(): File? = findFile(WallpaperKind.LIVE)

    fun hasStatic(): Boolean = staticFile() != null

    fun hasLive(): Boolean = liveFile() != null

    suspend fun importStatic(uri: Uri): File = withContext(Dispatchers.IO) {
        import(uri, WallpaperKind.STATIC)
    }

    suspend fun importLive(uri: Uri): File = withContext(Dispatchers.IO) {
        import(uri, WallpaperKind.LIVE)
    }

    suspend fun remove(kind: WallpaperKind) = withContext(Dispatchers.IO) {
        val prefix = WallpaperPolicy.prefixFor(kind) ?: return@withContext
        directory.listFiles()
            ?.filter { it.name.startsWith("$prefix.") }
            ?.forEach { it.delete() }
        Unit
    }

    private fun import(uri: Uri, kind: WallpaperKind): File {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.trim()?.lowercase()
        if (!WallpaperPolicy.isAllowedMime(mime, kind)) {
            val expected = when (kind) {
                WallpaperKind.STATIC -> "JPG, PNG or WebP image"
                WallpaperKind.LIVE -> "MP4 or WebM video"
                WallpaperKind.THREE_D -> "unsupported"
            }
            throw WallpaperImportException("Choose a $expected")
        }
        val fileName = WallpaperPolicy.customFileName(kind, mime)
            ?: throw WallpaperImportException("Unsupported file type")

        directory.mkdirs()
        val temp = File.createTempFile("import_", ".tmp", directory)
        try {
            val input = resolver.openInputStream(uri)
                ?: throw WallpaperImportException("Could not open the selected file")
            input.use { source ->
                FileOutputStream(temp).use { target ->
                    try {
                        WallpaperPolicy.copyWithLimit(source, target, WallpaperPolicy.maxBytes(kind))
                    } catch (_: WallpaperTooLargeException) {
                        val limitMb = WallpaperPolicy.maxBytes(kind) / (1024 * 1024)
                        throw WallpaperImportException("File is too large (limit ${limitMb} MB)")
                    }
                }
            }
            if (!WallpaperPolicy.validateSize(temp.length(), kind)) {
                throw WallpaperImportException("File is empty or too large")
            }
            when (kind) {
                WallpaperKind.STATIC -> validateImage(temp)
                WallpaperKind.LIVE -> validateVideo(temp)
                WallpaperKind.THREE_D -> throw WallpaperImportException("3D import is not supported")
            }
            val prefix = WallpaperPolicy.prefixFor(kind) ?: throw WallpaperImportException("Unsupported wallpaper type")
            directory.listFiles()
                ?.filter { it.name.startsWith("$prefix.") }
                ?.forEach { it.delete() }
            val target = File(directory, fileName)
            if (!temp.renameTo(target)) {
                throw WallpaperImportException("Could not save the selected file")
            }
            return target
        } catch (error: WallpaperImportException) {
            temp.delete()
            throw error
        } catch (_: Exception) {
            temp.delete()
            throw WallpaperImportException("Could not import the selected file")
        }
    }

    private fun validateImage(file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (!WallpaperPolicy.validateImageDimensions(options.outWidth, options.outHeight)) {
            throw WallpaperImportException("Image is invalid or too large to use as a wallpaper")
        }
    }

    private fun validateVideo(file: File) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var hasVideo = false
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    hasVideo = true
                    break
                }
            }
            if (!hasVideo) {
                throw WallpaperImportException("The selected file has no playable video track")
            }
        } catch (error: WallpaperImportException) {
            throw error
        } catch (_: Exception) {
            throw WallpaperImportException("The selected video could not be read")
        } finally {
            extractor.release()
        }
    }

    private fun findFile(kind: WallpaperKind): File? {
        val prefix = WallpaperPolicy.prefixFor(kind) ?: return null
        return directory.listFiles()
            ?.firstOrNull { it.isFile && WallpaperPolicy.isCustomFileForKind(it.name, kind) && it.name.startsWith("$prefix.") }
            ?.takeIf { it.exists() && it.length() > 0 }
    }
}
