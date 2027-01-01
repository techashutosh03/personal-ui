package com.example.glasslauncher.ui.standby

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.MediaStore
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import com.example.glasslauncher.ui.shade.ShadeIcon
import com.example.glasslauncher.ui.shade.ShadeLineIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Luxury Edition Lock Screen / StandBy Bedside display matching the Obsidian & Champagne Gold mockup:
 * - Concentric orbital rings framing the oversized champagne-gold clock
 * - Live translucent notification preview cards with gold hairlines
 * - Biometric fingerprint emblem at the bottom with quick Camera & Search shortcuts
 */
@Composable
fun StandByOverlay(
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alpha = remember { Animatable(0f) }
    var dimmed by remember { mutableStateOf(false) }
    val notifications by BadgeStore.notifications.collectAsState()

    LaunchedEffect(Unit) { alpha.animateTo(1f, Motion.Drawer) }

    fun close() {
        scope.launch {
            alpha.animateTo(0f, Motion.Drawer)
            onDismiss()
        }
    }

    BackHandler { close() }

    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(10_000L)
        }
    }
    val timeText = remember(now, context) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }
    val dateText = remember(now) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now))
    }
    val batteryPct = remember(now) {
        val bm = context.getSystemService(BatteryManager::class.java)
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (cap in 0..100) cap else {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value.coerceIn(0f, 1f) }
            .background(LuxuryTheme.BackgroundBrush)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { dimmed = !dimmed })
            },
    ) {
        // Subtle diagonal champagne orbital rings behind the clock
        val contentAlpha = if (dimmed) 0.34f else 1f
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .graphicsLayer { this.alpha = contentAlpha }
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))

            // Clock framed by concentric orbital rings
            Box(
                modifier = Modifier.size(width = 280.dp, height = 180.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = LuxuryTheme.Gold.copy(alpha = 0.14f),
                        radius = 74.dp.toPx(),
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    rotate(degrees = -18f, pivot = c) {
                        drawOval(
                            color = LuxuryTheme.Gold.copy(alpha = 0.32f),
                            topLeft = Offset(c.x - 122.dp.toPx(), c.y - 36.dp.toPx()),
                            size = Size(244.dp.toPx(), 72.dp.toPx()),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                    }
                    rotate(degrees = -14f, pivot = c) {
                        drawOval(
                            color = LuxuryTheme.Gold.copy(alpha = 0.16f),
                            topLeft = Offset(c.x - 134.dp.toPx(), c.y - 46.dp.toPx()),
                            size = Size(268.dp.toPx(), 92.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = timeText,
                        style = TextStyle(
                            color = LuxuryTheme.Gold,
                            fontSize = 68.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-1).sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    BasicText(
                        text = dateText,
                        style = TextStyle(
                            color = LuxuryTheme.TextPrimary.copy(alpha = 0.85f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Live Notification Cards
            val preview = notifications.take(2)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (preview.isNotEmpty()) {
                    preview.forEach { item ->
                        LuxuryLockCard(
                            title = item.title,
                            subtitle = item.text.ifEmpty { item.appName },
                        )
                    }
                } else {
                    if (media != null) {
                        LuxuryLockCard(
                            title = media.title,
                            subtitle = if (media.artist.isNotEmpty()) media.artist else "Now Playing",
                        )
                    }
                    if (timer.running) {
                        LuxuryLockCard(
                            title = "Focus Timer",
                            subtitle = "${timer.formatted()} remaining",
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Biometric fingerprint unlock emblem
            Pressable(
                onClick = ::close,
                pressedScale = 0.9f,
                modifier = Modifier
                    .size(72.dp)
                    .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 36.dp), CircleShape),
            ) {
                FingerprintGlyph(
                    tint = LuxuryTheme.Gold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            Spacer(Modifier.height(24.dp))

            // Bottom shortcuts row: Camera + Battery/Status + Dismiss
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Pressable(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    pressedScale = 0.9f,
                    modifier = Modifier
                        .size(44.dp)
                        .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 22.dp), CircleShape),
                ) {
                    ShadeLineIcon(ShadeIcon.Lock, LuxuryTheme.Gold, size = 16.dp, modifier = Modifier.align(Alignment.Center))
                }

                BasicText(
                    text = "$batteryPct% · ${if (dimmed) "Double-tap to brighten" else "Double-tap to dim"}",
                    style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 12.sp),
                )

                Pressable(
                    onClick = ::close,
                    pressedScale = 0.9f,
                    modifier = Modifier
                        .size(44.dp)
                        .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 22.dp), CircleShape),
                ) {
                    ShadeLineIcon(ShadeIcon.Close, LuxuryTheme.Gold, size = 16.dp, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
private fun LuxuryLockCard(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BasicText(
            text = title,
            style = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            text = subtitle,
            style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FingerprintGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        for (i in 0..3) {
            val inset = i * 3.6.dp.toPx()
            drawArc(
                color = tint.copy(alpha = 0.95f - i * 0.14f),
                startAngle = 200f + i * 6f,
                sweepAngle = 290f - i * 16f,
                useCenter = false,
                topLeft = Offset(inset, inset * 0.85f),
                size = Size((w - 2 * inset).coerceAtLeast(2f), (h - 1.7f * inset).coerceAtLeast(2f)),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
