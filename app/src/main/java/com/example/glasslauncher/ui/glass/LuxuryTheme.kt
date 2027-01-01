package com.example.glasslauncher.ui.glass

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Centralized Obsidian Navy & Champagne Gold palette matching the Luxury Edition design.
 * Zero neon, zero purple gradients — calm dark surfaces with restrained gold hairlines.
 */
object LuxuryTheme {
    val ObsidianDeep = Color(0xFF0B0E16)
    val ObsidianMid = Color(0xFF141925)
    val ObsidianSurface = Color(0xFF1A202D)
    val CardFill = Color(0xCC181D28)        // 80% dark frosted obsidian
    val CardFillSoft = Color(0xAA161B26)    // 66% softer frosted surface
    val Gold = Color(0xFFD9BC96)            // Primary champagne gold accent
    val GoldMuted = Color(0xFF9F896C)       // Secondary muted gold
    val GoldBorder = Color(0x55D9BC96)      // Subtle 33% hairline gold border
    val GoldBorderStrong = Color(0x99D9BC96)
    val TextPrimary = Color(0xFFF6EFE6)     // Warm ivory (high contrast on obsidian)
    val TextSecondary = Color(0xFFB5A999)
    val TextMuted = Color(0xFF7D7469)

    val BackgroundBrush = Brush.verticalGradient(
        colors = listOf(ObsidianDeep, ObsidianMid, Color(0xFF101521)),
    )

    val CardGlass = GlassStyle(
        tint = CardFill,
        border = GoldBorder,
        highlight = Gold.copy(alpha = 0.28f),
        cornerRadius = 20.dp,
    )

    val PillGlass = GlassStyle(
        tint = CardFillSoft,
        border = GoldBorder,
        highlight = Gold.copy(alpha = 0.22f),
        cornerRadius = 20.dp,
    )

    val GoldActiveGlass = GlassStyle(
        tint = Gold,
        border = Color(0xFFEBD4B6),
        highlight = Color.White.copy(alpha = 0.45f),
        cornerRadius = 20.dp,
    )
}
