package com.example.glasslauncher.ui.shade

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.GestureService
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.launch

/**
 * In-screen Luxury Power & Quick Actions overlay with 3D tactile obsidian-gold pills.
 * Uses Android's public AccessibilityService global actions (zero root required).
 */
@Composable
fun PowerMenuOverlay(
    onLock: () -> Unit,
    onOpenStandBy: () -> Unit,
    onOpenAod: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.Folder) }

    fun close() {
        scope.launch {
            progress.animateTo(0f, Motion.Folder)
            onDismiss()
        }
    }

    BackHandler { close() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(LuxuryTheme.ObsidianDeep, alpha = 0.72f * progress.value.coerceIn(0f, 1f))
            }
            .pointerInput(Unit) { detectTapGestures { close() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = p
                    val s = 0.9f + 0.1f * p
                    scaleX = s
                    scaleY = s
                }
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 28.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(
                text = "POWER & DISPLAY",
                style = TextStyle(
                    color = LuxuryTheme.GoldMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.2.sp,
                ),
            )
            PowerActionPill("Lock screen", "Turn off display", ShadeIcon.Lock) {
                onLock(); close()
            }
            PowerActionPill("System power menu", "Power off, Restart & Emergency", ShadeIcon.Settings) {
                GestureService.openPowerDialog(); close()
            }
            PowerActionPill("StandBy bedside clock", "Luxury obsidian desk display", ShadeIcon.Bell) {
                onOpenStandBy(); close()
            }
            PowerActionPill("Always-On Display (AOD)", "Pure black low-power gold ring", ShadeIcon.Sliders) {
                onOpenAod(); close()
            }
            Pressable(
                onClick = ::close,
                pressedScale = 0.96f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                BasicText(
                    text = "Cancel",
                    style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
private fun PowerActionPill(
    title: String,
    subtitle: String,
    icon: ShadeIcon,
    onClick: () -> Unit,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 18.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShadeLineIcon(icon = icon, tint = LuxuryTheme.Gold, size = 18.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                BasicText(
                    text = title,
                    style = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                BasicText(
                    text = subtitle,
                    style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 11.sp),
                )
            }
        }
    }
}
