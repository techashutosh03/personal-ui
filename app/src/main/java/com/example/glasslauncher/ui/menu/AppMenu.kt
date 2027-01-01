package com.example.glasslauncher.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.LauncherPrefs
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlin.math.roundToInt

@Immutable
class MenuTarget(val app: AppModel, val anchor: Rect)

@Stable
class AppMenuState {
    var target by mutableStateOf<MenuTarget?>(null)
        private set

    fun show(app: AppModel, anchor: Rect) { target = MenuTarget(app, anchor) }
    fun dismiss() { target = null }
}

val LocalAppMenu = staticCompositionLocalOf<AppMenuState> {
    error("LocalAppMenu not provided")
}

/** Callback for AppIcon.onLongPress: opens the context menu anchored on the icon. */
@Composable
fun rememberAppMenuOpener(app: AppModel): (Rect) -> Unit {
    val menu = LocalAppMenu.current
    return remember(menu, app.key) { { rect: Rect -> menu.show(app, rect) } }
}

private class MenuItem(val label: String, val enabled: Boolean = true, val action: () -> Unit)

private val MenuWidth = 232.dp
private val HeaderHeight = 44.dp
private val ItemHeight = 48.dp

/** Topmost layer. Not composed while closed. */
@Composable
fun AppMenuHost(
    state: AppMenuState,
    pins: DockPins,
    launcherPrefs: LauncherPrefs,
    onAppInfo: (AppModel) -> Unit,
) {
    val target = state.target ?: return
    BackHandler { state.dismiss() }
    key(target.app.key) {
        MenuLayer(target, pins, launcherPrefs, onDismiss = state::dismiss, onAppInfo = onAppInfo)
    }
}

@Composable
private fun MenuLayer(
    target: MenuTarget,
    pins: DockPins,
    launcherPrefs: LauncherPrefs,
    onDismiss: () -> Unit,
    onAppInfo: (AppModel) -> Unit,
) {
    val app = target.app
    val hidden = launcherPrefs.isHidden(app.key)
    val locked = launcherPrefs.isLocked(app.key)
    val items = buildList {
        when {
            pins.isPinned(app) -> add(MenuItem("Remove from Dock") { pins.unpin(app) })
            pins.isFull -> add(MenuItem("Dock is full", enabled = false) {})
            else -> add(MenuItem("Add to Dock") { pins.pin(app) })
        }
        if (locked) {
            add(MenuItem("Remove app lock") { launcherPrefs.toggleLock(app.key) })
        } else {
            add(MenuItem("Lock with biometrics") { launcherPrefs.toggleLock(app.key) })
        }
        if (hidden) {
            add(MenuItem("Unhide from drawer") { launcherPrefs.unhide(app.key) })
        } else {
            add(MenuItem("Hide from drawer") { launcherPrefs.hide(app.key) })
        }
        add(MenuItem("App info") { onAppInfo(app) })
    }

    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Motion.Menu) }

    val density = LocalDensity.current
    val topInset = WindowInsets.statusBars.getTop(density)
    val bottomInset = WindowInsets.navigationBars.getBottom(density)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = (0.25f * pop.value).coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val w = with(density) { MenuWidth.toPx() }
        val h = with(density) { (HeaderHeight + ItemHeight * items.size + 8.dp).toPx() }
        val margin = with(density) { 12.dp.toPx() }
        val gap = with(density) { 8.dp.toPx() }
        val a = target.anchor

        val x = (a.center.x - w / 2f).coerceIn(margin, maxOf(margin, screenW - w - margin))
        val below = a.bottom + gap
        val fitsBelow = below + h <= screenH - bottomInset - margin
        val y = if (fitsBelow) below else maxOf(topInset + margin, a.top - gap - h)
        val pivotX = ((a.center.x - x) / w).coerceIn(0f, 1f)
        val pivotY = if (fitsBelow) 0f else 1f

        Column(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .width(MenuWidth)
                .graphicsLayer {
                    val p = pop.value
                    val s = (0.8f + 0.2f * p).coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                }
                .glassCard(
                    ControlGlass.copy(cornerRadius = 20.dp, tint = Color.Black.copy(alpha = 0.55f)),
                )
                .pointerInput(Unit) { detectTapGestures { } } // taps inside don't dismiss
                .padding(bottom = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(app.icon, null, Modifier.size(26.dp))
                BasicText(app.label, style = HeaderStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            items.forEach { item ->
                Pressable(
                    onClick = { if (item.enabled) { item.action(); onDismiss() } },
                    pressedScale = 0.98f,
                    modifier = Modifier.fillMaxWidth().height(ItemHeight),
                ) {
                    BasicText(
                        text = item.label,
                        style = if (item.enabled) ItemStyle else DisabledStyle,
                        modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

private val HeaderStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
private val ItemStyle = TextStyle(color = Color.White, fontSize = 16.sp)
private val DisabledStyle = TextStyle(color = Color.White.copy(alpha = 0.4f), fontSize = 16.sp)
