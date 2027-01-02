package dev.sonara.player.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackServiceAccessTest {

    @Test
    fun `own package controller is accepted regardless of trust flag`() {
        assertTrue(isControllerAllowed("dev.sonara.player", "dev.sonara.player", trusted = false))
        assertTrue(isControllerAllowed("dev.sonara.player", "dev.sonara.player", trusted = true))
    }

    @Test
    fun `foreign controller is accepted only when Media3 marks it trusted`() {
        assertTrue(isControllerAllowed("dev.sonara.player", "com.android.systemui", trusted = true))
        assertFalse(isControllerAllowed("dev.sonara.player", "com.example.other", trusted = false))
    }
}
