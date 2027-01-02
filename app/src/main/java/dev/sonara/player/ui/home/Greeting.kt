package dev.sonara.player.ui.home

import java.time.LocalTime

/** Time-of-day greeting for Home; the stored name is optional. */
fun greetingFor(hour: Int, name: String): String {
    val salutation = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val trimmed = name.trim()
    return if (trimmed.isEmpty()) salutation else "$salutation, $trimmed"
}

fun currentGreeting(name: String): String = greetingFor(LocalTime.now().hour, name)
