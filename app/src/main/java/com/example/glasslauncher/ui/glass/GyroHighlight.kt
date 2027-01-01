package com.example.glasslauncher.ui.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Normalized tilt vector in [-1, 1] for x (left/right) and y (up/down). */
@Immutable
data class TiltState(val x: Float = 0f, val y: Float = 0f)

val LocalTilt = staticCompositionLocalOf { TiltState() }

/**
 * Tracks subtle device tilt using the hardware gravity/accelerometer sensor.
 * Registers only while composed and pauses automatically on dispose for zero background drain.
 */
@Composable
fun rememberTiltState(enabled: Boolean = true): State<TiltState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(TiltState()) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            state.value = TiltState()
            return@DisposableEffect onDispose { }
        }
        val sm = context.getSystemService(SensorManager::class.java)
            ?: return@DisposableEffect onDispose { }
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return@DisposableEffect onDispose { }

        var smoothX = 0f
        var smoothY = 0f
        val alpha = 0.14f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val rawY = ((event.values[1] - 4.5f) / 9.81f).coerceIn(-1f, 1f)
                smoothX += alpha * (rawX - smoothX)
                smoothY += alpha * (rawY - smoothY)
                if (kotlin.math.abs(smoothX - state.value.x) > 0.015f ||
                    kotlin.math.abs(smoothY - state.value.y) > 0.015f
                ) {
                    state.value = TiltState(smoothX, smoothY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    return state
}

/**
 * Draws a subtle diagonal glass specular rim highlight that shifts as the phone tilts.
 * Uses neutral translucent white (no neon/glow) to match quiet glass craft.
 */
fun Modifier.tiltGlassRim(
    tilt: TiltState,
    cornerRadius: Dp = 24.dp,
    intensity: Float = 0.24f,
): Modifier = drawWithContent {
    drawContent()
    val r = cornerRadius.toPx()
    val start = Offset(
        x = size.width * (0.25f - tilt.x * 0.35f),
        y = size.height * (0.0f - tilt.y * 0.35f),
    )
    val end = Offset(
        x = size.width * (0.75f - tilt.x * 0.35f),
        y = size.height * (1.0f - tilt.y * 0.35f),
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = intensity),
                Color.White.copy(alpha = 0.02f),
                Color.White.copy(alpha = intensity * 0.45f),
            ),
            start = start,
            end = end,
        ),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.dp.toPx()),
    )
}
