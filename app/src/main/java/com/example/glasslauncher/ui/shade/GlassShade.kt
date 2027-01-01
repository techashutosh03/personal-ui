package com.example.glasslauncher.ui.shade

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.glasslauncher.data.prefs.FocusMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.glasslauncher.services.BadgeListenerService
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureActions
import com.example.glasslauncher.services.NotificationItem
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.common.WaveformBars
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * In-launcher Glass Notification Shade & Quick Settings Control Center.
 * progress: 0 = closed, 1 = open. Pulling DOWN drives it 1:1 with real backdrop blur.
 */
@Stable
class ShadeState(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    var travelPx: Float = 900f
    var selectedTab by mutableIntStateOf(0) // 0 = Notifications, 1 = Controls

    val isOpen by derivedStateOf { progress.targetValue > 0f }

    fun dragByPx(dy: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo((progress.value + dy / travelPx).coerceIn(0f, 1f))
        }
    }

    fun settlePx(velocityY: Float) {
        val v = velocityY / travelPx
        val target = when {
            v > 0.9f -> 1f
            v < -0.9f -> 0f
            progress.value > 0.4f -> 1f
            else -> 0f
        }
        scope.launch { progress.animateTo(target, Motion.Shade, initialVelocity = v) }
    }

    fun open(tab: Int = selectedTab) {
        selectedTab = tab
        scope.launch { progress.animateTo(1f, Motion.Shade) }
    }

    fun close() {
        scope.launch { progress.animateTo(0f, Motion.Shade) }
    }
}

@Composable
fun GlassShade(
    state: ShadeState,
    media: MediaControllerState,
    timer: FocusTimerState,
    focusMode: FocusMode,
    onCycleFocusMode: () -> Unit,
    glass: GlassStyle,
    blurEnabled: Boolean,
    onOpenLauncherSettings: () -> Unit,
) {
    val visible by remember { derivedStateOf { state.progress.value > 0f } }
    BackHandler(enabled = visible) { state.close() }

    if (!visible) return

    val context = LocalContext.current
    val controls = remember(context) { SystemControls(context) }
    val notifications by BadgeStore.notifications.collectAsState()
    val listenerConnected by BadgeStore.connected.collectAsState()
    val scope = rememberCoroutineScope()
    val swap = remember { Animatable(1f) }

    DisposableEffect(controls) {
        controls.start()
        onDispose { controls.stop() }
    }

    LaunchedEffect(state.selectedTab, visible, listenerConnected) {
        if (visible) {
            controls.refresh()
            media.refresh()
        }
    }

    val selectTab: (Int) -> Unit = { tab ->
        if (tab != state.selectedTab) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                swap.snapTo(0f)
                state.selectedTab = tab
                swap.animateTo(1f, Motion.Shade)
            }
        }
    }

    val scrimMax = if (blurEnabled) 0.34f else 0.72f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val p = state.progress.value.coerceIn(0f, 1f)
                drawRect(LuxuryTheme.ObsidianDeep, alpha = (if (blurEnabled) 0.56f else 0.88f) * p)
            }
            .pointerInput(Unit) { detectTapGestures { state.close() } }
            .draggable(
                state = rememberDraggableState { dy -> state.dragByPx(dy) },
                orientation = Orientation.Vertical,
                onDragStopped = { v -> state.settlePx(v) },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = state.progress.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = -(1f - p) * 56.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            ShadeHeader(
                onStockShade = {
                    state.close()
                    GestureActions.openNotifications(context)
                },
                onClose = state::close,
            )
            Spacer(Modifier.height(16.dp))
            ShadeTabs(
                selected = state.selectedTab,
                count = notifications.size,
                onSelect = selectTab,
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = swap.value.coerceIn(0f, 1f)
                        alpha = s
                        translationX = (1f - s) * 16.dp.toPx() * if (state.selectedTab == 1) 1f else -1f
                    },
            ) {
                if (state.selectedTab == 0) {
                    NotificationsPane(
                        controls = controls,
                        notifications = notifications,
                        media = media.nowPlaying,
                        focusMode = focusMode,
                        connected = listenerConnected,
                        glass = glass,
                        onMediaOpen = { media.openPlayer(); state.close() },
                        onMediaPrev = media::previous,
                        onMediaPlayPause = media::playPause,
                        onMediaNext = media::next,
                        onEnableAccess = {
                            controls.openNotificationAccess()
                            state.close()
                        },
                        onOpen = { item ->
                            runCatching { item.contentIntent?.send() }
                            state.close()
                        },
                        onDismiss = { item -> BadgeListenerService.dismiss(item.key) },
                        onClearAll = { BadgeListenerService.clearAll() },
                    )
                } else {
                    ControlsPane(
                        controls = controls,
                        media = media.nowPlaying,
                        timer = timer,
                        focusMode = focusMode,
                        onCycleFocusMode = onCycleFocusMode,
                        glass = glass,
                        onMediaOpen = { media.openPlayer(); state.close() },
                        onMediaPrev = media::previous,
                        onMediaPlayPause = media::playPause,
                        onMediaNext = media::next,
                        onLock = {
                            if (!GestureActions.lockScreen()) controls.openAccessibilitySettings()
                            state.close()
                        },
                        onOpenSystemSettings = {
                            controls.openSystemSettings()
                            state.close()
                        },
                        onOpenLauncherSettings = {
                            state.close()
                            onOpenLauncherSettings()
                        },
                        onOpenStockShade = {
                            state.close()
                            GestureActions.openNotifications(context)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShadeHeader(
    onStockShade: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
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
    val dateText = remember(now) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(text = timeText, style = ClockStyle)
            BasicText(text = dateText, style = DateStyle)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderIconButton(icon = ShadeIcon.StockShade, onClick = onStockShade)
            HeaderIconButton(icon = ShadeIcon.Close, onClick = onClose)
        }
    }
}

@Composable
private fun HeaderIconButton(icon: ShadeIcon, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.92f,
        modifier = Modifier
            .size(36.dp)
            .glassCard(ControlGlass.copy(cornerRadius = 18.dp)),
    ) {
        ShadeLineIcon(
            icon = icon,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.Center),
            size = 16.dp,
        )
    }
}

@Composable
private fun ShadeTabs(
    selected: Int,
    count: Int,
    onSelect: (Int) -> Unit,
) {
    val pos = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pos.animateTo(selected.toFloat(), Motion.Shade) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .glassCard(ControlGlass.copy(cornerRadius = 16.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .graphicsLayer { translationX = pos.value * size.width }
                .padding(4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.2f)),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            val notifLabel = if (count > 0) "Notifications  $count" else "Notifications"
            ShadeTabSegment(notifLabel, ShadeIcon.Bell, selected == 0, { onSelect(0) }, Modifier.weight(1f))
            ShadeTabSegment("Controls", ShadeIcon.Sliders, selected == 1, { onSelect(1) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ShadeTabSegment(
    label: String,
    icon: ShadeIcon,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier.fillMaxHeight(),
    ) {
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShadeLineIcon(
                icon = icon,
                tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                size = 16.dp,
            )
            BasicText(
                text = label,
                style = if (isSelected) TabOnStyle else TabOffStyle,
            )
        }
    }
}

@Composable
private fun NotificationsPane(
    controls: SystemControls,
    notifications: List<NotificationItem>,
    media: MediaNowPlaying?,
    focusMode: FocusMode,
    connected: Boolean,
    glass: GlassStyle,
    onMediaOpen: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onEnableAccess: () -> Unit,
    onOpen: (NotificationItem) -> Unit,
    onDismiss: (NotificationItem) -> Unit,
    onClearAll: () -> Unit,
) {
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues()
    var digestExpanded by remember { mutableStateOf(false) }

    val (priorityItems, quietItems) = remember(notifications) {
        val priorityHints = listOf(
            "whatsapp", "telegram", "messages", "mms", "dialer", "phone",
            "signal", "discord", "slack", "gmail", "outlook", "calendar", "securesms",
        )
        notifications.partition { item ->
            val pkg = item.packageName.lowercase()
            priorityHints.any { it in pkg }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Screen 3: Top row of 4 circular champagne-gold quick toggles
        item(key = "notif-quick-row") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                GoldCircleToggle(ShadeIcon.Wifi, controls.wifiActive, controls::openInternetPanel)
                GoldCircleToggle(ShadeIcon.Bluetooth, controls.bluetoothOn, controls::openBluetoothSettings)
                GoldCircleToggle(ShadeIcon.Rotate, controls.autoRotate, controls::toggleAutoRotate)
                GoldCircleToggle(ShadeIcon.Flashlight, controls.torchOn) { controls.toggleFlashlight() }
            }
        }

        if (!connected) {
            item(key = "access-prompt") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassCard(LuxuryTheme.CardGlass)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BasicText("Notification access required", style = CardTitleStyle)
                    BasicText(
                        "Enable Glass Launcher in Notification access to read notifications and control media here.",
                        style = BodyMutedStyle,
                    )
                    Pressable(
                        onClick = onEnableAccess,
                        pressedScale = 0.96f,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LuxuryTheme.Gold),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText("Enable access", style = PrimaryActionStyle)
                        }
                    }
                }
            }
            return@LazyColumn
        }

        if (notifications.isEmpty() && media == null) {
            item(key = "empty") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("No notifications", style = BodyMutedStyle)
                }
            }
            return@LazyColumn
        }

        val hasClearable = notifications.any { it.clearable }
        if (hasClearable) {
            item(key = "clear-all") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Pressable(
                        onClick = onClearAll,
                        pressedScale = 0.94f,
                        modifier = Modifier
                            .height(28.dp)
                            .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 14.dp)),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText("Clear all", style = SmallActionStyle)
                        }
                    }
                }
            }
        }

        items(items = priorityItems, key = { it.key }) { item ->
            NotificationCard(
                item = item,
                glass = glass,
                onOpen = { onOpen(item) },
                onDismiss = { onDismiss(item) },
            )
        }

        if (quietItems.isNotEmpty()) {
            item(key = "quiet-digest-header") {
                val quietLabel = if (focusMode.quietNonPriority) {
                    "Quiet in ${focusMode.label} (${quietItems.size})"
                } else {
                    "Low priority (${quietItems.size})"
                }
                Pressable(
                    onClick = { digestExpanded = !digestExpanded },
                    pressedScale = 0.98f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .glassCard(
                            ControlGlass.copy(
                                cornerRadius = 16.dp,
                                tint = Color.Black.copy(alpha = 0.36f),
                            ),
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        BasicText(text = quietLabel, style = MetaStyle)
                        BasicText(
                            text = if (digestExpanded) "Hide" else "Show",
                            style = SmallActionStyle,
                        )
                    }
                }
            }
            if (digestExpanded) {
                items(items = quietItems, key = { it.key }) { item ->
                    NotificationCard(
                        item = item,
                        glass = glass,
                        onOpen = { onOpen(item) },
                        onDismiss = { onDismiss(item) },
                    )
                }
            }
        }

        // Bottom Media Card with Live Champagne-Gold Waveform
        if (media != null) {
            item(key = "media-card-bottom") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .glassCard(LuxuryTheme.CardGlass)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WaveformBars(
                            playing = media.isPlaying,
                            color = LuxuryTheme.Gold,
                            modifier = Modifier.size(width = 36.dp, height = 24.dp),
                        )
                        Pressable(onClick = onMediaOpen, pressedScale = 0.98f, modifier = Modifier.weight(1f)) {
                            Column {
                                BasicText(media.title, style = CardTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (media.artist.isNotEmpty()) {
                                    BasicText(media.artist, style = MetaStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Pressable(
                            onClick = onMediaPlayPause,
                            pressedScale = 0.88f,
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(LuxuryTheme.Gold),
                        ) {
                            BasicText(
                                text = if (media.isPlaying) "❚❚" else "▶",
                                style = TextStyle(color = LuxuryTheme.ObsidianDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoldCircleToggle(
    icon: ShadeIcon,
    active: Boolean,
    onClick: () -> Unit,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.9f,
        modifier = Modifier
            .size(54.dp)
            .glassCard(
                if (active) LuxuryTheme.GoldActiveGlass.copy(cornerRadius = 27.dp)
                else LuxuryTheme.CardGlass.copy(cornerRadius = 27.dp),
                CircleShape,
            ),
    ) {
        ShadeLineIcon(
            icon = icon,
            tint = if (active) LuxuryTheme.ObsidianDeep else LuxuryTheme.Gold,
            size = 22.dp,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItem,
    glass: GlassStyle,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(item.key) { Animatable(0f) }
    val icon by produceState<ImageBitmap?>(null, item.packageName) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val px = (28 * context.resources.displayMetrics.density).roundToInt()
                context.packageManager.getApplicationIcon(item.packageName).toBitmap(px, px).asImageBitmap()
            }.getOrNull()
        }
    }

    val cardModifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
            translationX = offsetX.value
            alpha = (1f - abs(offsetX.value) / 600f).coerceIn(0.25f, 1f)
        }
        .let { base ->
            if (!item.clearable) base
            else base.pointerInput(item.key) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val threshold = size.width * 0.35f
                        scope.launch {
                            if (abs(offsetX.value) > threshold) {
                                val target = if (offsetX.value > 0f) size.width.toFloat() else -size.width.toFloat()
                                offsetX.animateTo(target, Motion.Shade)
                                onDismiss()
                            } else {
                                offsetX.animateTo(0f, Motion.Shade)
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { offsetX.animateTo(0f, Motion.Shade) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            offsetX.snapTo(offsetX.value + dragAmount)
                        }
                    },
                )
            }
        }

    Pressable(
        onClick = onOpen,
        pressedScale = 0.985f,
        modifier = cardModifier.glassCard(LuxuryTheme.CardGlass),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val bmp = icon
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                    )
                }
                BasicText(
                    text = item.appName,
                    style = MetaStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                BasicText(text = relativeTime(item.postTime), style = MetaStyle)
                if (item.clearable) {
                    Pressable(
                        onClick = onDismiss,
                        pressedScale = 0.86f,
                        modifier = Modifier.size(24.dp),
                    ) {
                        ShadeLineIcon(
                            icon = ShadeIcon.Close,
                            tint = Color.White.copy(alpha = 0.6f),
                            size = 12.dp,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }
            BasicText(
                text = item.title,
                style = CardTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.text.isNotEmpty()) {
                BasicText(
                    text = item.text,
                    style = BodyMutedStyle,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ControlsPane(
    controls: SystemControls,
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    focusMode: FocusMode,
    onCycleFocusMode: () -> Unit,
    glass: GlassStyle,
    onMediaOpen: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onLock: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onOpenStockShade: () -> Unit,
) {
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues()
    var showDial by remember { mutableStateOf(timer.running) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header label matching Control Center mockup
        BasicText(
            text = "CONTROL CENTER",
            style = TextStyle(
                color = LuxuryTheme.GoldMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.2.sp,
            ),
            modifier = Modifier.padding(start = 4.dp),
        )

        // 1. Connectivity 2x2 Capsule Container
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 24.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryCapsuleToggle(
                    icon = ShadeIcon.Wifi,
                    title = "Wi-Fi",
                    subtitle = if (controls.wifiActive) "Connected" else "Tap to set",
                    active = controls.wifiActive,
                    onClick = controls::openInternetPanel,
                    modifier = Modifier.weight(1f),
                )
                LuxuryCapsuleToggle(
                    icon = ShadeIcon.StockShade,
                    title = "Mobile Data",
                    subtitle = "Internet",
                    active = !controls.wifiActive,
                    onClick = controls::openInternetPanel,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryCapsuleToggle(
                    icon = ShadeIcon.Bluetooth,
                    title = "Bluetooth",
                    subtitle = if (controls.bluetoothOn) "On" else "Settings",
                    active = controls.bluetoothOn,
                    onClick = controls::openBluetoothSettings,
                    modifier = Modifier.weight(1f),
                )
                LuxuryCapsuleToggle(
                    icon = ShadeIcon.Bell,
                    title = "Timer",
                    subtitle = if (timer.running) timer.formatted() else "Rotary dial",
                    active = timer.running || showDial,
                    onClick = { showDial = !showDial },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. Vertical Glass Cylinder Sliders (Brightness w/ ticks & Volume w/ wave)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LuxuryCylinderSlider(
                icon = ShadeIcon.Brightness,
                value = controls.brightness,
                showTicks = true,
                showWave = false,
                onValueChange = {
                    if (controls.canWriteSettings) controls.setBrightnessFraction(it)
                    else controls.openWriteSettings()
                },
                modifier = Modifier.width(104.dp),
            )
            LuxuryCylinderSlider(
                icon = ShadeIcon.Volume,
                value = controls.volume,
                showTicks = false,
                showWave = true,
                onValueChange = controls::setMediaVolumeFraction,
                modifier = Modifier.width(104.dp),
            )
            // Compact right-side Focus & Aura tiles filling the balanced row
            Column(
                modifier = Modifier.weight(1f).height(176.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ControlTile(
                    icon = ShadeIcon.Sliders,
                    title = "Luxury Focus",
                    subtitle = focusMode.label,
                    active = focusMode != FocusMode.All,
                    onClick = onCycleFocusMode,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                ControlTile(
                    icon = ShadeIcon.Lock,
                    title = "Lock",
                    subtitle = "Screen off",
                    active = false,
                    onClick = onLock,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }

        if (showDial) {
            RotaryDialCard(
                timer = timer,
                onClose = { showDial = false },
            )
        }

        // 3. Secondary 4-circle row (Hotspot, Scan QR, Power saving, Location)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            LuxuryMiniSquareTile(ShadeIcon.Wifi, "Hotspot", false, controls::openHotspotSettings)
            LuxuryMiniSquareTile(ShadeIcon.StockShade, "Scan QR", false, controls::openCameraScanner)
            LuxuryMiniSquareTile(ShadeIcon.Brightness, "Power save", false, controls::openBatterySaverSettings)
            LuxuryMiniSquareTile(ShadeIcon.Sliders, "Location", false, controls::openLocationSettings)
        }

        // 4. Full 4x3 Quick Settings Tile Grid (matching every element from user's One UI panel)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 24.dp))
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                LuxuryMiniSquareTile(ShadeIcon.Flashlight, "Torch", controls.torchOn, { controls.toggleFlashlight() }, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Wifi, "Wi-Fi Call", false, controls::openWifiCallingSettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.StockShade, "Quick Share", false, controls::openQuickShareSettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Brightness, "Eye comfort", false, controls::openDisplaySettings, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                LuxuryMiniSquareTile(ShadeIcon.Bell, "DND", false, controls::openDndSettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Sliders, "Multi ctrl", false, controls::openBluetoothSettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Lock, "Secure Fldr", false, controls::openSecuritySettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Volume, "Dolby", false, controls::openSoundSettings, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                LuxuryMiniSquareTile(ShadeIcon.Brightness, "Extra dim", false, controls::openAccessibilitySettings, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Rotate, if (controls.autoRotate) "Auto-rot" else "Portrait", controls.autoRotate, controls::toggleAutoRotate, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Settings, "Battery", false, controls::openBatteryProtection, Modifier.weight(1f))
                LuxuryMiniSquareTile(ShadeIcon.Close, "Airplane", false, controls::openAirplaneSettings, Modifier.weight(1f))
            }
        }

        // 5. Bottom Play last song / Live Media Capsule
        Pressable(
            onClick = if (media != null) onMediaPlayPause else onMediaOpen,
            pressedScale = 0.98f,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 26.dp)),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(LuxuryTheme.Gold),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = if (media?.isPlaying == true) "❚❚" else "▶",
                        style = TextStyle(color = LuxuryTheme.ObsidianDeep, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    )
                }
                BasicText(
                    text = media?.title ?: "Play last song",
                    style = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                WaveformBars(
                    playing = media?.isPlaying == true,
                    color = LuxuryTheme.Gold,
                    modifier = Modifier.size(width = 24.dp, height = 16.dp),
                )
            }
        }

        // 6. Bottom Device Control card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText(
                text = "DEVICE CONTROL",
                style = TextStyle(
                    color = LuxuryTheme.GoldMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                ),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FooterButton("Launcher", ShadeIcon.Sliders, onOpenLauncherSettings, Modifier.weight(1f))
                FooterButton("System", ShadeIcon.Settings, onOpenSystemSettings, Modifier.weight(1f))
                FooterButton("Shade", ShadeIcon.StockShade, onOpenStockShade, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CompactMediaBento(
    media: MediaNowPlaying?,
    onOpen: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .glassCard(
                ControlGlass.copy(
                    cornerRadius = 20.dp,
                    tint = Color.Black.copy(alpha = 0.48f),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Pressable(onClick = onOpen, pressedScale = 0.98f, modifier = Modifier.fillMaxWidth()) {
            BasicText(
                text = media?.title ?: "No media playing",
                style = TextStyle(
                    color = if (media != null) Color.White else Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pressable(onClick = onPrev, pressedScale = 0.86f, modifier = Modifier.size(30.dp)) {
                BasicText("⏮", style = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp), modifier = Modifier.align(Alignment.Center))
            }
            Pressable(
                onClick = onPlayPause,
                pressedScale = 0.88f,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            ) {
                BasicText(
                    text = if (media?.isPlaying == true) "❚❚" else "▶",
                    style = TextStyle(color = Color(0xFF141416), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Pressable(onClick = onNext, pressedScale = 0.86f, modifier = Modifier.size(30.dp)) {
                BasicText("⏭", style = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp), modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun VerticalGlassSlider(
    icon: ShadeIcon,
    value: Float,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 1f)
    val iconTint = if (clamped > 0.24f) Color(0xFF141416) else Color.White

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .glassCard(
                ControlGlass.copy(
                    cornerRadius = 26.dp,
                    tint = Color.Black.copy(alpha = 0.44f),
                ),
            )
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onValueChange((1f - offset.y / h).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onValueChange((1f - change.position.y / h).coerceIn(0f, 1f))
                }
            }
            .drawBehind {
                val fillH = (size.height * clamped).coerceIn(0f, size.height)
                if (fillH > 0f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - fillH),
                        size = size.copy(height = fillH),
                        cornerRadius = CornerRadius(24.dp.toPx()),
                    )
                }
            },
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = if (clamped > 0.85f) Color(0xFF141416).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
        )
        ShadeLineIcon(
            icon = icon,
            tint = iconTint,
            size = 20.dp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun CircularToggle(
    icon: ShadeIcon,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.width(64.dp),
    ) {
        Pressable(
            onClick = onClick,
            pressedScale = 0.9f,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.12f)),
        ) {
            ShadeLineIcon(
                icon = icon,
                tint = if (active) Color(0xFF141416) else Color.White,
                size = 20.dp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        BasicText(
            text = label,
            style = TextStyle(color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ControlTile(
    icon: ShadeIcon,
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (active) LuxuryTheme.ObsidianDeep else LuxuryTheme.TextPrimary
    val subColor = if (active) LuxuryTheme.ObsidianDeep.copy(alpha = 0.7f) else LuxuryTheme.TextSecondary

    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(64.dp)
            .glassCard(
                if (active) LuxuryTheme.GoldActiveGlass else LuxuryTheme.CardGlass,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShadeLineIcon(icon = icon, tint = contentColor, size = 18.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = title,
                    style = TextStyle(color = contentColor, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = subtitle,
                    style = TextStyle(color = subColor, fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GlassSliderCard(
    icon: ShadeIcon,
    label: String,
    value: Float,
    hint: String,
    onValueChange: (Float) -> Unit,
    onHintClick: (() -> Unit)?,
) {
    val clamped = value.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(LuxuryTheme.CardGlass)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShadeLineIcon(icon = icon, tint = LuxuryTheme.Gold, size = 16.dp)
            BasicText(text = label, style = RowLabelStyle, modifier = Modifier.weight(1f))
            if (onHintClick != null) {
                Pressable(onClick = onHintClick, pressedScale = 0.94f) {
                    BasicText(text = hint, style = TabOnStyle)
                }
            } else {
                BasicText(text = hint, style = MetaStyle)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(onHintClick != null) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        onValueChange((offset.x / w).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(onHintClick != null) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        onValueChange((change.position.x / w).coerceIn(0f, 1f))
                    }
                }
                .drawBehind {
                    val trackH = 4.dp.toPx()
                    val trackY = (size.height - trackH) / 2f
                    drawRoundRect(
                        color = LuxuryTheme.Gold.copy(alpha = 0.22f),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, trackY),
                        size = size.copy(height = trackH),
                        cornerRadius = CornerRadius(trackH / 2f),
                    )
                    val knobX = (size.width * clamped).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
                    drawRoundRect(
                        color = LuxuryTheme.Gold,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, trackY),
                        size = size.copy(width = knobX, height = trackH),
                        cornerRadius = CornerRadius(trackH / 2f),
                    )
                    drawCircle(
                        color = LuxuryTheme.Gold,
                        radius = 8.dp.toPx(),
                        center = androidx.compose.ui.geometry.Offset(knobX, size.height / 2f),
                    )
                },
        )
    }
}

@Composable
private fun FooterButton(
    label: String,
    icon: ShadeIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(44.dp)
            .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 16.dp)),
    ) {
        Row(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShadeLineIcon(icon = icon, tint = LuxuryTheme.Gold, size = 16.dp)
            BasicText(text = label, style = TabOnStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun relativeTime(postTimeMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - postTimeMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "now"
        diffSec < 3600L -> "${diffSec / 60L}m"
        diffSec < 86_400L -> "${diffSec / 3600L}h"
        else -> "${diffSec / 86_400L}d"
    }
}

private val ClockStyle = TextStyle(
    color = Color.White,
    fontSize = 28.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
)
private val DateStyle = TextStyle(color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
private val TabOnStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val TabOffStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
private val RowLabelStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
private val CardTitleStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
private val BodyMutedStyle = TextStyle(color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, lineHeight = 18.sp)
private val MetaStyle = TextStyle(
    color = Color.White.copy(alpha = 0.58f),
    fontSize = 12.sp,
    fontFeatureSettings = "tnum",
)
private val SmallActionStyle = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
private val PrimaryActionStyle = TextStyle(color = Color(0xFF141416), fontSize = 13.sp, fontWeight = FontWeight.Medium)
