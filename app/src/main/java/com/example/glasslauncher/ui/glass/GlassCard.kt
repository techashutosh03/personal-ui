package com.example.glasslauncher.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class GlassStyle(
    val tint: Color,
    val border: Color,
    val highlight: Color,
    val cornerRadius: Dp = 20.dp,
)

object GlassDefaults {
    /** dark = true -> dark-tinted glass for dark/busy wallpapers. */
    fun style(dark: Boolean, cornerRadius: Dp = 20.dp) = if (dark) {
        GlassStyle(
            tint = Color.Black.copy(alpha = 0.20f),
            border = Color.White.copy(alpha = 0.10f),
            highlight = Color.White.copy(alpha = 0.22f),
            cornerRadius = cornerRadius,
        )
    } else {
        GlassStyle(
            tint = Color.White.copy(alpha = 0.16f),
            border = Color.White.copy(alpha = 0.30f),
            highlight = Color.White.copy(alpha = 0.60f),
            cornerRadius = cornerRadius,
        )
    }
}

/**
 * Frosted panel: translucent tint + 1dp inner border that is brightest at the top edge
 * (simulated light source). Everything is cached; nothing allocates per frame.
 */
fun Modifier.glassCard(
    style: GlassStyle,
    shape: Shape = RoundedCornerShape(style.cornerRadius),
): Modifier = this
    .clip(shape)
    .background(style.tint)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        // Stroke is centred on the outline and the outer half is clipped away,
        // so 2dp drawn = 1dp visible, strictly inside the panel.
        val stroke = Stroke(width = 2.dp.toPx())
        val edge = Brush.verticalGradient(
            0.0f to style.highlight,
            0.35f to style.border,
            1.0f to style.border.copy(alpha = style.border.alpha * 0.5f),
        )
        onDrawWithContent {
            drawContent()
            drawOutline(outline = outline, brush = edge, style = stroke)
        }
    }
