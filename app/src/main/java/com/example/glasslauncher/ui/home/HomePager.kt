package com.example.glasslauncher.ui.home

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.*
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.menu.AppMenuState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Drag session shared between the gesture handler, the pages and the overlay. */
@Stable
class HomeDrag {
    var item by mutableStateOf<HomeItem?>(null)
    var pointer by mutableStateOf(Offset.Zero)      // finger, pager-local px
    var grab: Offset = Offset.Zero                   // finger minus item top-left
    var target by mutableStateOf<Cell?>(null)
    var overRemove by mutableStateOf(false)
    var edge by mutableIntStateOf(0)                 // -1 / 0 / +1 edge hover
    var settling by mutableStateOf(false)
    var removing by mutableStateOf(false)
    var from: Offset = Offset.Zero
    var to: Offset = Offset.Zero
    val settleP = Animatable(0f)

    fun clear() {
        item = null; target = null; overRemove = false; edge = 0
        settling = false; removing = false
    }
}

private class GridGeo {
    var w = 0f; var h = 0f
    var cellW = 1f; var cellH = 1f
    var origin = Offset.Zero
}

private enum class Press { Up, Moved }

@Composable
fun HomePager(
    layout: HomeLayout,
    pagerState: PagerState,
    apps: Map<String, AppModel>,
    editing: Boolean,
    drag: HomeDrag,
    glass: GlassStyle,
    menu: AppMenuState,
    hostViewFor: (Int) -> AppWidgetHostView?,
    onRemoveWidget: (Int) -> Unit,
    onResizeWidget: (String, Int, Int) -> Unit,
    onLaunch: (AppModel) -> Unit,
    onEnterEdit: () -> Unit,
    onExitEdit: () -> Unit,
    onEmptyDoubleTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val geo = remember { GridGeo() }
    val pressedId = remember { mutableStateOf<String?>(null) }
    val edgePx = with(density) { 36.dp.toPx() }

    val editingNow by rememberUpdatedState(editing)
    val appsNow by rememberUpdatedState(apps)
    val launchNow by rememberUpdatedState(onLaunch)
    val enterEditNow by rememberUpdatedState(onEnterEdit)
    val exitEditNow by rememberUpdatedState(onExitEdit)
    val doubleTapNow by rememberUpdatedState(onEmptyDoubleTap)
    val removeWidgetNow by rememberUpdatedState(onRemoveWidget)

    fun hit(pos: Offset): HomeItem? {
        if (pos.x < 0f || pos.y < 0f) return null
        val c = (pos.x / geo.cellW).toInt()
        val r = (pos.y / geo.cellH).toInt()
        val page = pagerState.currentPage
        return layout.items.firstOrNull {
            it.page == page && c in it.col until it.col + it.spanX && r in it.row until it.row + it.spanY
        }
    }

    fun updateTarget() {
        val item = drag.item ?: return
        if (drag.overRemove) { drag.target = null; return }
        if (pagerState.isScrollInProgress) return
        val tl = drag.pointer - drag.grab
        drag.target = layout.nearest(item, pagerState.currentPage, tl.x / geo.cellW, tl.y / geo.cellH)
    }

    fun beginDrag(item: HomeItem, at: Offset) {
        drag.grab = at - Offset(item.col * geo.cellW, item.row * geo.cellH)
        drag.pointer = at
        drag.overRemove = false
        drag.target = Cell(item.page, item.col, item.row)
        drag.item = item
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun moveDrag(p: Offset) {
        drag.pointer = p
        drag.overRemove = p.y < 0f
        drag.edge = when {
            p.x < edgePx -> -1
            p.x > geo.w - edgePx -> 1
            else -> 0
        }
        updateTarget()
    }

    fun finishDrag() {
        val item = drag.item ?: return
        val tgt = drag.target
        val remove = drag.overRemove
        drag.edge = 0
        drag.from = drag.pointer - drag.grab
        scope.launch {
            when {
                remove -> { drag.to = drag.from; drag.removing = true }
                tgt != null -> drag.to = Offset(tgt.col * geo.cellW, tgt.row * geo.cellH)
                else -> { // page full: glide back home
                    if (pagerState.currentPage != item.page) pagerState.animateScrollToPage(item.page)
                    drag.to = Offset(item.col * geo.cellW, item.row * geo.cellH)
                }
            }
            drag.settleP.snapTo(0f)
            drag.settling = true
            drag.settleP.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 500f)) // = Reorder spring
            if (remove) {
                layout.remove(item.id)
                if (item is HomeWidget) removeWidgetNow(item.widgetId)
            } else if (tgt != null) {
                layout.move(item.id, tgt)
            }
            drag.clear()
        }
    }

    // Edge hover flips pages while dragging.
    LaunchedEffect(drag, pagerState) {
        snapshotFlow { drag.edge }.collectLatest { dir ->
            if (dir == 0) return@collectLatest
            delay(500)
            while (true) {
                val next = pagerState.currentPage + dir
                if (next !in 0 until pagerState.pageCount) break
                pagerState.animateScrollToPage(next, animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f))
                updateTarget()
                delay(450)
            }
        }
    }

    BoxWithConstraints(
        modifier
            .onGloballyPositioned { geo.origin = it.positionInRoot() }
            .pointerInput(Unit) {
                var lastEmptyTap = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (drag.item != null || pagerState.isScrollInProgress) return@awaitEachGesture
                    val item = hit(down.position)
                    val slop = viewConfiguration.touchSlop

                    var outcome: Press? = null
                    var upTime = 0L
                    pressedId.value = item?.id
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (outcome == null) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null) outcome = Press.Moved
                            else if (!ch.pressed) { outcome = Press.Up; upTime = ch.uptimeMillis }
                            else if ((ch.position - down.position).getDistance() > slop) outcome = Press.Moved
                        }
                    }
                    pressedId.value = null

                    when (outcome) {
                        Press.Up -> {
                            if (item == null) {
                                if (editingNow) exitEditNow()
                                else if (upTime - lastEmptyTap < viewConfiguration.doubleTapTimeoutMillis) {
                                    lastEmptyTap = 0L
                                    doubleTapNow()
                                } else lastEmptyTap = upTime
                            } else if (item is HomeApp && !editingNow) {
                                appsNow[item.appKey]?.let(launchNow)
                            }
                            return@awaitEachGesture
                        }
                        Press.Moved -> return@awaitEachGesture   // pager / drawer gesture, not ours
                        null -> Unit                              // long press
                    }

                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (item == null) {
                        if (!editingNow) enterEditNow()
                        return@awaitEachGesture
                    }

                    var dragging = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        ev.changes.forEach { it.consume() }       // widget views get a cancel, pager stays out
                        if (!ch.pressed) break
                        if (!dragging && (ch.position - down.position).getDistance() > slop) {
                            dragging = true
                            if (!editingNow) enterEditNow()
                            beginDrag(item, down.position)
                        }
                        if (dragging) moveDrag(ch.position)
                    }

                    if (!dragging) {
                        when {
                            item is HomeApp && !editingNow -> appsNow[item.appKey]?.let {
                                val anchor = Rect(
                                    Offset(geo.origin.x + item.col * geo.cellW, geo.origin.y + item.row * geo.cellH),
                                    Size(geo.cellW, geo.cellH),
                                )
                                menu.show(it, anchor)
                            }
                            item is HomeWidget && !editingNow -> enterEditNow()
                        }
                    } else finishDrag()
                }
            },
    ) {
        geo.w = constraints.maxWidth.toFloat()
        geo.h = constraints.maxHeight.toFloat()
        geo.cellW = geo.w / HOME_COLS
        geo.cellH = geo.h / HOME_ROWS
        val cellW = geo.cellW
        val cellH = geo.cellH

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = drag.item == null,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = spring(dampingRatio = 0.9f, stiffness = 400f),
            ),
            key = { it },
        ) { page ->
            val pageItems = remember(layout.items, page) { layout.items.filter { it.page == page } }
            HomePage(
                page = page,
                items = pageItems,
                apps = apps,
                cellW = cellW,
                cellH = cellH,
                editing = editing,
                drag = drag,
                pressed = pressedId,
                glass = glass,
                hostViewFor = hostViewFor,
                canResizeWidget = layout::canResize,
                onResizeWidget = onResizeWidget,
                onRemoveWidget = onRemoveWidget,
            )
        }

        DragOverlay(drag, apps, cellW, cellH, glass)
    }
}

@Composable
private fun HomePage(
    page: Int,
    items: List<HomeItem>,
    apps: Map<String, AppModel>,
    cellW: Float,
    cellH: Float,
    editing: Boolean,
    drag: HomeDrag,
    pressed: State<String?>,
    glass: GlassStyle,
    hostViewFor: (Int) -> AppWidgetHostView?,
    canResizeWidget: (HomeWidget, Int, Int) -> Boolean,
    onResizeWidget: (String, Int, Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            val t = drag.target
            val dragged = drag.item
            if (t != null && dragged != null && t.page == page && !drag.overRemove) {
                val inset = 6.dp.toPx()
                val tl = Offset(t.col * cellW + inset, t.row * cellH + inset)
                val sz = Size(dragged.spanX * cellW - 2 * inset, dragged.spanY * cellH - 2 * inset)
                val r = CornerRadius(18.dp.toPx())
                drawRoundRect(Color.White.copy(alpha = 0.12f), tl, sz, r)
                drawRoundRect(Color.White.copy(alpha = 0.24f), tl, sz, r, style = Stroke(1.dp.toPx()))
            }
        },
    ) {
        for (item in items) key(item.id) {
            when (item) {
                is HomeApp -> apps[item.appKey]?.let { HomeAppCell(it, item, cellW, cellH, editing, drag, pressed) }
                is HomeWidget -> HomeWidgetCell(
                    item = item,
                    cellW = cellW,
                    cellH = cellH,
                    editing = editing,
                    drag = drag,
                    glass = glass,
                    hostViewFor = hostViewFor,
                    canResizeWidget = canResizeWidget,
                    onResizeWidget = onResizeWidget,
                    onRemoveWidget = onRemoveWidget,
                )
            }
        }
    }
}

@Composable
private fun HomeAppCell(
    app: AppModel,
    item: HomeApp,
    cellW: Float,
    cellH: Float,
    editing: Boolean,
    drag: HomeDrag,
    pressed: State<String?>,
) {
    val density = LocalDensity.current
    val press = remember { Animatable(1f) }
    LaunchedEffect(item.id) {
        snapshotFlow { pressed.value == item.id }.collect { down ->
            press.animateTo(if (down) 0.9f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f)) // = IconPress
        }
    }
    val shouldJiggle = editing && drag.item?.id != item.id
    val jiggle = if (shouldJiggle) {
        val seed = abs(item.id.hashCode())
        val dir = if (seed % 2 == 0) 1f else -1f
        val duration = 128 + (seed % 32)
        val transition = rememberInfiniteTransition(label = "jiggle")
        transition.animateFloat(
            initialValue = -1.6f * dir,
            targetValue = 1.6f * dir,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "jiggleAngle",
        )
    } else null

    Box(
        Modifier
            .offset { IntOffset((item.col * cellW).roundToInt(), (item.row * cellH).roundToInt()) }
            .size(with(density) { cellW.toDp() }, with(density) { cellH.toDp() })
            .graphicsLayer {
                alpha = if (drag.item?.id == item.id) 0f else 1f
                scaleX = press.value
                scaleY = press.value
                rotationZ = jiggle?.value ?: 0f
            },
    ) { AppCellContent(app) }
}

@Composable
private fun AppCellContent(app: AppModel) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(56.dp))
            BadgeBubble(app, Modifier.align(Alignment.TopEnd))
        }
        BasicText(
            text = app.label,
            style = TextStyle(
                color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center,
                shadow = Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 6f),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun HomeWidgetCell(
    item: HomeWidget,
    cellW: Float,
    cellH: Float,
    editing: Boolean,
    drag: HomeDrag,
    glass: GlassStyle,
    hostViewFor: (Int) -> AppWidgetHostView?,
    canResizeWidget: (HomeWidget, Int, Int) -> Boolean,
    onResizeWidget: (String, Int, Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val host = remember(item.widgetId) { hostViewFor(item.widgetId) }
    val info = host?.appWidgetInfo

    val canResizeH = info != null && (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
    val canResizeV = info != null && (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0
    val bounds = remember(info, density.density) {
        if (info == null) WidgetResizeBounds(1, HOME_COLS, 1, HOME_ROWS)
        else widgetResizeBounds(info, density.density)
    }

    var resizing by remember(item.id) { mutableStateOf(false) }
    var previewSpanX by remember(item.id, item.spanX) { mutableIntStateOf(item.spanX) }
    var previewSpanY by remember(item.id, item.spanY) { mutableIntStateOf(item.spanY) }
    var dragDeltaX by remember(item.id) { mutableFloatStateOf(0f) }
    var dragDeltaY by remember(item.id) { mutableFloatStateOf(0f) }

    val wPx = item.spanX * cellW
    val hPx = item.spanY * cellH

    Box(
        Modifier
            .offset { IntOffset((item.col * cellW).roundToInt(), (item.row * cellH).roundToInt()) }
            .size(with(density) { wPx.toDp() }, with(density) { hPx.toDp() })
            .padding(6.dp)
            .graphicsLayer { alpha = if (drag.item?.id == item.id) 0f else 1f }
            .clip(RoundedCornerShape(20.dp)),
    ) {
        if (host != null) {
            val wDp = (wPx / density.density - 12f).toInt().coerceAtLeast(1)
            val hDp = (hPx / density.density - 12f).toInt().coerceAtLeast(1)
            AndroidView(
                factory = { host.also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize(),
                update = { it.updateAppWidgetSize(Bundle(), wDp, hDp, wDp, hDp) },
            )
        } else {
            Box(
                Modifier.fillMaxSize().glassCard(glass, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("Widget unavailable", style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp))
            }
        }
        if (editing) {
            // Swallow touches so the widget itself isn't interactive while editing.
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .glassCard(glass, CircleShape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onRemoveWidget(item.widgetId)
                    },
                contentAlignment = Alignment.Center,
            ) { BasicText("✕", style = TextStyle(color = Color.White, fontSize = 12.sp)) }

            if (canResizeH || canResizeV) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .pointerInput(item.id, cellW, cellH, bounds, canResizeH, canResizeV) {
                            detectDragGestures(
                                onDragStart = {
                                    resizing = true
                                    dragDeltaX = 0f
                                    dragDeltaY = 0f
                                    previewSpanX = item.spanX
                                    previewSpanY = item.spanY
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragDeltaX += amount.x
                                    dragDeltaY += amount.y
                                    val upperX = minOf(bounds.maxX, HOME_COLS - item.col).coerceAtLeast(1)
                                    val lowerX = bounds.minX.coerceAtMost(upperX)
                                    val upperY = minOf(bounds.maxY, HOME_ROWS - item.row).coerceAtLeast(1)
                                    val lowerY = bounds.minY.coerceAtMost(upperY)
                                    val wantX = if (canResizeH) {
                                        ((item.spanX * cellW + dragDeltaX) / cellW).roundToInt()
                                            .coerceIn(lowerX, upperX)
                                    } else item.spanX
                                    val wantY = if (canResizeV) {
                                        ((item.spanY * cellH + dragDeltaY) / cellH).roundToInt()
                                            .coerceIn(lowerY, upperY)
                                    } else item.spanY
                                    if ((wantX != previewSpanX || wantY != previewSpanY) &&
                                        canResizeWidget(item, wantX, wantY)
                                    ) {
                                        previewSpanX = wantX
                                        previewSpanY = wantY
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    resizing = false
                                    if (previewSpanX != item.spanX || previewSpanY != item.spanY) {
                                        onResizeWidget(item.id, previewSpanX, previewSpanY)
                                    }
                                    dragDeltaX = 0f
                                    dragDeltaY = 0f
                                },
                                onDragCancel = {
                                    resizing = false
                                    previewSpanX = item.spanX
                                    previewSpanY = item.spanY
                                    dragDeltaX = 0f
                                    dragDeltaY = 0f
                                },
                            )
                        }
                        .drawBehind {
                            val stroke = 2.dp.toPx()
                            val end = size.width - 6.dp.toPx()
                            val start = end - 10.dp.toPx()
                            drawLine(
                                color = Color.White.copy(alpha = if (resizing) 0.95f else 0.7f),
                                start = Offset(start, end),
                                end = Offset(end, end),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White.copy(alpha = if (resizing) 0.95f else 0.7f),
                                start = Offset(end, start),
                                end = Offset(end, end),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round,
                            )
                        },
                )
            }
        }
    }

    if (resizing) {
        val previewW = previewSpanX * cellW
        val previewH = previewSpanY * cellH
        Box(
            Modifier
                .offset { IntOffset((item.col * cellW).roundToInt(), (item.row * cellH).roundToInt()) }
                .size(with(density) { previewW.toDp() }, with(density) { previewH.toDp() })
                .drawBehind {
                    val inset = 6.dp.toPx()
                    val tl = Offset(inset, inset)
                    val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
                    val r = CornerRadius(20.dp.toPx())
                    drawRoundRect(Color.White.copy(alpha = 0.12f), tl, sz, r)
                    drawRoundRect(Color.White.copy(alpha = 0.35f), tl, sz, r, style = Stroke(1.5.dp.toPx()))
                },
        )
    }
}

private data class WidgetResizeBounds(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)

private fun widgetResizeBounds(info: AppWidgetProviderInfo, density: Float): WidgetResizeBounds {
    fun cells(px: Int, max: Int) = ceil((px / density + 30f) / 70f).toInt().coerceIn(1, max)
    val minW = if (info.minResizeWidth > 0) info.minResizeWidth else info.minWidth
    val minH = if (info.minResizeHeight > 0) info.minResizeHeight else info.minHeight
    val minX = cells(minW, HOME_COLS)
    val minY = cells(minH, HOME_ROWS)
    val maxX = if (Build.VERSION.SDK_INT >= 31 && info.maxResizeWidth > 0) {
        cells(info.maxResizeWidth, HOME_COLS).coerceAtLeast(minX)
    } else HOME_COLS
    val maxY = if (Build.VERSION.SDK_INT >= 31 && info.maxResizeHeight > 0) {
        cells(info.maxResizeHeight, HOME_ROWS).coerceAtLeast(minY)
    } else HOME_ROWS
    return WidgetResizeBounds(minX, maxX, minY, maxY)
}

@Composable
private fun DragOverlay(drag: HomeDrag, apps: Map<String, AppModel>, cellW: Float, cellH: Float, glass: GlassStyle) {
    val item = drag.item ?: return
    val density = LocalDensity.current
    Box(
        Modifier
            .size(with(density) { (item.spanX * cellW).toDp() }, with(density) { (item.spanY * cellH).toDp() })
            .graphicsLayer {
                val p = drag.settleP.value
                val pos = if (drag.settling) lerp(drag.from, drag.to, p) else drag.pointer - drag.grab
                translationX = pos.x
                translationY = pos.y
                val s = when {
                    drag.removing -> 1.08f - 0.58f * p
                    drag.settling -> 1.08f - 0.08f * p
                    else -> 1.08f
                }
                scaleX = s
                scaleY = s
                alpha = if (drag.removing) 1f - p else 1f
            },
    ) {
        when (item) {
            is HomeApp -> apps[item.appKey]?.let { AppCellContent(it) }
            is HomeWidget -> Box(Modifier.fillMaxSize().padding(6.dp).glassCard(glass, RoundedCornerShape(20.dp)))
        }
    }
}
