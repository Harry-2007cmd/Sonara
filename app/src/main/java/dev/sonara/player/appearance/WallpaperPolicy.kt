package dev.sonara.player.appearance

import java.io.InputStream
import java.io.OutputStream

class WallpaperTooLargeException : Exception("Wallpaper file is too large")

/** Pure validation and stream-copy rules for user-imported wallpapers. */
object WallpaperPolicy {
    const val MAX_STATIC_BYTES: Long = 20L * 1024 * 1024
    const val MAX_LIVE_BYTES: Long = 60L * 1024 * 1024
    const val MAX_IMAGE_DIMENSION: Int = 8192
    const val MAX_IMAGE_PIXELS: Long = 40_000_000L

    private val staticMimes = setOf("image/jpeg", "image/png", "image/webp")
    private val liveMimes = setOf("video/mp4", "video/webm")

    fun maxBytes(kind: WallpaperKind): Long = when (kind) {
        WallpaperKind.STATIC -> MAX_STATIC_BYTES
        WallpaperKind.LIVE -> MAX_LIVE_BYTES
        WallpaperKind.THREE_D -> 0L
    }

    fun isAllowedMime(mime: String?, kind: WallpaperKind): Boolean {
        val normalized = mime?.trim()?.lowercase().orEmpty()
        return when (kind) {
            WallpaperKind.STATIC -> normalized in staticMimes
            WallpaperKind.LIVE -> normalized in liveMimes
            WallpaperKind.THREE_D -> false
        }
    }

    fun extensionFor(mime: String?): String? = when (mime?.trim()?.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        else -> null
    }

    fun prefixFor(kind: WallpaperKind): String? = when (kind) {
        WallpaperKind.STATIC -> WallpaperCatalog.CUSTOM_STATIC_ID
        WallpaperKind.LIVE -> WallpaperCatalog.CUSTOM_LIVE_ID
        WallpaperKind.THREE_D -> null
    }

    fun customFileName(kind: WallpaperKind, mime: String?): String? {
        if (!isAllowedMime(mime, kind)) return null
        val prefix = prefixFor(kind) ?: return null
        val extension = extensionFor(mime) ?: return null
        return "$prefix.$extension"
    }

    fun isCustomFileForKind(fileName: String, kind: WallpaperKind): Boolean {
        val prefix = prefixFor(kind) ?: return false
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        val allowedExtensions = when (kind) {
            WallpaperKind.STATIC -> setOf("jpg", "png", "webp")
            WallpaperKind.LIVE -> setOf("mp4", "webm")
            WallpaperKind.THREE_D -> emptySet()
        }
        return fileName.substringBefore('.') == prefix && extension in allowedExtensions
    }

    fun validateSize(byteCount: Long, kind: WallpaperKind): Boolean =
        byteCount > 0 && byteCount <= maxBytes(kind)

    fun validateImageDimensions(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        if (width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) return false
        return width.toLong() * height.toLong() <= MAX_IMAGE_PIXELS
    }

    /**
     * Copies [input] to [output] while enforcing [maxBytes]. Throws [WallpaperTooLargeException]
     * as soon as the limit is crossed; the caller is responsible for deleting any partial output.
     */
    fun copyWithLimit(input: InputStream, output: OutputStream, maxBytes: Long, bufferSize: Int = 64 * 1024): Long {
        require(maxBytes > 0) { "maxBytes must be positive" }
        val buffer = ByteArray(bufferSize.coerceAtLeast(1024))
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) throw WallpaperTooLargeException()
            output.write(buffer, 0, read)
        }
        return total
    }
}
