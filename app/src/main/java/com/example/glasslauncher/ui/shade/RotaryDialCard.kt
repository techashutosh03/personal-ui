package com.example.glasslauncher.ui.shade

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared in-process countdown state for the tactile rotary focus timer so both
 * the Glass Control Center and the Home Now Bar reflect live remaining time.
 */
@Stable
class FocusTimerState {
    var targetMinutes by mutableIntStateOf(15)
    var remainingSeconds by mutableIntStateOf(15 * 60)
    var running by mutableStateOf(false)

    fun setMinutes(mins: Int) {
        val clamped = mins.coerceIn(1, 60)
        targetMinutes = clamped
        if (!running) remainingSeconds = clamped * 60
    }

    fun adjustMinutes(delta: Int) {
        val clamped = (targetMinutes + delta).coerceIn(1, 60)
        targetMinutes = clamped
        remainingSeconds = clamped * 60
    }

    fun toggleStart() {
        if (running) {
            running = false
        } else {
            if (remainingSeconds <= 0) remainingSeconds = targetMinutes * 60
            running = true
        }
    }

    fun reset() {
        running = false
        remainingSeconds = targetMinutes * 60
    }

    fun tick() {
        if (!running) return
        if (remainingSeconds > 0) {
            remainingSeconds--
        } else {
            running = false
        }
    }

    fun formatted(): String {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        return "%02d:%02d".format(m, s)
    }
}

private val DialAccent = Color(0xFFE86A33) // warm restrained vermilion accent

/**
 * Tactile circular rotary dial card inspired by physical precision dials:
 * radial tick marks, circular drag arc with haptic steps, rolling digits, and +/- stepper.
 */
@Composable
fun RotaryDialCard(
    timer: FocusTimerState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(timer.running) {
        while (timer.running) {
            delay(1000L)
            timer.tick()
        }
    }

    val fraction = if (timer.running) {
        (timer.remainingSeconds.toFloat() / (timer.targetMinutes * 60f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    } else {
        (timer.targetMinutes / 60f).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(
                ControlGlass.copy(
                    cornerRadius = 24.dp,
                    tint = Color.Black.copy(alpha = 0.56f),
                ),
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText("Focus Timer", style = DialHeaderStyle)
                BasicText(
                    if (timer.running) "Counting down" else "Drag dial to set minutes",
                    style = DialSubStyle,
                )
            }
            // Tactile - / + pill stepper
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .glassCard(ControlGlass.copy(cornerRadius = 16.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StepButton("−") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    timer.adjustMinutes(-5)
                }
                StepButton("+") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    timer.adjustMinutes(5)
                }
            }
        }

        // Circular rotary dial
        Box(
            modifier = Modifier
                .size(216.dp)
                .pointerInput(timer.running) {
                    if (timer.running) return@pointerInput
                    detectDragGestures { change, _ ->
                        change.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = change.position.x - cx
                        val dy = change.position.y - cy
                        // Angle clockwise from 12 o'clock (top) in [0, 360)
                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (deg < 0f) deg += 360f
                        val mins = ((deg / 360f) * 60f).roundToInt().coerceIn(1, 60)
                        if (mins != timer.targetMinutes) {
                            timer.setMinutes(mins)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension / 2f - 6.dp.toPx()
                val trackR = outerR - 18.dp.toPx()

                // 60 radial tick marks (major every 5)
                for (i in 0 until 60) {
                    val angleRad = (i * 6f - 90f) * (PI / 180.0)
                    val major = i % 5 == 0
                    val len = if (major) 7.dp.toPx() else 3.5.dp.toPx()
                    val startR = outerR - len
                    val p0 = Offset(
                        center.x + (startR * cos(angleRad)).toFloat(),
                        center.y + (startR * sin(angleRad)).toFloat(),
                    )
                    val p1 = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat(),
                    )
                    drawLine(
                        color = Color.White.copy(alpha = if (major) 0.42f else 0.16f),
                        start = p0,
                        end = p1,
                        strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Recessed circular groove
                val grooveWidth = 10.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = trackR,
                    center = center,
                    style = Stroke(width = grooveWidth),
                )

                // Active arc
                val sweep = (fraction * 360f).coerceIn(6f, 360f)
                drawArc(
                    color = DialAccent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - trackR, center.y - trackR),
                    size = Size(trackR * 2f, trackR * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )

                // Tactile knob at arc tip
                val knobRad = (sweep - 90f) * (PI / 180.0)
                val knobPos = Offset(
                    center.x + (trackR * cos(knobRad)).toFloat(),
                    center.y + (trackR * sin(knobRad)).toFloat(),
                )
                drawCircle(Color.White, radius = 9.dp.toPx(), center = knobPos)
                drawCircle(DialAccent, radius = 3.dp.toPx(), center = knobPos)
            }

            // Inner frosted dial hub with rolling digits
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .glassCard(
                        ControlGlass.copy(
                            cornerRadius = 62.dp,
                            tint = Color.Black.copy(alpha = 0.52f),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(
                        targetState = timer.formatted(),
                        transitionSpec = {
                            (slideInVertically { -it / 3 } + fadeIn()) togetherWith
                                (slideOutVertically { it / 3 } + fadeOut())
                        },
                        label = "dialDigits",
                    ) { text ->
                        BasicText(text = text, style = DialDigitsStyle)
                    }
                    BasicText(
                        text = if (timer.running) "REMAINING" else "MIN",
                        style = DialUnitStyle,
                    )
                }
            }
        }

        // Action row: Start/Pause + Reset/Hide
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Pressable(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    timer.toggleStart()
                },
                pressedScale = 0.96f,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (timer.running) Color.White.copy(alpha = 0.16f) else Color.White),
            ) {
                BasicText(
                    text = if (timer.running) "Pause" else "Start ${timer.targetMinutes}m",
                    style = if (timer.running) DialBtnLightStyle else DialBtnDarkStyle,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Pressable(
                onClick = {
                    if (timer.running || timer.remainingSeconds != timer.targetMinutes * 60) {
                        timer.reset()
                    } else {
                        onClose()
                    }
                },
                pressedScale = 0.96f,
                modifier = Modifier
                    .height(44.dp)
                    .glassCard(ControlGlass.copy(cornerRadius = 16.dp)),
            ) {
                Box(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = if (timer.running || timer.remainingSeconds != timer.targetMinutes * 60) "Reset" else "Hide",
                        style = DialBtnLightStyle,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.88f,
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f)),
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

private val DialHeaderStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
private val DialSubStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
private val DialDigitsStyle = TextStyle(color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp)
private val DialUnitStyle = TextStyle(color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
private val DialBtnDarkStyle = TextStyle(color = Color(0xFF141416), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
private val DialBtnLightStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
