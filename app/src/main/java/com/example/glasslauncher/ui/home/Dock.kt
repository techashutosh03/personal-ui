package com.example.glasslauncher.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.LocalIconFinish
import com.example.glasslauncher.data.prefs.LocalIconShape
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.menu.LocalAppMenu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val SlotWidth = 64.dp

// ---- reorder state --------------------------------------------------------------------------

/** State for one dock drag. Offsets are read in the draw phase; only slot crossings recompose. */
@Stable
class DockDrag(private val scope: CoroutineScope) {
    var key by mutableStateOf<String?>(null); private set
    var origin by mutableIntStateOf(-1); private set
    var target by mutableIntStateOf(-1); private set
    val x = Animatable(0f)

    var slotPx = 1f
    var count = 0
    var onTick: () -> Unit = {}

    private var raw = 0f
    private var live = false

    fun shiftFor(index: Int): Float {
        if (key == null || index == origin) return 0f
        return when {
            target > origin && index in (origin + 1)..target -> -slotPx
            target < origin && index in target until origin -> slotPx
            else -> 0f
        }
    }

    fun start(k: String, index: Int) {
        if (key != null) { live = false; return } // previous drag is still settling
        live = true
        key = k
        origin = index
        target = index
        raw = 0f
        scope.launch(start = CoroutineStart.UNDISPATCHED) { x.snapTo(0f) }
    }

    fun delta(dx: Float) {
        if (!live) return
        raw = (raw + dx).coerceIn(-origin * slotPx, (count - 1 - origin) * slotPx)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { x.snapTo(raw) }
        val t = (origin + (raw / slotPx).roundToInt()).coerceIn(0, count - 1)
        if (t != target) { target = t; onTick() }
    }

    /** Released. Springs into the target slot, then commits and resets in one step. */
    fun end(moved: Boolean, commit: (from: Int, to: Int) -> Unit, onTap: () -> Unit) {
        if (!live) return
        live = false
        scope.launch {
            x.animateTo((target - origin) * slotPx, Motion.Reorder)
            if (target != origin) commit(origin, target)
            key = null; origin = -1; target = -1
            x.snapTo(0f)
        }
        if (!moved) onTap()
    }

    fun cancel() {
        if (!live) return
        live = false
        target = origin
        scope.launch {
            x.animateTo(0f, Motion.Reorder)
            key = null; origin = -1; target = -1
        }
    }
}

// ---- dock -----------------------------------------------------------------------------------

@Composable
fun FloatingDock(
    apps: List<AppModel>,
    glass: GlassStyle,
    onLaunch: (AppModel) -> Unit,
    onReorder: (List<AppModel>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val menu = LocalAppMenu.current
    val haptic = LocalHapticFeedback.current
    val slotPx = with(LocalDensity.current) { SlotWidth.toPx() }
    val drag = remember { DockDrag(scope) }
    drag.slotPx = slotPx
    drag.count = apps.size
    drag.onTick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    val currentApps by rememberUpdatedState(apps)
    val currentReorder by rememberUpdatedState(onReorder)

    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(84.dp)
            .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 28.dp))
            // Inside glassCard, so the glass border follows the animated width.
            .animateContentSize(Motion.ContentSize)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (apps.isEmpty()) {
            BasicText(
                "Long-press an app to pin it here",
                style = HintStyle,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        apps.forEachIndexed { index, app ->
            key(app.key) {
                val shift = remember { Animatable(0f) }
                val dragging = drag.key != null
                val shiftTarget = drag.shiftFor(index)
                LaunchedEffect(shiftTarget, dragging) {
                    if (dragging) shift.animateTo(shiftTarget, Motion.Reorder) else shift.snapTo(0f)
                }

                val iconDrag = remember(app.key, index) {
                    IconDrag(
                        onStart = { drag.start(app.key, index) },
                        onDelta = drag::delta,
                        onEnd = { moved, bounds ->
                            drag.end(
                                moved = moved,
                                commit = { from, to ->
                                    val list = currentApps.toMutableList()
                                    list.add(to, list.removeAt(from))
                                    currentReorder(list)
                                },
                                onTap = { menu.show(app, bounds) },
                            )
                        },
                        onCancel = drag::cancel,
                    )
                }

                Box(
                    modifier = Modifier
                        .width(SlotWidth)
                        .fillMaxHeight()
                        .zIndex(if (drag.key == app.key) 1f else 0f)
                        .graphicsLayer {
                            translationX = when (drag.key) {
                                null -> 0f
                                app.key -> drag.x.value
                                else -> shift.value
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        app = app,
                        size = 56.dp,
                        onClick = { onLaunch(app) },
                        drag = iconDrag,
                    )
                }
            }
        }
    }
}

// ---- icon -----------------------------------------------------------------------------------

@Stable
class IconDrag(
    val onStart: () -> Unit,
    val onDelta: (dx: Float) -> Unit,
    val onEnd: (moved: Boolean, bounds: Rect) -> Unit,
    val onCancel: () -> Unit,
)

private class BoundsHolder { var coords: LayoutCoordinates? = null }

/**
 * Tap launches. Long-press either opens [onLongPress] (menu) or, if [drag] is set, lifts the
 * icon for horizontal dragging. Press scale is draw-phase only. A long-press never also clicks.
 */
@Composable
fun AppIcon(
    app: AppModel,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: ((Rect) -> Unit)? = null,
    drag: IconDrag? = null,
) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val click by rememberUpdatedState(onClick)
    val longPress by rememberUpdatedState(onLongPress)
    val dragHandler by rememberUpdatedState(drag)

    Box(
        modifier = modifier
            .size(size)
            .onGloballyPositioned { bounds.coords = it }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun rect(): Rect = bounds.coords
                        ?.let { Rect(it.positionInRoot(), it.size.toSize()) } ?: Rect.Zero
                    fun springTo(v: Float) { scope.launch { scale.animateTo(v, Motion.IconPress) } }

                    val down = awaitFirstDown()
                    springTo(0.88f)

                    var up: PointerInputChange? = null
                    var longPressed = false
                    try {
                        up = withTimeout(viewConfiguration.longPressTimeoutMillis) {
                            waitForUpOrCancellation()
                        }
                    } catch (_: PointerEventTimeoutCancellationException) {
                        longPressed = true
                    }

                    if (!longPressed) {
                        if (up != null) { up.consume(); click() }
                        springTo(1f)
                        return@awaitEachGesture
                    }

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val d = dragHandler
                    val lp = longPress
                    when {
                        d != null -> {
                            springTo(1.12f)
                            d.onStart()
                            var finished = false
                            try {
                                var moved = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val dx = change.positionChange().x
                                    change.consume() // always: keeps the home layer's vertical drag out
                                    if (!change.pressed) break
                                    if (!moved &&
                                        abs(change.position.x - down.position.x) > viewConfiguration.touchSlop
                                    ) moved = true
                                    if (dx != 0f) d.onDelta(dx)
                                }
                                finished = true
                                d.onEnd(moved, rect())
                            } finally {
                                if (!finished) d.onCancel()
                            }
                        }
                        lp != null -> {
                            lp(rect())
                            do { // swallow the rest of the gesture so release doesn't click
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                        else -> {
                            val u = waitForUpOrCancellation()
                            if (u != null) { u.consume(); click() }
                        }
                    }
                    springTo(1f)
                }
            },
    ) {
        val iconShape = LocalIconShape.current.toShape()
        val iconFinish = LocalIconFinish.current
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            colorFilter = iconFinish.colorFilter(),
            alpha = iconFinish.alpha(),
            modifier = Modifier
                .fillMaxSize()
                .let { m -> if (iconShape != null) m.clip(iconShape) else m },
        )
        BadgeBubble(app, Modifier.align(Alignment.TopEnd))
    }
}

private val HintStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
