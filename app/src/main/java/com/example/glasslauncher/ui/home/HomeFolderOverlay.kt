package com.example.glasslauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.HomeFolder
import com.example.glasslauncher.data.prefs.LocalIconShape
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.launch

@Composable
fun HomeFolderOverlay(
    folder: HomeFolder,
    apps: List<AppModel>,
    onLaunch: (AppModel) -> Unit,
    onRename: (String) -> Unit,
    onRemoveApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var title by remember(folder.folderId, folder.title) { mutableStateOf(folder.title) }
    var editingFolder by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.Folder) }

    fun close() {
        if (title.trim() != folder.title) onRename(title)
        scope.launch {
            progress.animateTo(0f, Motion.Folder)
            onDismiss()
        }
    }

    BackHandler { close() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.45f * progress.value.coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { close() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val s = 0.85f + 0.15f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                }
                .glassCard(
                    ControlGlass.copy(
                        cornerRadius = 28.dp,
                        tint = Color.Black.copy(alpha = 0.62f),
                    ),
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = { title = it.take(24) },
                    singleLine = true,
                    textStyle = FolderTitleStyle,
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onRename(title) }),
                    modifier = Modifier.weight(1f),
                )
                Pressable(
                    onClick = { editingFolder = !editingFolder },
                    pressedScale = 0.94f,
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = if (editingFolder) 0.24f else 0.12f)),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp).align(Alignment.Center),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(if (editingFolder) "Done" else "Edit", style = FolderActionStyle)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(apps, key = { it.key }) { app ->
                    FolderAppItem(
                        app = app,
                        editing = editingFolder,
                        onLaunch = {
                            onLaunch(app)
                            close()
                        },
                        onRemove = {
                            onRemoveApp(app.key)
                            if (apps.size <= 2) close()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderAppItem(
    app: AppModel,
    editing: Boolean,
    onLaunch: () -> Unit,
    onRemove: () -> Unit,
) {
    val iconShape = LocalIconShape.current.toShape()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Pressable(onClick = if (editing) onRemove else onLaunch, pressedScale = 0.9f) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(56.dp)
                        .let { m -> if (iconShape != null) m.clip(iconShape) else m },
                )
            }
            if (editing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD93025)),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("−", style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                }
            } else {
                BadgeBubble(app, Modifier.align(Alignment.TopEnd))
            }
        }
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = app.label,
            style = FolderLabelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val FolderTitleStyle = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
private val FolderActionStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
private val FolderLabelStyle = TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, textAlign = TextAlign.Center)
