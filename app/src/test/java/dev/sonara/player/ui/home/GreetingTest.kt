package dev.sonara.player.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test
    fun `greeting changes by time of day and includes the trimmed name`() {
        assertEquals("Good morning, Saad", greetingFor(hour = 9, name = " Saad "))
        assertEquals("Good afternoon, Saad", greetingFor(hour = 14, name = "Saad"))
        assertEquals("Good evening, Saad", greetingFor(hour = 20, name = "Saad"))
    }

    @Test
    fun `blank name and edge hours fall back cleanly`() {
        assertEquals("Good morning", greetingFor(hour = 5, name = "   "))
        assertEquals("Good afternoon", greetingFor(hour = 12, name = ""))
        assertEquals("Good afternoon", greetingFor(hour = 16, name = ""))
        assertEquals("Good evening", greetingFor(hour = 17, name = ""))
        assertEquals("Good evening", greetingFor(hour = 2, name = ""))
    }
}
