package com.example.glasslauncher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp

/**
 * Hardware bezel press feedback: when a volume button is pressed inside the launcher,
 * pushes a subtle dark curve inward from the right screen edge beside the button.
 * [tick] increments on each key press; [isUp] selects upper (Vol+) vs lower (Vol-) position.
 */
@Composable
fun BezelPressFeedback(
    tick: Int,
    isUp: Boolean,
    modifier: Modifier = Modifier,
) {
    val depth = remember { Animatable(0f) }

    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        depth.snapTo(1f)
        depth.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 520f))
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val d = depth.value
        if (d <= 0.01f) return@Canvas
        val w = size.width
        val centerY = size.height * if (isUp) 0.30f else 0.38f
        val halfSpan = 56.dp.toPx()
        val bulge = 14.dp.toPx() * d

        val path = Path().apply {
            moveTo(w, centerY - halfSpan)
            cubicTo(
                w, centerY - halfSpan * 0.45f,
                w - bulge, centerY - halfSpan * 0.35f,
                w - bulge, centerY,
            )
            cubicTo(
                w - bulge, centerY + halfSpan * 0.35f,
                w, centerY + halfSpan * 0.45f,
                w, centerY + halfSpan,
            )
            close()
        }
        drawPath(path, Color.Black.copy(alpha = 0.85f * d))
    }
}
