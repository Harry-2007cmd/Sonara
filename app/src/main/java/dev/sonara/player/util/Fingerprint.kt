package dev.sonara.player.util

import java.security.MessageDigest

/** Stable identity for an indexed file: its document URI plus size and name. */
object Fingerprint {
    fun of(documentUri: String, sizeBytes: Long, displayName: String): String {
        val source = "$documentUri|$sizeBytes|$displayName"
        val bytes = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.take(40)
    }
}
