package com.example.glasslauncher.ui.common

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.shade.ShadeIcon
import com.example.glasslauncher.ui.shade.ShadeLineIcon
import kotlinx.coroutines.delay

/**
 * Floating vertical liquid-fill champagne-gold Volume HUD along the right screen edge.
 * Pops in when hardware Volume Up/Down is pressed inside the launcher and fades out cleanly.
 */
@Composable
fun VolumeHudOverlay(
    tick: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var visible by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            level = (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
        visible = true
        delay(2200L)
        visible = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(spring(dampingRatio = 0.8f, stiffness = 480f)) { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(148.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 21.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fillH = (size.height * level).coerceIn(0f, size.height)
                    if (fillH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    LuxuryTheme.Gold.copy(alpha = 0.92f),
                                    LuxuryTheme.GoldMuted.copy(alpha = 0.56f),
                                ),
                                startY = size.height - fillH,
                                endY = size.height,
                            ),
                            topLeft = Offset(0f, size.height - fillH),
                            size = Size(size.width, fillH),
                            cornerRadius = CornerRadius(20.dp.toPx()),
                        )
                    }
                }
                ShadeLineIcon(
                    icon = ShadeIcon.Volume,
                    tint = if (level > 0.25f) LuxuryTheme.ObsidianDeep else LuxuryTheme.Gold,
                    size = 16.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                )
            }
        }
    }
}
