package com.example.glasslauncher.ui.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.glassCard
import com.example.glasslauncher.ui.home.AppIcon
import com.example.glasslauncher.ui.menu.rememberAppMenuOpener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * progress: 0 = closed, 1 = open. The finger drives it 1:1 while dragging; on release a
 * spring takes over and inherits the finger's velocity, so there is no visible handoff.
 */
@Stable
class DrawerState(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    var heightPx: Float = 1f

    /** dy in px; negative = finger moving up = opening. */
    fun dragByPx(dy: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo((progress.value - dy / heightPx).coerceIn(0f, 1f))
        }
    }

    /** velocityY in px/s; negative = flinging up. */
    fun settlePx(velocityY: Float) {
        val v = -velocityY / heightPx // screens per second, positive = opening
        val target = when {
            v > 0.5f -> 1f
            v < -0.5f -> 0f
            progress.value > 0.5f -> 1f
            else -> 0f
        }
        scope.launch { progress.animateTo(target, Motion.Drawer, initialVelocity = v) }
    }

    fun open() { scope.launch { progress.animateTo(1f, Motion.Drawer) } }
    fun close() { scope.launch { progress.animateTo(0f, Motion.Drawer) } }

    /** Lets the grid hand over to the drawer: pull down at the top of the list to dismiss. */
    val nestedScroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (progress.value < 1f && available.y < 0f) {
                dragByPx(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source == NestedScrollSource.UserInput && available.y > 0f) {
                dragByPx(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (progress.value < 1f) {
                settlePx(available.y)
                return available
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun AppDrawer(
    state: DrawerState,
    apps: List<AppModel>,
    frequentApps: List<AppModel>,
    hiddenKeys: Set<String>,
    glass: GlassStyle,
    blurEnabled: Boolean,
    onLaunch: (AppModel) -> Unit,
    onSearch: () -> Unit,
) {
    val isOpening by remember { derivedStateOf { state.progress.targetValue > 0f } }
    BackHandler(enabled = isOpening) { state.close() }

    val scope = rememberCoroutineScope()
    val visibleApps = remember(apps, hiddenKeys) {
        if (hiddenKeys.isEmpty()) apps else apps.filterNot { it.key in hiddenKeys }
    }
    val index = remember(visibleApps) { buildDrawerIndex(visibleApps) }
    val groups = remember(visibleApps) { buildLibraryGroups(visibleApps) }
    val allState = rememberLazyGridState()
    val libraryState = rememberLazyGridState()

    var tab by remember { mutableIntStateOf(0) }
    var openGroup by remember { mutableStateOf<LibraryGroup?>(null) }
    var openOrigin by remember { mutableStateOf(Offset.Zero) }
    val swap = remember { Animatable(1f) }

    // Like iOS: every time the drawer is fully closed, the next open starts at the top.
    LaunchedEffect(state) {
        snapshotFlow { state.progress.value <= 0f }.collect { closed ->
            if (closed) {
                openGroup = null
                allState.requestScrollToItem(0)
                libraryState.requestScrollToItem(0)
            }
        }
    }

    val selectTab: (Int) -> Unit = { target ->
        if (target != tab) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                swap.snapTo(0f)
                tab = target
                swap.animateTo(1f, Motion.Drawer)
            }
        }
    }

    val scrimMax = if (blurEnabled) 0.28f else 0.62f

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black, alpha = (scrimMax * state.progress.value).coerceIn(0f, 1f))
            }
            // Kept composed while closed (translated fully off-screen) so the first frame
            // of the swipe is instant.
            .graphicsLayer { translationY = (1f - state.progress.value) * size.height }
            // Blocks touches from falling through to the home layer while the drawer is on
            // screen. After graphicsLayer, so hit-testing follows the translation. Children
            // see events first, so scrolling and taps are unaffected.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BasicText(
                    text = if (tab == 0) "All apps" else "Library",
                    style = DrawerHeaderStyle,
                    modifier = Modifier.pointerInput(tab) {
                        detectTapGestures {
                            scope.launch {
                                if (tab == 0) allState.animateScrollToItem(0)
                                else libraryState.animateScrollToItem(0)
                            }
                        }
                    },
                )
                Pressable(
                    onClick = onSearch,
                    pressedScale = 0.92f,
                    modifier = Modifier
                        .height(36.dp)
                        .glassCard(ControlGlass.copy(cornerRadius = 18.dp)),
                ) {
                    Box(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText("Search", style = TabOnStyle)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            DrawerTabs(
                selected = tab,
                onSelect = selectTab,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(12.dp))

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = swap.value.coerceIn(0f, 1f)
                        translationX = (1f - swap.value) * 24.dp.toPx() * (if (tab == 1) 1f else -1f)
                    },
            ) {
                if (tab == 0) {
                    AllApps(state, index, frequentApps, allState, onLaunch)
                } else {
                    Library(
                        nestedScroll = state.nestedScroll,
                        groups = groups,
                        gridState = libraryState,
                        glass = glass,
                        onLaunch = onLaunch,
                        onOpen = { group, origin -> openOrigin = origin; openGroup = group },
                    )
                }
            }
        }

        openGroup?.let { group ->
            key(group.category) {
                CategoryFolder(
                    group = group,
                    origin = openOrigin,
                    onLaunch = onLaunch,
                    onClosed = { openGroup = null },
                )
            }
        }
    }
}

@Composable
private fun AllApps(
    state: DrawerState,
    index: DrawerIndex,
    frequentApps: List<AppModel>,
    gridState: LazyGridState,
    onLaunch: (AppModel) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val frequentOffset = if (frequentApps.isNotEmpty()) 1 + frequentApps.size else 0
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(state.nestedScroll)
                .padding(end = 20.dp), // room for the rail
            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (frequentApps.isNotEmpty()) {
                item(
                    key = "hdr:frequent",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "FrequentHeader",
                ) {
                    BasicText(
                        text = "Frequent",
                        style = SectionStyle,
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                    )
                }
                items(
                    items = frequentApps,
                    key = { "freq:${it.key}" },
                    contentType = { "FrequentItem" },
                ) { app ->
                    AppTile(app, onLaunch)
                }
            }
            items(
                items = index.rows,
                key = { it.key },
                span = { row ->
                    if (row is DrawerRow.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                },
                contentType = { it::class },
            ) { row ->
                when (row) {
                    is DrawerRow.Header -> BasicText(
                        text = row.letter.toString(),
                        style = SectionStyle,
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                    )
                    is DrawerRow.Item -> AppTile(row.app, onLaunch)
                }
            }
        }

        AlphabetRail(
            letters = index.letters,
            onLetter = { letter ->
                index.firstIndex[letter]?.let { i ->
                    scope.launch { gridState.scrollToItem(i + frequentOffset) }
                }
            },
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
internal fun AppTile(app: AppModel, onLaunch: (AppModel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(
            app = app,
            size = 56.dp,
            onClick = { onLaunch(app) },
            onLongPress = rememberAppMenuOpener(app),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = LabelStyle,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Two-segment glass control. The indicator slides on a spring. */
@Composable
private fun DrawerTabs(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val pos = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pos.animateTo(selected.toFloat(), Motion.Drawer) }

    Box(
        modifier
            .width(208.dp)
            .height(36.dp)
            .glassCard(ControlGlass.copy(cornerRadius = 18.dp)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                // Layer size is half the control, so translating by its width = one segment.
                .graphicsLayer { translationX = pos.value * size.width }
                .padding(3.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Color.White.copy(alpha = 0.22f)),
        )
        Row(Modifier.fillMaxSize()) {
            Segment("All Apps", selected == 0, { onSelect(0) }, Modifier.weight(1f).fillMaxHeight())
            Segment("Library", selected == 1, { onSelect(1) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Segment(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Pressable(onClick = onClick, pressedScale = 0.96f, modifier = modifier) {
        BasicText(
            text = text,
            style = if (isSelected) TabOnStyle else TabOffStyle,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

private val Shadowed = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 1f), 4f)
private val LabelStyle = TextStyle(
    color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, shadow = Shadowed,
)
private val SectionStyle = TextStyle(
    color = Color.White.copy(alpha = 0.75f),
    fontSize = 15.sp,
    fontWeight = FontWeight.SemiBold,
    shadow = Shadowed,
)
private val DrawerHeaderStyle = TextStyle(
    color = Color.White,
    fontSize = 24.sp,
    fontWeight = FontWeight.SemiBold,
    shadow = Shadowed,
)
private val SearchHintStyle = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
private val TabOnStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
private val TabOffStyle = TextStyle(color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp)
