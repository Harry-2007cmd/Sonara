package dev.sonara.player.appearance

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class WallpaperPolicyTest {
    @Test
    fun `allowed mime types are strict per wallpaper kind`() {
        assertTrue(WallpaperPolicy.isAllowedMime("image/jpeg", WallpaperKind.STATIC))
        assertTrue(WallpaperPolicy.isAllowedMime("IMAGE/PNG", WallpaperKind.STATIC))
        assertTrue(WallpaperPolicy.isAllowedMime("image/webp", WallpaperKind.STATIC))
        assertTrue(WallpaperPolicy.isAllowedMime("video/mp4", WallpaperKind.LIVE))
        assertTrue(WallpaperPolicy.isAllowedMime("video/webm", WallpaperKind.LIVE))

        assertFalse(WallpaperPolicy.isAllowedMime("image/gif", WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.isAllowedMime("video/mp4", WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.isAllowedMime("image/png", WallpaperKind.LIVE))
        assertFalse(WallpaperPolicy.isAllowedMime(null, WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.isAllowedMime("image/png", WallpaperKind.THREE_D))
        assertFalse(WallpaperPolicy.isAllowedMime("application/octet-stream", WallpaperKind.LIVE))
    }

    @Test
    fun `extensions and custom filenames are deterministic and safe`() {
        assertEquals("jpg", WallpaperPolicy.extensionFor("image/jpeg"))
        assertEquals("png", WallpaperPolicy.extensionFor(" image/png "))
        assertEquals("mp4", WallpaperPolicy.extensionFor("video/mp4"))
        assertNull(WallpaperPolicy.extensionFor("image/svg+xml"))

        assertEquals("custom_static.png", WallpaperPolicy.customFileName(WallpaperKind.STATIC, "image/png"))
        assertEquals("custom_live.webm", WallpaperPolicy.customFileName(WallpaperKind.LIVE, "video/webm"))
        assertNull(WallpaperPolicy.customFileName(WallpaperKind.STATIC, "video/mp4"))
        assertNull(WallpaperPolicy.customFileName(WallpaperKind.THREE_D, "image/png"))

        assertTrue(WallpaperPolicy.isCustomFileForKind("custom_static.webp", WallpaperKind.STATIC))
        assertTrue(WallpaperPolicy.isCustomFileForKind("custom_live.mp4", WallpaperKind.LIVE))
        assertFalse(WallpaperPolicy.isCustomFileForKind("custom_static.mp4", WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.isCustomFileForKind("../custom_static.jpg", WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.isCustomFileForKind("custom_live.mp4", WallpaperKind.STATIC))
    }

    @Test
    fun `size limits match kind and reject empty or oversized files`() {
        assertEquals(20L * 1024 * 1024, WallpaperPolicy.maxBytes(WallpaperKind.STATIC))
        assertEquals(60L * 1024 * 1024, WallpaperPolicy.maxBytes(WallpaperKind.LIVE))
        assertEquals(0L, WallpaperPolicy.maxBytes(WallpaperKind.THREE_D))
        assertTrue(WallpaperPolicy.validateSize(1, WallpaperKind.STATIC))
        assertTrue(WallpaperPolicy.validateSize(WallpaperPolicy.MAX_STATIC_BYTES, WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.validateSize(0, WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.validateSize(WallpaperPolicy.MAX_STATIC_BYTES + 1, WallpaperKind.STATIC))
        assertFalse(WallpaperPolicy.validateSize(WallpaperPolicy.MAX_LIVE_BYTES + 1, WallpaperKind.LIVE))
    }

    @Test
    fun `image dimension policy rejects invalid and decompression bomb sizes`() {
        assertTrue(WallpaperPolicy.validateImageDimensions(1080, 2400))
        assertTrue(WallpaperPolicy.validateImageDimensions(8192, 4882))
        assertFalse(WallpaperPolicy.validateImageDimensions(0, 100))
        assertFalse(WallpaperPolicy.validateImageDimensions(-1, 100))
        assertFalse(WallpaperPolicy.validateImageDimensions(8193, 100))
        assertFalse(WallpaperPolicy.validateImageDimensions(10_000, 10_000))
        assertFalse(WallpaperPolicy.validateImageDimensions(8192, 5000))
    }

    @Test
    fun `copyWithLimit copies exact bytes and enforces limit`() {
        val data = ByteArray(10_000) { (it % 251).toByte() }
        val output = ByteArrayOutputStream()
        val written = WallpaperPolicy.copyWithLimit(ByteArrayInputStream(data), output, maxBytes = 10_000, bufferSize = 1024)
        assertEquals(10_000L, written)
        assertArrayEquals(data, output.toByteArray())

        val tooLarge = ByteArrayOutputStream()
        assertThrows(WallpaperTooLargeException::class.java) {
            WallpaperPolicy.copyWithLimit(ByteArrayInputStream(data), tooLarge, maxBytes = 9_999, bufferSize = 1024)
        }
        assertTrue(tooLarge.size() <= 9_999)
    }

    @Test
    fun `color math produces expected luminance and blending`() {
        assertEquals(21.0, ColorMath.contrastRatio(0xFFFFFFFF, 0xFF000000), 0.001)
        assertEquals(1.0, ColorMath.contrastRatio(0xFF336699, 0xFF336699), 0.001)
        assertEquals(0xFF808080, ColorMath.mix(0xFF000000, 0xFFFFFFFF, 0.5f))
        assertEquals(0xFF808080, ColorMath.composite(0xFFFFFFFF, 0.5f, 0xFF000000))
    }
}
