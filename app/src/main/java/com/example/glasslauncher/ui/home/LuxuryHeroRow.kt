package com.example.glasslauncher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.common.WaveformBars
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Luxury Bento Hero Row for the top of the Home Screen:
 * - Left: Dark frosted glass Media Card with album art, gold scrubber line, and Prev/Play/Next
 * - Right: Frosted glass Calendar Card with live month grid and gold highlight on today
 */
@Composable
fun LuxuryHeroRow(
    media: MediaNowPlaying?,
    onMediaOpen: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onCalendarTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Luxury Media Player Card
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 24.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Pressable(
                    onClick = onMediaOpen,
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LuxuryTheme.ObsidianSurface),
                ) {
                    val art = media?.artwork
                    if (art != null) {
                        Image(bitmap = art, contentDescription = null, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            WaveformBars(playing = false, color = LuxuryTheme.Gold, modifier = Modifier.size(22.dp, 16.dp))
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BasicText(
                        text = media?.title ?: "Media",
                        style = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        text = media?.artist?.ifEmpty { "Ready" } ?: "Tap to play",
                        style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Minimal champagne-gold progress track
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            ) {
                val trackY = size.height / 2f
                drawLine(
                    color = LuxuryTheme.Gold.copy(alpha = 0.22f),
                    start = Offset(0f, trackY),
                    end = Offset(size.width, trackY),
                    strokeWidth = 2.dp.toPx(),
                )
                val fillEnd = size.width * if (media?.isPlaying == true) 0.45f else 0.18f
                drawLine(
                    color = LuxuryTheme.Gold,
                    start = Offset(0f, trackY),
                    end = Offset(fillEnd, trackY),
                    strokeWidth = 2.dp.toPx(),
                )
                drawCircle(color = LuxuryTheme.Gold, radius = 3.5.dp.toPx(), center = Offset(fillEnd, trackY))
            }

            // Controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pressable(onClick = onMediaPrev, pressedScale = 0.86f, modifier = Modifier.size(28.dp)) {
                    HeroSkipIcon(forward = false, tint = LuxuryTheme.Gold, modifier = Modifier.align(Alignment.Center))
                }
                Pressable(
                    onClick = onMediaPlayPause,
                    pressedScale = 0.88f,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(LuxuryTheme.Gold),
                ) {
                    HeroPlayPauseIcon(
                        playing = media?.isPlaying == true,
                        tint = LuxuryTheme.ObsidianDeep,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                Pressable(onClick = onMediaNext, pressedScale = 0.86f, modifier = Modifier.size(28.dp)) {
                    HeroSkipIcon(forward = true, tint = LuxuryTheme.Gold, modifier = Modifier.align(Alignment.Center))
                }
            }
        }

        // Right: Live Glass Calendar Card
        LuxuryCalendarCard(
            onClick = onCalendarTap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun LuxuryCalendarCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val calData = remember {
        val cal = Calendar.getInstance()
        val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time).uppercase()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayCal = cal.clone() as Calendar
        firstDayCal.set(Calendar.DAY_OF_MONTH, 1)
        val startOffset = firstDayCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        Triple(monthName, today, Pair(startOffset, daysInMonth))
    }
    val (monthName, today, bounds) = calData
    val (startOffset, daysInMonth) = bounds

    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 24.dp))
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = monthName,
                    style = TextStyle(
                        color = LuxuryTheme.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                    ),
                )
                BasicText(
                    text = today.toString(),
                    style = TextStyle(
                        color = LuxuryTheme.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            Spacer(Modifier.height(8.dp))
            val headers = listOf("S", "M", "T", "W", "T", "F", "S")
            Row(modifier = Modifier.fillMaxWidth()) {
                headers.forEach { d ->
                    BasicText(
                        text = d,
                        style = TextStyle(
                            color = LuxuryTheme.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val weeks = 5
            for (w in 0 until weeks) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (dow in 0 until 7) {
                        val dayNum = w * 7 + dow - startOffset + 1
                        val valid = dayNum in 1..daysInMonth
                        val isToday = valid && dayNum == today
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .let { m ->
                                    if (isToday) m.clip(CircleShape).background(LuxuryTheme.Gold) else m
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (valid) {
                                BasicText(
                                    text = dayNum.toString(),
                                    style = TextStyle(
                                        color = if (isToday) LuxuryTheme.ObsidianDeep else LuxuryTheme.TextSecondary,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPlayPauseIcon(playing: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        if (playing) {
            drawRoundRect(tint, Offset(w * 0.2f, h * 0.14f), Size(w * 0.22f, h * 0.72f), CornerRadius(2f, 2f))
            drawRoundRect(tint, Offset(w * 0.58f, h * 0.14f), Size(w * 0.22f, h * 0.72f), CornerRadius(2f, 2f))
        } else {
            val path = Path().apply {
                moveTo(w * 0.26f, h * 0.14f)
                lineTo(w * 0.84f, h * 0.5f)
                lineTo(w * 0.26f, h * 0.86f)
                close()
            }
            drawPath(path, tint, style = Fill)
        }
    }
}

@Composable
private fun HeroSkipIcon(forward: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        if (forward) {
            val path = Path().apply {
                moveTo(w * 0.16f, h * 0.18f)
                lineTo(w * 0.68f, h * 0.5f)
                lineTo(w * 0.16f, h * 0.82f)
                close()
            }
            drawPath(path, tint, style = Fill)
            drawRoundRect(tint, Offset(w * 0.74f, h * 0.2f), Size(w * 0.14f, h * 0.6f), CornerRadius(1.5f, 1.5f))
        } else {
            drawRoundRect(tint, Offset(w * 0.12f, h * 0.2f), Size(w * 0.14f, h * 0.6f), CornerRadius(1.5f, 1.5f))
            val path = Path().apply {
                moveTo(w * 0.84f, h * 0.18f)
                lineTo(w * 0.32f, h * 0.5f)
                lineTo(w * 0.84f, h * 0.82f)
                close()
            }
            drawPath(path, tint, style = Fill)
        }
    }
}
