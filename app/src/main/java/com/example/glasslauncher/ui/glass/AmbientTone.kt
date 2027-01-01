package com.example.glasslauncher.ui.glass

import androidx.compose.ui.graphics.Color
import java.util.Calendar

/**
 * Computes a restrained, luxury time-of-day ambient tint for glass surfaces:
 * - Dawn (5–8): cool slate mist
 * - Day (9–16): clean neutral translucent
 * - Sunset (17–20): subtle warm bronze
 * - Night (21–4): deep obsidian graphite
 */
object AmbientTone {
    fun glassTint(dark: Boolean, hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Color {
        if (!dark) {
            return when (hourOfDay) {
                in 5..8 -> Color(0xFFEEF2F7).copy(alpha = 0.24f)
                in 17..20 -> Color(0xFFF6EFE8).copy(alpha = 0.24f)
                else -> Color.White.copy(alpha = 0.22f)
            }
        }
        return when (hourOfDay) {
            in 5..8 -> Color(0xFF101822).copy(alpha = 0.42f)
            in 9..16 -> Color(0xFF141518).copy(alpha = 0.36f)
            in 17..20 -> Color(0xFF1F1612).copy(alpha = 0.42f)
            else -> Color(0xFF0A0B0E).copy(alpha = 0.50f)
        }
    }

    fun label(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when (hourOfDay) {
        in 5..8 -> "Dawn"
        in 9..16 -> "Day"
        in 17..20 -> "Sunset"
        else -> "Night"
    }
}
