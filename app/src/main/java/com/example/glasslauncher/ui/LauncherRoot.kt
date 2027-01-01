package com.example.glasslauncher.ui

import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.IconPackInfo
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.FocusMode
import com.example.glasslauncher.data.prefs.FocusModePrefs
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.HomeLayout
import com.example.glasslauncher.data.prefs.IconFinish
import com.example.glasslauncher.data.prefs.LauncherPrefs
import com.example.glasslauncher.data.prefs.LocalIconFinish
import com.example.glasslauncher.data.prefs.LocalIconShape
import com.example.glasslauncher.data.prefs.SwipeDownAction
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.data.prefs.UsagePrefs
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureActions
import com.example.glasslauncher.ui.common.BezelPressFeedback
import com.example.glasslauncher.ui.common.VolumeHudOverlay
import com.example.glasslauncher.ui.drawer.AppDrawer
import com.example.glasslauncher.ui.drawer.DrawerState
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.LocalTilt
import com.example.glasslauncher.ui.glass.WindowBackdropBlur
import com.example.glasslauncher.ui.glass.rememberBlurEnabled
import com.example.glasslauncher.ui.glass.rememberTiltState
import com.example.glasslauncher.ui.home.FloatingDock
import com.example.glasslauncher.ui.home.HomeScreen
import com.example.glasslauncher.ui.home.LocalBadgeCounts
import com.example.glasslauncher.ui.home.RadialAppDial
import com.example.glasslauncher.ui.menu.AppMenuHost
import com.example.glasslauncher.ui.menu.AppMenuState
import com.example.glasslauncher.ui.menu.LocalAppMenu
import com.example.glasslauncher.ui.search.SearchOverlay
import com.example.glasslauncher.ui.search.SearchState
import com.example.glasslauncher.ui.settings.SettingsSheet
import com.example.glasslauncher.ui.shade.FocusTimerState
import com.example.glasslauncher.ui.shade.GlassShade
import com.example.glasslauncher.ui.shade.MediaControllerState
import com.example.glasslauncher.ui.shade.PowerMenuOverlay
import com.example.glasslauncher.ui.shade.ShadeState
import com.example.glasslauncher.ui.standby.AodOverlay
import com.example.glasslauncher.ui.standby.StandByOverlay
import com.example.glasslauncher.ui.widgets.WidgetController
import com.example.glasslauncher.ui.widgets.WidgetPicker
import kotlin.math.abs

/**
 * One vertical drag, three destinations. The first non-zero delta after touch-down picks the
 * mode and it stays locked until release:
 *   up                      -> drawer (follows the finger)
 *   down, setting=Spotlight -> search (follows the finger)
 *   down, setting=Alerts    -> in-launcher Glass Shade & Controls (follows the finger)
 */
private class HomeGestures(
    private val drawer: DrawerState,
    private val search: SearchState,
    private val shade: ShadeState,
    private val prefs: GesturePrefs,
) {
    private enum class Mode { None, Drawer, Search, Shade }

    private var mode = Mode.None

    fun onDelta(dy: Float, startXFraction: Float, splitXFraction: Float = 0.5f) {
        if (mode == Mode.None && dy != 0f) {
            mode = when {
                dy < 0f -> Mode.Drawer
                prefs.swipeDown == SwipeDownAction.Notifications -> {
                    // Split shade at the notch center: right opens Control Panel, left opens Notifications.
                    shade.selectedTab = if (startXFraction >= splitXFraction) 1 else 0
                    Mode.Shade
                }
                else -> Mode.Search
            }
        }
        when (mode) {
            Mode.Drawer -> drawer.dragByPx(dy)
            Mode.Search -> search.dragByPx(dy)
            Mode.Shade -> shade.dragByPx(dy)
            Mode.None -> Unit
        }
    }

    fun onStop(velocityY: Float) {
        when (mode) {
            Mode.Drawer -> drawer.settlePx(velocityY)
            Mode.Search -> search.settlePx(velocityY)
            Mode.Shade -> shade.settlePx(velocityY)
            Mode.None -> Unit
        }
        mode = Mode.None
    }
}

@Composable
fun LauncherRoot(
    apps: List<AppModel>,
    iconPacks: List<IconPackInfo>,
    glass: GlassStyle,
    drawer: DrawerState,
    search: SearchState,
    shade: ShadeState,
    widgets: WidgetController,
    gesturePrefs: GesturePrefs,
    themePrefs: ThemePrefs,
    focusModePrefs: FocusModePrefs,
    launcherPrefs: LauncherPrefs,
    usagePrefs: UsagePrefs,
    layout: HomeLayout,
    pins: DockPins,
    menu: AppMenuState,
    settingsOpen: Boolean,
    standByOpen: Boolean,
    volumePulseTick: Int,
    volumePulseUp: Boolean,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onOpenStandBy: () -> Unit,
    onCloseStandBy: () -> Unit,
    onAppInfo: (AppModel) -> Unit,
    onLaunch: (AppModel) -> Unit,
) {
    val editingNow by rememberUpdatedState(widgets.editing)
    val context = LocalContext.current
    val rootView = LocalView.current
    val media = remember(context) { MediaControllerState(context) }
    val timer = remember { FocusTimerState() }
    var radialOpen by remember { mutableStateOf(false) }
    var aodOpen by remember { mutableStateOf(false) }
    var powerMenuOpen by remember { mutableStateOf(false) }

    // Auto-StandBy when charging sideways (landscape)
    val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    DisposableEffect(isLandscape, context) {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (isLandscape && charging && !standByOpen) onOpenStandBy()
        onDispose { }
    }

    DisposableEffect(media) {
        media.start()
        onDispose { media.stop() }
    }

    val blurEnabled = rememberBlurEnabled() && launcherPrefs.adaptiveBlur
    WindowBackdropBlur(
        enabled = blurEnabled,
        progress = { maxOf(drawer.progress.value, search.progress.value, shade.progress.value) },
    )

    val homeGestures = remember(drawer, search, shade, gesturePrefs) {
        HomeGestures(
            drawer = drawer,
            search = search,
            shade = shade,
            prefs = gesturePrefs,
        )
    }

    // Not read here, so the root never recomposes on badge changes; each badge reads it itself.
    val badgeCounts = BadgeStore.counts.collectAsState()
    val tilt by rememberTiltState(enabled = !standByOpen)
    val frequentApps = remember(apps, launcherPrefs.hiddenKeys, usagePrefs.version) {
        usagePrefs.topApps(apps, hiddenKeys = launcherPrefs.hiddenKeys, limit = 4)
    }

    CompositionLocalProvider(
        LocalBadgeCounts provides badgeCounts,
        LocalAppMenu provides menu,
        LocalIconShape provides launcherPrefs.iconShape,
        LocalIconFinish provides launcherPrefs.iconFinish,
        LocalTilt provides tilt,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    val h = it.height.toFloat().coerceAtLeast(1f)
                    drawer.heightPx = h
                    search.travelPx = h * 0.3f
                    shade.travelPx = h * 0.55f
                },
        ) {
            // Add a subtle obsidian luxury vignette so gold hairlines pop cleanly over any wallpaper
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(color = com.example.glasslauncher.ui.glass.LuxuryTheme.ObsidianDeep.copy(alpha = 0.38f))
                    },
            )
            // Home layer: yields to consumed child drags (HomePager drag/HorizontalPager)
            // and ignores horizontal-dominant swipes so page flips never open Drawer/Search.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(homeGestures) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (editingNow) return@awaitEachGesture
                            val slop = viewConfiguration.touchSlop
                            var totalDx = 0f
                            var totalDy = 0f
                            var locked = false
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) {
                                    if (locked) homeGestures.onStop(0f)
                                    return@awaitEachGesture
                                }
                                if (!change.pressed) {
                                    if (locked) homeGestures.onStop(tracker.calculateVelocity().y)
                                    return@awaitEachGesture
                                }
                                val delta = change.positionChange()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                if (!locked) {
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (abs(totalDx) > slop || abs(totalDy) > slop) {
                                        if (abs(totalDx) > abs(totalDy)) return@awaitEachGesture
                                        locked = true
                                        change.consume()
                                        val startXFrac = if (size.width > 0) down.position.x / size.width.toFloat() else 0f
                                        val cutout = ViewCompat.getRootWindowInsets(rootView)?.displayCutout
                                        val topRect = cutout?.boundingRects?.firstOrNull { it.top <= cutout.safeInsetTop && it.width() > 0 }
                                        val splitXFrac = if (topRect != null && size.width > 0) {
                                            (topRect.exactCenterX() / size.width.toFloat()).coerceIn(0.25f, 0.75f)
                                        } else {
                                            0.5f
                                        }
                                        homeGestures.onDelta(totalDy, startXFrac, splitXFrac)
                                    }
                                } else {
                                    change.consume()
                                    if (delta.y != 0f) homeGestures.onDelta(delta.y, 0f)
                                }
                            }
                            if (locked) homeGestures.onStop(tracker.calculateVelocity().y)
                        }
                    }
                    .graphicsLayer {
                        val p = maxOf(drawer.progress.value, search.progress.value, shade.progress.value)
                            .coerceIn(0f, 1f)
                        alpha = 1f - p
                        scaleX = 1f - 0.06f * p
                        scaleY = 1f - 0.06f * p
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            ) {
                HomeScreen(
                    layout = layout,
                    apps = apps,
                    widgets = widgets,
                    gesturePrefs = gesturePrefs,
                    glass = glass,
                    menu = menu,
                    media = media.nowPlaying,
                    timer = timer,
                    onMediaPlayPause = media::playPause,
                    onMediaOpen = media::openPlayer,
                    onOpenNotifications = { shade.open(tab = 0) },
                    onOpenControls = { shade.open(tab = 1) },
                    onOpenSearch = { search.open() },
                    onOpenRadialDial = { radialOpen = true },
                    onOpenSettings = onOpenSettings,
                    onLaunch = onLaunch,
                    dock = { mod ->
                        FloatingDock(
                            apps = pins.dock,
                            glass = glass,
                            onLaunch = onLaunch,
                            onReorder = { pins.reorder(it) },
                            modifier = mod,
                        )
                    },
                )
            }

            AppDrawer(
                state = drawer,
                apps = apps,
                frequentApps = frequentApps,
                hiddenKeys = launcherPrefs.hiddenKeys,
                glass = glass,
                blurEnabled = blurEnabled,
                onLaunch = { app ->
                    onLaunch(app)
                    drawer.close()
                },
                onSearch = {
                    search.open()
                    drawer.close()
                },
            )

            SearchOverlay(
                state = search,
                glass = glass,
                blurEnabled = blurEnabled,
                onCommand = { cmd ->
                    when (cmd.id) {
                        "lock" -> GestureActions.lockScreen()
                        "torch" -> runCatching {
                            val cm = context.getSystemService(CameraManager::class.java)
                            val camId = cm.cameraIdList.firstOrNull()
                            if (camId != null) cm.setTorchMode(camId, true)
                        }
                        "wifi" -> runCatching {
                            context.startActivity(
                                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        "timer" -> {
                            timer.setMinutes(cmd.arg.coerceIn(1, 60))
                            timer.toggleStart()
                            shade.open(tab = 1)
                        }
                        "standby" -> onOpenStandBy()
                        "default" -> launcherPrefs.selectIconFinish(IconFinish.Default)
                        "dark" -> launcherPrefs.selectIconFinish(IconFinish.Dark)
                        "tinted" -> launcherPrefs.selectIconFinish(IconFinish.Tinted)
                        "clear" -> launcherPrefs.selectIconFinish(IconFinish.Clear)
                        "work" -> focusModePrefs.select(FocusMode.Work, launcherPrefs)
                        "personal" -> focusModePrefs.select(FocusMode.Personal, launcherPrefs)
                        "gym" -> focusModePrefs.select(FocusMode.Gym, launcherPrefs)
                        "sleep" -> focusModePrefs.select(FocusMode.Sleep, launcherPrefs)
                    }
                },
                onLaunchApp = onLaunch,
            )

            GlassShade(
                state = shade,
                media = media,
                timer = timer,
                focusMode = focusModePrefs.mode,
                onCycleFocusMode = { focusModePrefs.cycle(launcherPrefs) },
                glass = glass,
                blurEnabled = blurEnabled,
                onOpenLauncherSettings = onOpenSettings,
            )

            // Topmost. Not composed while closed, so it costs nothing and can't eat touches.
            if (widgets.pickerOpen) {
                WidgetPicker(controller = widgets, onDismiss = { widgets.pickerOpen = false })
            }

            if (settingsOpen) {
                SettingsSheet(
                    apps = apps,
                    iconPacks = iconPacks,
                    themePrefs = themePrefs,
                    focusModePrefs = focusModePrefs,
                    gesturePrefs = gesturePrefs,
                    launcherPrefs = launcherPrefs,
                    pins = pins,
                    layout = layout,
                    onOpenStandBy = {
                        onCloseSettings()
                        onOpenStandBy()
                    },
                    onOpenAod = {
                        onCloseSettings()
                        aodOpen = true
                    },
                    onOpenPowerMenu = {
                        onCloseSettings()
                        powerMenuOpen = true
                    },
                    onDismiss = onCloseSettings,
                )
            }

            if (radialOpen) {
                val dialApps = remember(apps, launcherPrefs.hiddenKeys, usagePrefs.version) {
                    val top = usagePrefs.topApps(apps, hiddenKeys = launcherPrefs.hiddenKeys, limit = 6)
                    if (top.size >= 4) top else (top + apps.filterNot { it.key in launcherPrefs.hiddenKeys }).distinctBy { it.key }.take(6)
                }
                RadialAppDial(
                    apps = dialApps,
                    onLaunch = onLaunch,
                    onDismiss = { radialOpen = false },
                )
            }

            AppMenuHost(
                state = menu,
                pins = pins,
                launcherPrefs = launcherPrefs,
                onAppInfo = onAppInfo,
            )

            // Hardware volume button bezel curve + liquid-fill Volume HUD
            BezelPressFeedback(tick = volumePulseTick, isUp = volumePulseUp)
            VolumeHudOverlay(tick = volumePulseTick)

            if (powerMenuOpen) {
                PowerMenuOverlay(
                    onLock = { GestureActions.lockScreen() },
                    onOpenStandBy = onOpenStandBy,
                    onOpenAod = { aodOpen = true },
                    onDismiss = { powerMenuOpen = false },
                )
            }

            if (aodOpen) {
                AodOverlay(onDismiss = { aodOpen = false })
            }

            if (standByOpen) {
                StandByOverlay(
                    media = media.nowPlaying,
                    timer = timer,
                    onDismiss = onCloseStandBy,
                )
            }
        }
    }
}
