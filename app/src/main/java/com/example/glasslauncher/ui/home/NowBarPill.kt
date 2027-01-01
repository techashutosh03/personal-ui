package com.example.glasslauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.common.WaveformBars
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import com.example.glasslauncher.ui.shade.ShadeIcon
import com.example.glasslauncher.ui.shade.ShadeLineIcon
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NowBarMode { Media, Brief, Timer }

/**
 * Compact floating Now Bar pill sitting directly above the dock (inspired by One UI 7 / Video 2).
 * Swipe sideways on the pill to cycle between Now Playing, Today Brief, and active Focus Timer.
 */
@Composable
fun NowBarPill(
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onPlayPause: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notifications by BadgeStore.notifications.collectAsState()
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val dateLabel = remember(now) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    }

    val modes = remember(media != null, timer.running) {
        buildList {
            if (media != null) add(NowBarMode.Media)
            if (timer.running) add(NowBarMode.Timer)
            add(NowBarMode.Brief)
        }
    }
    var modeIndex by remember { mutableIntStateOf(0) }
    val activeMode = modes[modeIndex.coerceIn(0, modes.lastIndex)]
    var dragAccum = 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .height(40.dp)
            .glassCard(
                ControlGlass.copy(
                    cornerRadius = 20.dp,
                    tint = Color.Black.copy(alpha = 0.44f),
                ),
            )
            .pointerInput(modes.size) {
                if (modes.size <= 1) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragAccum += amount
                    },
                    onDragEnd = {
                        if (dragAccum < -36f) {
                            modeIndex = (modeIndex + 1) % modes.size
                        } else if (dragAccum > 36f) {
                            modeIndex = (modeIndex - 1 + modes.size) % modes.size
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = activeMode,
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 3 } + fadeOut())
            },
            label = "nowBarMode",
        ) { mode ->
            when (mode) {
                NowBarMode.Media -> {
                    val m = media ?: return@AnimatedContent
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Pressable(
                            onClick = onOpenMedia,
                            pressedScale = 0.94f,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            val art = m.artwork
                            if (art != null) {
                                Image(art, contentDescription = null, modifier = Modifier.fillMaxSize())
                            } else {
                                ShadeLineIcon(ShadeIcon.Volume, Color.White, size = 12.dp, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Pressable(onClick = onOpenMedia, pressedScale = 0.98f, modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (m.isPlaying) WaveformBars(playing = true)
                                BasicText(
                                    text = if (m.artist.isNotEmpty()) "${m.title} · ${m.artist}" else m.title,
                                    style = NowBarTextStyle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Pressable(
                            onClick = onPlayPause,
                            pressedScale = 0.88f,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        ) {
                            MiniPlayPauseGlyph(m.isPlaying, Modifier.align(Alignment.Center))
                        }
                    }
                }

                NowBarMode.Timer -> {
                    Pressable(
                        onClick = onOpenControls,
                        pressedScale = 0.98f,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE86A33)),
                                )
                                BasicText("Focus timer", style = NowBarMutedStyle)
                            }
                            BasicText(timer.formatted(), style = NowBarTextStyle)
                        }
                    }
                }

                NowBarMode.Brief -> {
                    Pressable(
                        onClick = onOpenNotifications,
                        pressedScale = 0.98f,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BasicText(dateLabel, style = NowBarTextStyle)
                            val countText = when (notifications.size) {
                                0 -> "All caught up"
                                1 -> "1 notification"
                                else -> "${notifications.size} notifications"
                            }
                            BasicText(countText, style = NowBarMutedStyle)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayPauseGlyph(playing: Boolean, modifier: Modifier = Modifier) {
    val tint = Color(0xFF141416)
    Canvas(modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        if (playing) {
            drawRoundRect(tint, Offset(w * 0.2f, h * 0.16f), Size(w * 0.22f, h * 0.68f), CornerRadius(1.5f, 1.5f))
            drawRoundRect(tint, Offset(w * 0.58f, h * 0.16f), Size(w * 0.22f, h * 0.68f), CornerRadius(1.5f, 1.5f))
        } else {
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.16f)
                lineTo(w * 0.84f, h * 0.5f)
                lineTo(w * 0.28f, h * 0.84f)
                close()
            }
            drawPath(path, tint, style = Fill)
        }
    }
}

private val NowBarTextStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val NowBarMutedStyle = TextStyle(color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
