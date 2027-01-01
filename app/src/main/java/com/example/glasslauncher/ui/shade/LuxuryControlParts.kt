package com.example.glasslauncher.ui.shade

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Luxury vertical glass cylinder slider matching the Control Center mockup:
 * - Graduated tick marks along the right inner edge for Brightness
 * - Delicate champagne-gold liquid wave crest for Media Volume
 */
@Composable
fun LuxuryCylinderSlider(
    icon: ShadeIcon,
    value: Float,
    showTicks: Boolean,
    showWave: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 1f)
    val percentText = "${(clamped * 100).roundToInt()}%"

    Box(
        modifier = modifier
            .height(176.dp)
            .clip(RoundedCornerShape(28.dp))
            .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 28.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onValueChange((1f - offset.y / h).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onValueChange((1f - change.position.y / h).coerceIn(0f, 1f))
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val fillH = (h * clamped).coerceIn(0f, h)
            val surfaceY = h - fillH

            // Soft champagne liquid fill rising from the bottom
            if (fillH > 0f) {
                val fillBrush = if (showTicks) {
                    Brush.verticalGradient(
                        colors = listOf(
                            LuxuryTheme.Gold.copy(alpha = 0.88f),
                            LuxuryTheme.GoldMuted.copy(alpha = 0.56f),
                            LuxuryTheme.ObsidianSurface.copy(alpha = 0.55f),
                        ),
                        startY = surfaceY,
                        endY = h,
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            LuxuryTheme.TextPrimary.copy(alpha = 0.36f),
                            LuxuryTheme.GoldMuted.copy(alpha = 0.24f),
                            LuxuryTheme.ObsidianSurface.copy(alpha = 0.45f),
                        ),
                        startY = surfaceY,
                        endY = h,
                    )
                }
                drawRoundRect(
                    brush = fillBrush,
                    topLeft = Offset(0f, surfaceY),
                    size = Size(w, fillH),
                    cornerRadius = CornerRadius(26.dp.toPx()),
                )

                // Top crisp hairline crest
                if (!showWave) {
                    drawLine(
                        color = LuxuryTheme.TextPrimary.copy(alpha = 0.85f),
                        start = Offset(8.dp.toPx(), surfaceY),
                        end = Offset(w - 8.dp.toPx(), surfaceY),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Optional smooth wave crest for the Volume cylinder
            if (showWave) {
                val waveY = surfaceY.coerceIn(28.dp.toPx(), h - 28.dp.toPx())
                for (layer in 0..1) {
                    val path = Path()
                    val amp = if (layer == 0) 6.dp.toPx() else 3.5.dp.toPx()
                    val phase = if (layer == 0) 0f else 1.4f
                    for (xPx in 0..w.toInt() step 4) {
                        val t = xPx / w.coerceAtLeast(1f)
                        val y = waveY + sin(t * 2f * PI + phase).toFloat() * amp
                        if (xPx == 0) path.moveTo(xPx.toFloat(), y) else path.lineTo(xPx.toFloat(), y)
                    }
                    drawPath(
                        path = path,
                        color = LuxuryTheme.Gold.copy(alpha = if (layer == 0) 0.9f else 0.45f),
                        style = Stroke(width = if (layer == 0) 1.6.dp.toPx() else 1.dp.toPx()),
                    )
                }
            }

            // Graduated ruler ticks along right inner edge for Brightness cylinder
            if (showTicks) {
                val rightX = w - 10.dp.toPx()
                for (i in 1..9) {
                    val ty = h - (h * (i / 10f))
                    val major = i % 2 == 0
                    val len = if (major) 8.dp.toPx() else 4.dp.toPx()
                    drawLine(
                        color = LuxuryTheme.TextPrimary.copy(alpha = if (major) 0.55f else 0.28f),
                        start = Offset(rightX - len, ty),
                        end = Offset(rightX, ty),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Subtle inner vertical glass specular highlight on left edge
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(8.dp.toPx(), 18.dp.toPx()),
                end = Offset(8.dp.toPx(), h - 18.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Top icon
        ShadeLineIcon(
            icon = icon,
            tint = if (clamped > 0.85f) LuxuryTheme.ObsidianDeep else LuxuryTheme.TextPrimary,
            size = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
        )

        // Bottom percentage
        BasicText(
            text = percentText,
            style = TextStyle(
                color = LuxuryTheme.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        )
    }
}

/** Pill toggle with circular champagne-gold icon badge matching the 2x2 Connectivity Hub. */
@Composable
fun LuxuryCapsuleToggle(
    icon: ShadeIcon,
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(56.dp)
            .glassCard(
                if (active) LuxuryTheme.CardGlass.copy(cornerRadius = 28.dp, border = LuxuryTheme.GoldBorderStrong)
                else LuxuryTheme.PillGlass.copy(cornerRadius = 28.dp),
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (active) LuxuryTheme.Gold else LuxuryTheme.ObsidianSurface),
                contentAlignment = Alignment.Center,
            ) {
                ShadeLineIcon(
                    icon = icon,
                    tint = if (active) LuxuryTheme.ObsidianDeep else LuxuryTheme.Gold,
                    size = 18.dp,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                BasicText(
                    text = title,
                    style = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = subtitle,
                    style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 10.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Compact rounded-square quick tile for the bottom horizontal strip. */
@Composable
fun LuxuryMiniSquareTile(
    icon: ShadeIcon,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Pressable(
            onClick = onClick,
            pressedScale = 0.9f,
            modifier = Modifier
                .size(48.dp)
                .glassCard(
                    if (active) LuxuryTheme.GoldActiveGlass.copy(cornerRadius = 14.dp)
                    else LuxuryTheme.CardGlass.copy(cornerRadius = 14.dp),
                ),
        ) {
            ShadeLineIcon(
                icon = icon,
                tint = if (active) LuxuryTheme.ObsidianDeep else LuxuryTheme.Gold,
                size = 20.dp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        BasicText(
            text = label,
            style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 10.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
