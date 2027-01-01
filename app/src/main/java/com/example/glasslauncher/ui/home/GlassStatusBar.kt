package com.example.glasslauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import com.example.glasslauncher.ui.shade.ShadeIcon
import com.example.glasslauncher.ui.shade.ShadeLineIcon
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Custom in-launcher Glass Status Bar shown at the top of the home screen.
 * Left pill: live clock + active notification count -> taps open Glass Notification Shade.
 * Right pill: live Wi-Fi + battery % + sliders icon -> taps open Glass Quick Settings Controls.
 */
@Composable
fun GlassStatusBar(
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onOpenNotifications: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val notifications by BadgeStore.notifications.collectAsState()

    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(now, context) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }

    var batteryPct by remember { mutableIntStateOf(readBatteryPct(context)) }
    var charging by remember { mutableStateOf(isCharging(context)) }
    var wifiOn by remember { mutableStateOf(isWifiConnected(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                batteryPct = readBatteryPct(context)
                charging = isCharging(context)
                wifiOn = isWifiConnected(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left pill: Clock + Notification indicator -> Glass Notification Shade
        Pressable(
            onClick = onOpenNotifications,
            pressedScale = 0.96f,
            modifier = Modifier
                .height(36.dp)
                .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 18.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicText(text = timeText, style = StatusTimeStyle)
                if (notifications.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LuxuryTheme.Gold.copy(alpha = 0.22f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ShadeLineIcon(
                            icon = ShadeIcon.Bell,
                            tint = LuxuryTheme.Gold,
                            size = 11.dp,
                        )
                        BasicText(
                            text = if (notifications.size > 99) "99+" else notifications.size.toString(),
                            style = StatusCountStyle,
                        )
                    }
                } else {
                    ShadeLineIcon(
                        icon = ShadeIcon.Bell,
                        tint = LuxuryTheme.GoldMuted,
                        size = 13.dp,
                    )
                }
            }
        }

        // Center live pill around the front camera cutout
        DynamicIslandPill(
            media = media,
            timer = timer,
            onClick = if (timer.running) onOpenControls else onOpenNotifications,
        )

        // Right pill: Wi-Fi + Battery + Quick Settings icon -> Glass Controls Panel
        Pressable(
            onClick = onOpenControls,
            pressedScale = 0.96f,
            modifier = Modifier
                .height(36.dp)
                .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 18.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (wifiOn) {
                    ShadeLineIcon(
                        icon = ShadeIcon.Wifi,
                        tint = LuxuryTheme.Gold,
                        size = 14.dp,
                    )
                }
                BatteryIndicator(percent = batteryPct, charging = charging)
                BasicText(text = "$batteryPct%", style = StatusMetaStyle)
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(LuxuryTheme.Gold.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ShadeLineIcon(
                        icon = ShadeIcon.Sliders,
                        tint = LuxuryTheme.Gold,
                        size = 12.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryIndicator(percent: Int, charging: Boolean) {
    val fillColor = when {
        charging -> Color(0xFF4ADE80)
        percent <= 20 -> Color(0xFFF87171)
        else -> Color.White
    }
    Canvas(modifier = Modifier.size(width = 20.dp, height = 10.dp)) {
        val stroke = 1.2.dp.toPx()
        val capW = 2.dp.toPx()
        val bodyW = size.width - capW - 1.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = 0.65f),
            topLeft = Offset(0f, 0f),
            size = Size(bodyW, size.height),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.65f),
            topLeft = Offset(bodyW + 1.dp.toPx(), size.height * 0.28f),
            size = Size(capW, size.height * 0.44f),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
        val pad = 2.dp.toPx()
        val maxFillW = (bodyW - 2 * pad).coerceAtLeast(0f)
        val fillW = maxFillW * (percent.coerceIn(0, 100) / 100f)
        if (fillW > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(pad, pad),
                size = Size(fillW, size.height - 2 * pad),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
        }
    }
}

private fun readBatteryPct(context: Context): Int {
    val bm = context.getSystemService(BatteryManager::class.java)
    val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (cap in 0..100) return cap
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
}

private fun isCharging(context: Context): Boolean {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
}

private fun isWifiConnected(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
    caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
}.getOrDefault(false)

private val StatusTimeStyle = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
private val StatusCountStyle = TextStyle(color = LuxuryTheme.Gold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
private val StatusMetaStyle = TextStyle(color = LuxuryTheme.TextPrimary.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
