package com.example.glasslauncher.ui.drawer

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlin.math.roundToInt

/**
 * Slim A–Z rail. Touch down or drag to scrub; the callback fires only when the letter
 * changes. Each letter owns an equal slot, so the y -> letter maths is exact.
 */
@Composable
fun AlphabetRail(
    letters: List<Char>,
    onLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (letters.size < 2) return

    val haptic = LocalHapticFeedback.current
    val currentOnLetter by rememberUpdatedState(onLetter)
    var active by remember { mutableIntStateOf(-1) }
    var shown by remember { mutableIntStateOf(0) } // last scrubbed slot, kept for the bubble's fade-out
    var railHeight by remember { mutableIntStateOf(0) }
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(active >= 0) {
        reveal.animateTo(if (active >= 0) 1f else 0f, Motion.Bubble)
    }

    Box(
        modifier
            .fillMaxHeight(0.72f)
            .width(20.dp)
            .onSizeChanged { railHeight = it.height }
            .drawBehind {
                drawRoundRect(
                    color = Color.Black.copy(alpha = (0.28f * reveal.value).coerceIn(0f, 1f)),
                    cornerRadius = CornerRadius(size.width / 2f),
                )
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()

                    fun pick(y: Float) {
                        val i = (y / size.height * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        if (i != active) {
                            active = i
                            shown = i
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnLetter(letters[i])
                        }
                    }

                    down.consume()
                    pick(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        pick(change.position.y)
                        change.consume()
                    }
                    active = -1
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            letters.forEachIndexed { i, ch ->
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BasicText(ch.toString(), style = if (i == active) ActiveStyle else RailStyle)
                }
            }
        }

        // Bubble: always composed, driven entirely from the draw/layout phases.
        Box(
            Modifier
                .offset {
                    val slot = railHeight.toFloat() / letters.size
                    IntOffset(
                        x = -(56.dp + 16.dp).roundToPx(),
                        y = (slot * (shown + 0.5f) - 28.dp.toPx()).roundToInt(),
                    )
                }
                .graphicsLayer {
                    val r = reveal.value.coerceIn(0f, 1f)
                    alpha = r
                    scaleX = 0.7f + 0.3f * r
                    scaleY = 0.7f + 0.3f * r
                }
                .size(56.dp)
                .glassCard(ControlGlass.copy(cornerRadius = 28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(letters[shown.coerceIn(0, letters.lastIndex)].toString(), style = BubbleStyle)
        }
    }
}

private val RailStyle = TextStyle(
    color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Medium,
)
private val ActiveStyle = TextStyle(
    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
)
private val BubbleStyle = TextStyle(
    color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
)
