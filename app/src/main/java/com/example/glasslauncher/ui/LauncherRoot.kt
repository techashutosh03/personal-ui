package com.example.glasslauncher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.HomeLayout
import com.example.glasslauncher.data.prefs.SwipeDownAction
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureActions
import com.example.glasslauncher.ui.drawer.AppDrawer
import com.example.glasslauncher.ui.drawer.DrawerState
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.WindowBackdropBlur
import com.example.glasslauncher.ui.glass.rememberBlurEnabled
import com.example.glasslauncher.ui.home.FloatingDock
import com.example.glasslauncher.ui.home.HomeScreen
import com.example.glasslauncher.ui.home.LocalBadgeCounts
import com.example.glasslauncher.ui.menu.AppMenuHost
import com.example.glasslauncher.ui.menu.AppMenuState
import com.example.glasslauncher.ui.menu.LocalAppMenu
import com.example.glasslauncher.ui.search.SearchOverlay
import com.example.glasslauncher.ui.search.SearchState
import com.example.glasslauncher.ui.settings.SettingsSheet
import com.example.glasslauncher.ui.widgets.WidgetController
import com.example.glasslauncher.ui.widgets.WidgetPicker
import kotlin.math.abs

/**
 * One vertical drag, three destinations. The first non-zero delta after touch-down picks the
 * mode and it stays locked until release:
 *   up                      -> drawer (follows the finger)
 *   down, setting=Spotlight -> search (follows the finger)
 *   down, setting=Alerts    -> notification shade (fires once, no tracking)
 */
private class HomeGestures(
    private val drawer: DrawerState,
    private val search: SearchState,
    private val prefs: GesturePrefs,
    private val shadeThresholdPx: Float,
    private val onShade: () -> Unit,
) {
    private enum class Mode { None, Drawer, Search, Shade }

    private var mode = Mode.None
    private var shadeTravel = 0f
    private var shadeFired = false

    fun onDelta(dy: Float) {
        if (mode == Mode.None && dy != 0f) {
            mode = when {
                dy < 0f -> Mode.Drawer
                prefs.swipeDown == SwipeDownAction.Notifications -> Mode.Shade
                else -> Mode.Search
            }
            shadeTravel = 0f
            shadeFired = false
        }
        when (mode) {
            Mode.Drawer -> drawer.dragByPx(dy)
            Mode.Search -> search.dragByPx(dy)
            Mode.Shade -> if (!shadeFired) {
                shadeTravel = (shadeTravel + dy).coerceAtLeast(0f) // reversing cancels progress
                if (shadeTravel >= shadeThresholdPx) {
                    shadeFired = true
                    onShade()
                }
            }
            Mode.None -> Unit
        }
    }

    fun onStop(velocityY: Float) {
        when (mode) {
            Mode.Drawer -> drawer.settlePx(velocityY)
            Mode.Search -> search.settlePx(velocityY)
            // A short, fast flick should count even if it never reached the distance threshold.
            Mode.Shade -> if (!shadeFired && shadeTravel > 0f && velocityY > FLICK_PX_PER_S) onShade()
            Mode.None -> Unit
        }
        mode = Mode.None
    }

    private companion object {
        const val FLICK_PX_PER_S = 1500f
    }
}

@Composable
fun LauncherRoot(
    apps: List<AppModel>,
    glass: GlassStyle,
    drawer: DrawerState,
    search: SearchState,
    widgets: WidgetController,
    gesturePrefs: GesturePrefs,
    themePrefs: ThemePrefs,
    layout: HomeLayout,
    pins: DockPins,
    menu: AppMenuState,
    settingsOpen: Boolean,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onAppInfo: (AppModel) -> Unit,
    onLaunch: (AppModel) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shadePx = with(LocalDensity.current) { 48.dp.toPx() }
    val editingNow by rememberUpdatedState(widgets.editing)

    val blurEnabled = rememberBlurEnabled()
    WindowBackdropBlur(
        enabled = blurEnabled,
        progress = { maxOf(drawer.progress.value, search.progress.value) },
    )

    val homeGestures = remember(drawer, search, gesturePrefs, shadePx) {
        HomeGestures(
            drawer = drawer,
            search = search,
            prefs = gesturePrefs,
            shadeThresholdPx = shadePx,
            onShade = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                // If neither the service nor the hidden API works, don't swallow the gesture.
                if (!GestureActions.openNotifications(context)) search.open()
            },
        )
    }

    // Not read here, so the root never recomposes on badge changes; each badge reads it itself.
    val badgeCounts = BadgeStore.counts.collectAsState()

    CompositionLocalProvider(
        LocalBadgeCounts provides badgeCounts,
        LocalAppMenu provides menu,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    val h = it.height.toFloat().coerceAtLeast(1f)
                    drawer.heightPx = h
                    search.travelPx = h * 0.3f
                },
        ) {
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
                                        homeGestures.onDelta(totalDy)
                                    }
                                } else {
                                    change.consume()
                                    if (delta.y != 0f) homeGestures.onDelta(delta.y)
                                }
                            }
                            if (locked) homeGestures.onStop(tracker.calculateVelocity().y)
                        }
                    }
                    .graphicsLayer {
                        val p = maxOf(drawer.progress.value, search.progress.value).coerceIn(0f, 1f)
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
                onLaunchApp = onLaunch,
            )

            // Topmost. Not composed while closed, so it costs nothing and can't eat touches.
            if (widgets.pickerOpen) {
                WidgetPicker(controller = widgets, onDismiss = { widgets.pickerOpen = false })
            }

            if (settingsOpen) {
                SettingsSheet(
                    themePrefs = themePrefs,
                    gesturePrefs = gesturePrefs,
                    onDismiss = onCloseSettings,
                )
            }

            AppMenuHost(state = menu, pins = pins, onAppInfo = onAppInfo)
        }
    }
}
