package com.example.glasslauncher.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.GlassTheme
import com.example.glasslauncher.data.prefs.SwipeDownAction
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureService
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.launch

/**
 * Material-free in-window Settings sheet matching the launcher's glass surface system.
 * Uses a 4dp spacing grid and quiet neutral chrome.
 */
@Composable
fun SettingsSheet(
    themePrefs: ThemePrefs,
    gesturePrefs: GesturePrefs,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val badgesOn by BadgeStore.connected.collectAsState()
    val lockOn by GestureService.connected.collectAsState()

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.Drawer) }

    fun dismiss() {
        scope.launch {
            progress.animateTo(0f, Motion.Drawer)
            onDismiss()
        }
    }

    BackHandler { dismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.48f * progress.value.coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { dismiss() } },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = (1f - progress.value).coerceAtLeast(0f) * size.height }
                .navigationBarsPadding()
                .padding(12.dp)
                .glassCard(
                    ControlGlass.copy(
                        cornerRadius = 24.dp,
                        tint = Color.Black.copy(alpha = 0.64f),
                    ),
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "Settings",
                    style = TitleStyle,
                    modifier = Modifier.weight(1f),
                )
                Pressable(onClick = ::dismiss, pressedScale = 0.94f) {
                    BasicText(
                        text = "Done",
                        style = ActionStyle,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Glass appearance", style = SectionStyle)
                ThemeSegmentedControl(
                    selected = themePrefs.mode,
                    onSelect = themePrefs::setMode,
                )
            }

            Hairline()

            SettingsRow(
                title = "Swipe down on home",
                subtitle = if (gesturePrefs.swipeDown == SwipeDownAction.Notifications) {
                    "Opens notification shade"
                } else {
                    "Opens Spotlight search"
                },
                actionLabel = if (gesturePrefs.swipeDown == SwipeDownAction.Notifications) {
                    "Alerts"
                } else {
                    "Search"
                },
                onClick = gesturePrefs::toggleSwipeDown,
            )

            SettingsRow(
                title = "Notification badges",
                subtitle = if (badgesOn) "Enabled" else "Off in system settings",
                actionLabel = if (badgesOn) "Manage" else "Enable",
                onClick = { context.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
            )

            SettingsRow(
                title = "Double-tap to lock",
                subtitle = if (lockOn) "Enabled" else "Off in Accessibility settings",
                actionLabel = if (lockOn) "Manage" else "Enable",
                onClick = { context.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
            )

            Hairline()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(text = "Glass Launcher", style = RowTitleStyle)
                BasicText(
                    text = "Version 1.0 · Long-press dock icons to reorder or unpin",
                    style = SubtitleStyle,
                )
            }
        }
    }
}

@Composable
private fun ThemeSegmentedControl(
    selected: GlassTheme,
    onSelect: (GlassTheme) -> Unit,
) {
    val index = selected.ordinal
    val pos = remember { Animatable(index.toFloat()) }
    LaunchedEffect(index) { pos.animateTo(index.toFloat(), Motion.Drawer) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(1f / GlassTheme.entries.size)
                .graphicsLayer { translationX = pos.value * size.width }
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.2f)),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            GlassTheme.entries.forEach { option ->
                val isSelected = option == selected
                Pressable(
                    onClick = { onSelect(option) },
                    pressedScale = 0.96f,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    BasicText(
                        text = option.label,
                        style = if (isSelected) SegmentOnStyle else SegmentOffStyle,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(text = title, style = RowTitleStyle)
            BasicText(text = subtitle, style = SubtitleStyle)
        }
        Pressable(
            onClick = onClick,
            pressedScale = 0.96f,
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(text = actionLabel, style = SegmentOnStyle)
            }
        }
    }
}

@Composable
private fun Hairline() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    )
}

private fun Context.openSystemSettings(action: String) {
    try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

private val TitleStyle = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
private val ActionStyle = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
private val SectionStyle = TextStyle(color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val RowTitleStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
private val SubtitleStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
private val SegmentOnStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val SegmentOffStyle = TextStyle(color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
