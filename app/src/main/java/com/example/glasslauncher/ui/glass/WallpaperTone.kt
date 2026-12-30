package com.example.glasslauncher.ui.glass

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** True when the wallpaper is light enough that dark text / light glass reads well. Updates live. */
@Composable
fun rememberWallpaperIsLight(): Boolean {
    val context = LocalContext.current
    val wm = remember { WallpaperManager.getInstance(context) }
    var isLight by remember {
        mutableStateOf(wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).isLight())
    }
    DisposableEffect(wm) {
        val handler = Handler(Looper.getMainLooper())
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) {
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ isLight = colors.isLight() }, 300L)
            }
        }
        wm.addOnColorsChangedListener(listener, handler)
        onDispose {
            handler.removeCallbacksAndMessages(null)
            wm.removeOnColorsChangedListener(listener)
        }
    }
    return isLight
}

private fun WallpaperColors?.isLight(): Boolean = when {
    this == null -> false
    Build.VERSION.SDK_INT >= 31 ->
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
    else -> primaryColor.luminance() > 0.6f
}
