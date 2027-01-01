package com.example.glasslauncher.ui.standby

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * StandBy bedside desk clock mode on pure OLED black (zero burn-in chrome).
 * Shows large typographic clock, date, battery %, and live Timer / Media status.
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
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { dimmed = !dimmed },
                )
            }
            .padding(32.dp),
    ) {
        val textAlpha = if (dimmed) 0.28f else 1f
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { this.alpha = textAlpha },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(
                text = timeText,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 96.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            BasicText(
                text = dateText,
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusChip("$batteryPct%")
                if (timer.running) StatusChip("Timer ${timer.formatted()}", Color(0xFFE86A33))
                if (media != null && media.isPlaying) StatusChip(media.title)
            }
        }

        Pressable(
            onClick = ::close,
            pressedScale = 0.94f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.1f))
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            BasicText(
                text = if (dimmed) "Double-tap to brighten · Tap here to exit" else "Double-tap to dim · Tap here to exit",
                style = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp),
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, accent: Color = Color.White.copy(alpha = 0.14f)) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}
