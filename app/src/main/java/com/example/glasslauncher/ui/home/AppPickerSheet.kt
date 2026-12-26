package com.example.glasslauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.glassCard

private val SheetStyle = GlassStyle(
    tint = Color.Black.copy(alpha = 0.55f),
    border = Color.White.copy(alpha = 0.14f),
    highlight = Color.White.copy(alpha = 0.28f),
    cornerRadius = 28.dp,
)

@Composable
fun AppPickerSheet(
    visible: Boolean,
    apps: List<AppModel>,
    onHome: Set<String>,
    onPick: (AppModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = 400f))
    }
    if (!visible && progress.value == 0f) return

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .graphicsLayer { translationY = (1f - progress.value).coerceAtLeast(0f) * size.height }
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .navigationBarsPadding()
                .glassCard(SheetStyle, RoundedCornerShape(28.dp))
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    "Add to Home Screen",
                    style = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                )
                BasicText(
                    "Done",
                    style = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) { onDismiss() },
                )
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(apps, key = { it.key }) { app ->
                    val added = app.key in onHome
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = !added,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(app) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(14.dp))
                        BasicText(
                            app.label,
                            style = TextStyle(color = Color.White, fontSize = 16.sp),
                            modifier = Modifier.weight(1f),
                        )
                        BasicText(
                            if (added) "✓" else "＋",
                            style = TextStyle(color = Color.White.copy(alpha = if (added) 0.45f else 0.9f), fontSize = 18.sp),
                        )
                    }
                }
            }
        }
    }
}
