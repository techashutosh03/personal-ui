package com.example.glasslauncher.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.*
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureActions
import com.example.glasslauncher.services.GestureService
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.LocalTilt
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.glass.tiltGlassRim
import com.example.glasslauncher.ui.menu.AppMenuState
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.MediaNowPlaying
import com.example.glasslauncher.ui.widgets.WidgetController
import kotlin.math.abs

private val PillStyle = GlassStyle(
    tint = Color.Black.copy(alpha = 0.42f),
    border = Color.White.copy(alpha = 0.14f),
    highlight = Color.White.copy(alpha = 0.28f),
    cornerRadius = 20.dp,
)
private val AccentStyle = GlassStyle(
    tint = Color.White.copy(alpha = 0.88f),
    border = Color.White.copy(alpha = 0.6f),
    highlight = Color.White,
    cornerRadius = 20.dp,
)
private val RemoveStyle = GlassStyle(
    tint = Color(0xFFFF453A).copy(alpha = 0.55f),
    border = Color.White.copy(alpha = 0.3f),
    highlight = Color.White.copy(alpha = 0.4f),
    cornerRadius = 22.dp,
)

@Composable
fun HomeScreen(
    layout: HomeLayout,
    apps: List<AppModel>,
    widgets: WidgetController,
    gesturePrefs: GesturePrefs,
    glass: GlassStyle,
    menu: AppMenuState,
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onMediaPlayPause: () -> Unit,
    onMediaOpen: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControls: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRadialDial: () -> Unit,
    onOpenSettings: () -> Unit,
    onLaunch: (AppModel) -> Unit,
    dock: @Composable (Modifier) -> Unit,
) {
    val context = LocalContext.current
    val editing = widgets.editing
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val tiltNow = LocalTilt.current
    val pagerState = rememberPagerState { layout.pageCount + if (widgets.editing) 1 else 0 }
    val drag = remember { HomeDrag() }
    var appPicker by remember { mutableStateOf(false) }
    var openFolderId by remember { mutableStateOf<String?>(null) }

    val widgetIds = widgets.widgetIds

    LaunchedEffect(layout.loaded, layout.seeded, apps) {
        if (layout.loaded && !layout.seeded && apps.isNotEmpty()) {
            layout.seedIfNeeded(apps.map { it.key })
        }
    }
    LaunchedEffect(layout.loaded, appsByKey, widgetIds, layout.cols, layout.rows) {
        layout.sync(appsByKey.keys, widgetIds, pagerState.currentPage) {
            widgetSpan(context, it, layout.cols, layout.rows)
        }
    }
    LaunchedEffect(editing, layout.loaded) {
        if (!editing) { appPicker = false; layout.compact() }
    }
    LaunchedEffect(layout.pageResetTick) {
        if (layout.pageResetTick > 0) {
            openFolderId = null
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0, animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f))
            }
        }
    }
    BackHandler(enabled = editing) { widgets.editing = false }

    val onHome = remember(layout.items) {
        buildSet {
            for (item in layout.items) {
                when (item) {
                    is HomeApp -> add(item.appKey)
                    is HomeFolder -> addAll(item.appKeys)
                    is HomeWidget -> Unit
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().displayCutoutPadding().statusBarsPadding()) {
            TopStrip(
                editing = editing,
                drag = drag,
                gesturePrefs = gesturePrefs,
                media = media,
                timer = timer,
                onOpenNotifications = onOpenNotifications,
                onOpenControls = onOpenControls,
                onAddApp = { appPicker = true },
                onAddWidget = { widgets.pickerOpen = true },
                onOpenSettings = onOpenSettings,
                onDone = { widgets.editing = false },
            )
            if (!editing) {
                // Top luxury search pill + Bento Media/Calendar hero row
                Pressable(
                    onClick = onOpenSearch,
                    pressedScale = 0.98f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 4.dp, bottom = 12.dp)
                        .height(44.dp)
                        .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 22.dp)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SearchGlyph(tint = LuxuryTheme.Gold, modifier = Modifier.size(16.dp))
                        BasicText(
                            text = "Search apps, commands, math",
                            style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 13.sp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                LuxuryHeroRow(
                    media = media,
                    onMediaOpen = onMediaOpen,
                    onMediaPrev = { },
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = { },
                    onCalendarTap = onOpenNotifications,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                )
            }
            HomePager(
                layout = layout,
                pagerState = pagerState,
                apps = appsByKey,
                editing = editing,
                drag = drag,
                glass = glass,
                menu = menu,
                hostViewFor = { id -> widgets.createHostView(id) },
                onRemoveWidget = { id -> widgets.remove(id) },
                onResizeWidget = { id, sx, sy -> layout.resizeWidget(id, sx, sy) },
                onLaunch = onLaunch,
                onOpenFolder = { folder -> openFolderId = folder.folderId },
                onEnterEdit = { widgets.editing = true },
                onExitEdit = { widgets.editing = false },
                onEmptyDoubleTap = { GestureActions.lockScreen() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        // Spatial 3D parallax depth plane driven by phone tilt (120Hz hardware layer)
                        translationX = tiltNow.x * 10.dp.toPx()
                        translationY = tiltNow.y * 8.dp.toPx()
                    },
            )
            PageDots(pagerState, pagerState.pageCount)
            if (!editing) {
                NowBarPill(
                    media = media,
                    timer = timer,
                    onPlayPause = onMediaPlayPause,
                    onOpenMedia = onMediaOpen,
                    onOpenNotifications = onOpenNotifications,
                    onOpenControls = onOpenControls,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // FloatingDock + detached round glass Search bubble at thumb reach (bottom right).
            val tilt = LocalTilt.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                dock(
                    Modifier
                        .weight(1f, fill = false)
                        .tiltGlassRim(tilt, cornerRadius = 28.dp, intensity = 0.22f),
                )
                if (!editing) {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(end = 16.dp, top = 12.dp, bottom = 12.dp)
                            .size(56.dp)
                            .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 28.dp), CircleShape)
                            .tiltGlassRim(tilt, cornerRadius = 28.dp, intensity = 0.32f)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { onOpenSearch() },
                                    onLongPress = { onOpenRadialDial() },
                                )
                            },
                    ) {
                        SearchGlyph(tint = LuxuryTheme.Gold, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }

        AppPickerSheet(
            visible = appPicker && editing,
            apps = apps,
            onHome = onHome,
            onPick = { layout.addApp(it.key, pagerState.currentPage) },
            onDismiss = { appPicker = false },
        )

        val activeFolder = openFolderId?.let { id ->
            layout.items.firstOrNull { it is HomeFolder && it.folderId == id } as? HomeFolder
        }
        if (activeFolder != null) {
            val folderApps = remember(activeFolder.appKeys, appsByKey) {
                activeFolder.appKeys.mapNotNull { appsByKey[it] }
            }
            HomeFolderOverlay(
                folder = activeFolder,
                apps = folderApps,
                onLaunch = onLaunch,
                onRename = { layout.renameFolder(activeFolder.folderId, it) },
                onRemoveApp = { layout.removeAppFromFolder(activeFolder.folderId, it) },
                onDismiss = { openFolderId = null },
            )
        }
    }
}

@Composable
private fun TopStrip(
    editing: Boolean,
    drag: HomeDrag,
    gesturePrefs: GesturePrefs,
    media: MediaNowPlaying?,
    timer: FocusTimerState,
    onOpenNotifications: () -> Unit,
    onOpenControls: () -> Unit,
    onAddApp: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenSettings: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val badgesOn by BadgeStore.connected.collectAsState()
    val lockOn by GestureService.connected.collectAsState()

    fun openSettings(action: String) =
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    Box(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (drag.item != null) {
            RemoveZone(active = drag.overRemove)
        } else if (editing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("＋ App", onClick = onAddApp)
                    Pill("＋ Widget", onClick = onAddWidget)
                    Pill(
                        if (gesturePrefs.swipeDown == SwipeDownAction.Notifications) "Swipe ↓ Alerts" else "Swipe ↓ Search",
                        onClick = { gesturePrefs.toggleSwipeDown() },
                    )
                    Pill("Settings", onClick = onOpenSettings)
                    if (!badgesOn) Pill("Enable badges") { openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
                    if (!lockOn) Pill("Enable lock gesture") { openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
                }
                Spacer(Modifier.width(8.dp))
                Pill("Done", accent = true, onClick = onDone)
            }
        } else {
            GlassStatusBar(
                media = media,
                timer = timer,
                onOpenNotifications = onOpenNotifications,
                onOpenControls = onOpenControls,
            )
        }
    }
}

@Composable
private fun RemoveZone(active: Boolean) {
    val scale by animateFloatAsState(
        if (active) 1.1f else 1f, spring(dampingRatio = 0.7f, stiffness = 700f), label = "removeScale",
    )
    val style = if (active) RemoveStyle else PillStyle
    BasicText(
        "✕  Remove",
        style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glassCard(style, RoundedCornerShape(style.cornerRadius))
            .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun Pill(text: String, accent: Boolean = false, onClick: () -> Unit) {
    val style = if (accent) AccentStyle else PillStyle
    Pressable(onClick = onClick, modifier = Modifier) {
        BasicText(
            text,
            style = TextStyle(
                color = if (accent) Color.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier
                .glassCard(style, RoundedCornerShape(style.cornerRadius))
                .padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun SearchGlyph(tint: Color = LuxuryTheme.Gold, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val r = size.minDimension * 0.32f
        val cx = size.width * 0.44f
        val cy = size.height * 0.44f
        drawCircle(
            color = tint,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(cx + r * 0.72f, cy + r * 0.72f),
            end = Offset(size.width * 0.86f, size.height * 0.86f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

@Composable
private fun PageDots(state: PagerState, count: Int) {
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        if (count < 2) return@Canvas
        val r = 3.dp.toPx()
        val gap = 14.dp.toPx()
        val total = (count - 1) * gap
        val pos = state.currentPage + state.currentPageOffsetFraction
        for (i in 0 until count) {
            val f = (1f - abs(i - pos)).coerceIn(0f, 1f)
            drawCircle(
                Color.White.copy(alpha = 0.35f + 0.65f * f),
                radius = r * (1f + 0.25f * f),
                center = Offset(size.width / 2f - total / 2f + i * gap, size.height / 2f),
            )
        }
    }
}
