package com.example.glasslauncher.ui.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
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
import com.example.glasslauncher.data.AppCategory
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.LuxuryTheme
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
    var selectedCategory by remember { mutableStateOf<AppCategory?>(null) }
    val visibleApps = remember(apps, hiddenKeys, selectedCategory) {
        val unhidden = if (hiddenKeys.isEmpty()) apps else apps.filterNot { it.key in hiddenKeys }
        if (selectedCategory == null) unhidden else unhidden.filter { it.category == selectedCategory }
    }
    val allUnhidden = remember(apps, hiddenKeys) {
        if (hiddenKeys.isEmpty()) apps else apps.filterNot { it.key in hiddenKeys }
    }
    val index = remember(visibleApps) { buildDrawerIndex(visibleApps) }
    val groups = remember(allUnhidden) { buildLibraryGroups(allUnhidden) }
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
                drawRect(
                    LuxuryTheme.ObsidianDeep,
                    alpha = ((if (blurEnabled) 0.56f else 0.86f) * state.progress.value).coerceIn(0f, 1f),
                )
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
            // Top Luxury Search Capsule
            Pressable(
                onClick = onSearch,
                pressedScale = 0.98f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 24.dp)),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicText("Search Apps & Features", style = SearchHintStyle, modifier = Modifier.weight(1f))
                    BasicText(
                        text = if (tab == 0) "Library" else "All",
                        style = TextStyle(color = LuxuryTheme.Gold, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier
                            .pointerInput(tab) {
                                detectTapGestures { selectTab(if (tab == 0) 1 else 0) }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // Horizontal scrollable Luxury Category Chips
            if (tab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryChip("ALL", selectedCategory == null) {
                        selectedCategory = null
                        scope.launch { allState.animateScrollToItem(0) }
                    }
                    AppCategory.entries.forEach { cat ->
                        CategoryChip(cat.title.uppercase(), selectedCategory == cat) {
                            selectedCategory = if (selectedCategory == cat) null else cat
                            scope.launch { allState.animateScrollToItem(0) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            } else {
                DrawerTabs(
                    selected = tab,
                    onSelect = selectTab,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(12.dp))
            }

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

        // Floating one-handed bottom Search pill inside App Drawer
        Pressable(
            onClick = onSearch,
            pressedScale = 0.96f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 14.dp)
                .fillMaxWidth()
                .height(44.dp)
                .glassCard(LuxuryTheme.PillGlass.copy(cornerRadius = 22.dp)),
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                BasicText(
                    text = "Search apps, commands, math",
                    style = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 13.sp),
                )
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
    val frequentOffset = if (frequentApps.isNotEmpty()) 1 else 0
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
                    key = "card:frequent",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "FrequentCard",
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 22.dp))
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BasicText(
                            text = "FREQUENTLY USED",
                            style = TextStyle(
                                color = LuxuryTheme.GoldMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp,
                            ),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            frequentApps.take(4).forEach { app ->
                                AppTile(app, onLaunch, Modifier.weight(1f))
                            }
                        }
                    }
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
@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.94f,
        modifier = Modifier
            .height(30.dp)
            .glassCard(
                if (selected) LuxuryTheme.CardGlass.copy(cornerRadius = 15.dp, border = LuxuryTheme.GoldBorderStrong)
                else LuxuryTheme.PillGlass.copy(cornerRadius = 15.dp),
            ),
    ) {
        Box(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = label,
                style = TextStyle(
                    color = if (selected) LuxuryTheme.Gold else LuxuryTheme.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                ),
            )
        }
    }
}

private val DrawerHeaderStyle = TextStyle(
    color = Color.White,
    fontSize = 24.sp,
    fontWeight = FontWeight.SemiBold,
    shadow = Shadowed,
)
private val SearchHintStyle = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 14.sp)
private val TabOnStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
private val TabOffStyle = TextStyle(color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp)
