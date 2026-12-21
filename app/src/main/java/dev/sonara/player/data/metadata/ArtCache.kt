package dev.sonara.player.data.metadata

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Stores embedded album art in app-internal storage, keyed by the song fingerprint. */
class ArtCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val artDir: File
        get() = File(context.filesDir, "art")

    /** Writes art to filesDir/art/<fingerprint>.jpg and returns its absolute path, or null on failure. */
    fun save(fingerprint: String, bytes: ByteArray): String? {
        // Fingerprints are hex strings; reject anything that could escape the art directory.
        if (fingerprint.isBlank() || fingerprint.any { it == '/' || it == '\\' }) return null
        return try {
            val directory = artDir
            if (!directory.exists() && !directory.mkdirs()) return null
            val file = File(directory, "$fingerprint.jpg")
            if (file.exists() && file.length() == bytes.size.toLong()) return file.absolutePath
            file.writeBytes(bytes)
            file.absolutePath
        } catch (t: Throwable) {
            null
        }
    }

    /** Best-effort removal of cached artwork. */
    fun clear() {
        try {
            artDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(".jpg", ignoreCase = true)) file.delete()
            }
        } catch (t: Throwable) {
            // Nothing to do; the cache is disposable.
        }
    }
}
