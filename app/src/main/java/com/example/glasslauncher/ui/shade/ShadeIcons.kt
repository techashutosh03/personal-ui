package com.example.glasslauncher.ui.shade

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ShadeIcon {
    Wifi,
    Bluetooth,
    Flashlight,
    Rotate,
    Volume,
    Lock,
    Brightness,
    Settings,
    Sliders,
    Close,
    Bell,
    StockShade,
}

/**
 * Unified 18dp / 1.5dp-stroke line icon set rendered via Canvas.
 * Avoids Material icon dependencies and emoji labels.
 */
@Composable
fun ShadeLineIcon(
    icon: ShadeIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (icon) {
            ShadeIcon.Wifi -> {
                drawArc(tint, 225f, 90f, false, Offset(w * 0.06f, h * 0.16f), Size(w * 0.88f, h * 0.88f), style = s)
                drawArc(tint, 225f, 90f, false, Offset(w * 0.23f, h * 0.36f), Size(w * 0.54f, h * 0.54f), style = s)
                drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.78f))
            }

            ShadeIcon.Bluetooth -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.30f)
                    lineTo(w * 0.72f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.72f, h * 0.32f)
                    lineTo(w * 0.28f, h * 0.70f)
                }
                drawPath(p, tint, style = s)
            }

            ShadeIcon.Flashlight -> {
                val body = Path().apply {
                    moveTo(w * 0.30f, h * 0.14f)
                    lineTo(w * 0.70f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.36f)
                    lineTo(w * 0.60f, h * 0.86f)
                    lineTo(w * 0.40f, h * 0.86f)
                    lineTo(w * 0.36f, h * 0.36f)
                    close()
                }
                drawPath(body, tint, style = s)
                drawLine(tint, Offset(w * 0.36f, h * 0.36f), Offset(w * 0.64f, h * 0.36f), strokeWidth = s.width)
                drawCircle(tint, radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.58f))
            }

            ShadeIcon.Rotate -> {
                drawArc(tint, 20f, 270f, false, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), style = s)
                val arrow = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.68f, h * 0.20f)
                    lineTo(w * 0.50f, h * 0.32f)
                }
                drawPath(arrow, tint, style = s)
            }

            ShadeIcon.Volume -> {
                val speaker = Path().apply {
                    moveTo(w * 0.14f, h * 0.38f)
                    lineTo(w * 0.34f, h * 0.38f)
                    lineTo(w * 0.56f, h * 0.20f)
                    lineTo(w * 0.56f, h * 0.80f)
                    lineTo(w * 0.34f, h * 0.62f)
                    lineTo(w * 0.14f, h * 0.62f)
                    close()
                }
                drawPath(speaker, tint, style = s)
                drawArc(tint, -45f, 90f, false, Offset(w * 0.44f, h * 0.30f), Size(w * 0.30f, h * 0.40f), style = s)
                drawArc(tint, -50f, 100f, false, Offset(w * 0.46f, h * 0.18f), Size(w * 0.44f, h * 0.64f), style = s)
            }

            ShadeIcon.Lock -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.20f, h * 0.44f),
                    size = Size(w * 0.60f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.10f),
                    style = s,
                )
                drawArc(
                    tint,
                    180f,
                    180f,
                    false,
                    Offset(w * 0.32f, h * 0.14f),
                    Size(w * 0.36f, h * 0.50f),
                    style = s,
                )
            }

            ShadeIcon.Brightness -> {
                val c = Offset(w * 0.5f, h * 0.5f)
                drawCircle(tint, radius = w * 0.20f, center = c, style = s)
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    drawLine(
                        tint,
                        Offset(c.x + dx * w * 0.30f, c.y + dy * h * 0.30f),
                        Offset(c.x + dx * w * 0.42f, c.y + dy * h * 0.42f),
                        strokeWidth = s.width,
                        cap = StrokeCap.Round,
                    )
                }
            }

            ShadeIcon.Settings -> {
                val c = Offset(w * 0.5f, h * 0.5f)
                drawCircle(tint, radius = w * 0.16f, center = c, style = s)
                drawCircle(tint, radius = w * 0.30f, center = c, style = s)
                for (i in 0 until 6) {
                    val a = i * (PI / 3.0)
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    drawLine(
                        tint,
                        Offset(c.x + dx * w * 0.32f, c.y + dy * h * 0.32f),
                        Offset(c.x + dx * w * 0.44f, c.y + dy * h * 0.44f),
                        strokeWidth = s.width,
                        cap = StrokeCap.Round,
                    )
                }
            }

            ShadeIcon.Sliders -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.84f, h * 0.30f), s.width, StrokeCap.Round)
                drawCircle(tint, w * 0.08f, Offset(w * 0.38f, h * 0.30f), style = s)
                drawLine(tint, Offset(w * 0.16f, h * 0.70f), Offset(w * 0.84f, h * 0.70f), s.width, StrokeCap.Round)
                drawCircle(tint, w * 0.08f, Offset(w * 0.64f, h * 0.70f), style = s)
            }

            ShadeIcon.Close -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), s.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), s.width, StrokeCap.Round)
            }

            ShadeIcon.Bell -> {
                val bell = Path().apply {
                    moveTo(w * 0.20f, h * 0.70f)
                    lineTo(w * 0.26f, h * 0.38f)
                    cubicTo(w * 0.28f, h * 0.14f, w * 0.72f, h * 0.14f, w * 0.74f, h * 0.38f)
                    lineTo(w * 0.80f, h * 0.70f)
                    close()
                }
                drawPath(bell, tint, style = s)
                drawArc(tint, 0f, 180f, false, Offset(w * 0.40f, h * 0.70f), Size(w * 0.20f, h * 0.16f), style = s)
            }

            ShadeIcon.StockShade -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.34f), Offset(w * 0.50f, h * 0.62f), s.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.78f, h * 0.34f), Offset(w * 0.50f, h * 0.62f), s.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.76f), Offset(w * 0.74f, h * 0.76f), s.width, StrokeCap.Round)
            }
        }
    }
}
