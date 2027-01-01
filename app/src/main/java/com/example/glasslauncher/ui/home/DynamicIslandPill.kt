package com.example.glasslauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.common.WaveformBars
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying

/**
 * Compact Live Activity pill centered below/around the camera cutout.
 * Expands automatically while a Focus Timer is running or Media is playing.
 */
@Composable
fun DynamicIslandPill(
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = timer.running || (media != null && media.isPlaying)
    AnimatedVisibility(
        visible = active,
        enter = fadeIn() + scaleIn(spring(dampingRatio = 0.78f, stiffness = 420f)),
        exit = fadeOut() + scaleOut(spring(dampingRatio = 0.86f, stiffness = 420f)),
        modifier = modifier,
    ) {
        Pressable(
            onClick = onClick,
            pressedScale = 0.94f,
            modifier = Modifier
                .height(32.dp)
                .widthIn(min = 96.dp, max = 160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A0A0C)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp).align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (timer.running) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE86A33)),
                    )
                } else {
                    WaveformBars(playing = media?.isPlaying == true)
                }
                BasicText(
                    text = if (timer.running) timer.formatted() else (media?.title ?: "Playing"),
                    style = IslandTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val IslandTextStyle = TextStyle(
    color = Color.White,
    fontSize = 11.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
)
