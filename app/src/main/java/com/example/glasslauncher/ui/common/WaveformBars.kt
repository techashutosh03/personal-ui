package com.example.glasslauncher.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Minimal monochrome live waveform micro-bars (no neon/glow) synced to playback state.
 * Stops animating completely when [playing] is false to save CPU and battery.
 */
@Composable
fun WaveformBars(
    playing: Boolean,
    color: Color = Color.White,
    modifier: Modifier = Modifier.size(width = 14.dp, height = 12.dp),
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val b0 = if (playing) transition.animateFloat(0.28f, 0.95f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "b0").value else 0.3f
    val b1 = if (playing) transition.animateFloat(0.9f, 0.25f, infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse), label = "b1").value else 0.55f
    val b2 = if (playing) transition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse), label = "b2").value else 0.4f
    val b3 = if (playing) transition.animateFloat(0.8f, 0.3f, infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse), label = "b3").value else 0.3f

    Canvas(modifier = modifier) {
        val bars = floatArrayOf(b0, b1, b2, b3)
        val gap = size.width * 0.12f
        val barW = (size.width - gap * 3f) / 4f
        val r = CornerRadius(barW / 2f, barW / 2f)
        for (i in bars.indices) {
            val h = (size.height * bars[i]).coerceAtLeast(barW)
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barW + gap), (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = r,
            )
        }
    }
}
