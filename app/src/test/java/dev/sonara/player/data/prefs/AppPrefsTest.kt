package dev.sonara.player.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPrefsTest {
    @Test
    fun `profile defaults keep onboarding pending and sound defaults on`() {
        val prefs = AppPrefs()
        assertEquals("", prefs.userName)
        assertTrue(prefs.preferredStyles.isEmpty())
        assertFalse(prefs.onboardingCompleted)
        assertTrue(prefs.eqEnabled)
        assertTrue(prefs.normalizationEnabled)
        assertFalse(prefs.aiEnabled)
    }

    @Test
    fun `normalizeName trims and caps the stored name`() {
        assertEquals("Saad", AppPrefs.normalizeName("  Saad  "))
        assertEquals("", AppPrefs.normalizeName("   "))
        assertEquals(40, AppPrefs.normalizeName("a".repeat(60)).length)
        assertEquals("a".repeat(40), AppPrefs.normalizeName("a".repeat(40)))
    }

    @Test
    fun `normalizeStyles trims and drops blank entries`() {
        assertEquals(setOf("Rock", "Jazz"), AppPrefs.normalizeStyles(setOf(" Rock ", "Jazz", "  ", "")))
        assertTrue(AppPrefs.normalizeStyles(emptySet()).isEmpty())
    }
}
