package com.example.glasslauncher.ui.standby

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.ui.glass.LuxuryTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Minimal ultra-low-power Always-On Display (AOD) on pure #000000 OLED black:
 * thin champagne-gold outline ring, crisp clock, date, battery %, and tiny notification dots.
 * Shifts gently every minute to protect OLED pixels from burn-in.
 */
@Composable
fun AodOverlay(onDismiss: () -> Unit) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val notifications by BadgeStore.notifications.collectAsState()

    val tick by produceState(initialValue = 0) {
        while (true) {
            delay(30_000L)
            value++
        }
    }
    val now = remember(tick) { System.currentTimeMillis() }
    val timeText = remember(now, context) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }
    val dateText = remember(now) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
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

    // Subtle pixel-shift drift (burn-in protection)
    val driftY = ((tick % 5) - 2) * 4

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onDismiss() },
                    onTap = { onDismiss() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, driftY) }
                .size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = LuxuryTheme.Gold.copy(alpha = 0.28f),
                    radius = size.minDimension / 2f - 4.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicText(
                    text = timeText,
                    style = TextStyle(
                        color = LuxuryTheme.Gold.copy(alpha = 0.88f),
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Thin,
                        fontFeatureSettings = "tnum",
                    ),
                )
                BasicText(
                    text = "$dateText  ·  $batteryPct%",
                    style = TextStyle(
                        color = LuxuryTheme.GoldMuted.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                )
                if (notifications.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(minOf(notifications.size, 5)) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(LuxuryTheme.Gold.copy(alpha = 0.72f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
