package com.example.glasslauncher.ui.glass

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.function.Consumer
import kotlin.math.roundToInt

/** Live: flips when battery saver / OEM policy toggles cross-window blur. */
@Composable
fun rememberBlurEnabled(): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    val wm = LocalContext.current.getSystemService(WindowManager::class.java)
    var enabled by remember { mutableStateOf(wm.isCrossWindowBlurEnabled) }
    DisposableEffect(wm) {
        val listener = Consumer<Boolean> { enabled = it }
        wm.addCrossWindowBlurEnabledListener(listener)
        onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}

/** Blurs whatever is behind the launcher window (the wallpaper). [progress] is 0..1. */
@Composable
fun WindowBackdropBlur(enabled: Boolean, progress: () -> Float, maxRadius: Dp = 32.dp) {
    if (Build.VERSION.SDK_INT < 31) return
    val window = (LocalContext.current as? Activity)?.window ?: return
    val maxPx = with(LocalDensity.current) { maxRadius.toPx() }

    DisposableEffect(window) { onDispose { window.setBackgroundBlurRadius(0) } }

    LaunchedEffect(window, maxPx, enabled) {
        if (!enabled) {
            window.setBackgroundBlurRadius(0)
            return@LaunchedEffect
        }
        // snapshotFlow emits at most once per frame and skips equal values.
        snapshotFlow { (progress().coerceIn(0f, 1f) * maxPx).roundToInt() }
            .collect { window.setBackgroundBlurRadius(it) }
    }
}
