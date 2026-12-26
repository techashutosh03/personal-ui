package com.example.glasslauncher.ui.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.launch

@Composable
internal fun Library(
    nestedScroll: NestedScrollConnection,
    groups: List<LibraryGroup>,
    gridState: LazyGridState,
    glass: GlassStyle,
    onLaunch: (AppModel) -> Unit,
    onOpen: (LibraryGroup, Offset) -> Unit,
) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().nestedScroll(nestedScroll),
        contentPadding = WindowInsets.navigationBars.asPaddingValues(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(groups, key = { it.category.name }) { group ->
            CategoryCard(
                group = group,
                glass = glass,
                onLaunch = onLaunch,
                onOpen = { origin -> onOpen(group, origin) },
            )
        }
    }
}

private class CoordsHolder { var coords: LayoutCoordinates? = null }

@Composable
private fun CategoryCard(
    group: LibraryGroup,
    glass: GlassStyle,
    onLaunch: (AppModel) -> Unit,
    onOpen: (Offset) -> Unit,
) {
    val holder = remember { CoordsHolder() } // plain holder: no state writes while scrolling
    val overflow = group.apps.size > 4
    val shown = if (overflow) group.apps.take(3) else group.apps

    Column(Modifier.fillMaxWidth().onGloballyPositioned { holder.coords = it }) {
        // Pressable wraps the glass so the whole card scales on press.
        Pressable(
            onClick = {
                val c = holder.coords
                onOpen(
                    if (c != null) c.positionInRoot() + Offset(c.size.width / 2f, c.size.height / 2f)
                    else Offset.Zero,
                )
            },
            pressedScale = 0.96f,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        ) {
            Column(
                Modifier
                    .matchParentSize()
                    .glassCard(glass.copy(cornerRadius = 24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (row in 0..1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (col in 0..1) {
                            val i = row * 2 + col
                            Box(Modifier.size(48.dp)) {
                                if (i < shown.size) {
                                    val app = shown[i]
                                    // Icons launch directly; the rest of the card opens the folder.
                                    AppIcon(
                                        app = app,
                                        size = 48.dp,
                                        onClick = { onLaunch(app) },
                                        onLongPress = rememberAppMenuOpener(app),
                                    )
                                } else if (overflow && i == 3) {
                                    OverflowTile(group.apps.size - 3)
                                }
                            }
                        }
                    }
                }
            }
        }
        BasicText(
            text = group.category.title,
            style = CardTitleStyle,
            modifier = Modifier.padding(top = 8.dp, start = 6.dp),
        )
    }
}

@Composable
private fun OverflowTile(count: Int) {
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        BasicText("+$count", style = OverflowStyle)
    }
}

/** Expanded category. Springs out from (and back into) the tapped card's centre. */
@Composable
internal fun CategoryFolder(
    group: LibraryGroup,
    origin: Offset,
    onLaunch: (AppModel) -> Unit,
    onClosed: () -> Unit,
) {
    val p = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { p.animateTo(1f, Motion.Folder) }

    val close: () -> Unit = { scope.launch { p.animateTo(0f, Motion.Folder); onClosed() } }
    BackHandler(onBack = close) // registered after the drawer's handler, so it wins

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = (0.35f * p.value).coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { close() } },
    ) {
        // The whole full-screen layer scales about the card, so the centred panel appears
        // to grow out of it.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = p.value
                    val s = (0.4f + 0.6f * v).coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = v.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(origin.x / size.width, origin.y / size.height)
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .glassCard(
                        ControlGlass.copy(cornerRadius = 28.dp, tint = Color.Black.copy(alpha = 0.5f)),
                    )
                    .pointerInput(Unit) { detectTapGestures { } }, // taps on the panel don't dismiss
            ) {
                BasicText(
                    text = group.category.title,
                    style = FolderTitleStyle,
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.heightIn(max = 460.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(group.apps, key = { it.key }) { app ->
                        AppTile(app = app, onLaunch = onLaunch)
                    }
                }
            }
        }
    }
}

private val Shadowed = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 1f), 4f)
private val CardTitleStyle = TextStyle(
    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, shadow = Shadowed,
)
private val OverflowStyle = TextStyle(
    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
)
private val FolderTitleStyle = TextStyle(
    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
)
