package com.example.glasslauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.LocalIconFinish
import com.example.glasslauncher.data.prefs.LocalIconShape
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Haptics
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One-Thumb Radial Rotary App Dial: fans out up to 6 predicted apps in a clean
 * quarter-circle arc anchored to the bottom-right thumb corner.
 */
@Composable
fun RadialAppDial(
    apps: List<AppModel>,
    onLaunch: (AppModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        Haptics.impact(view)
        progress.animateTo(1f, Motion.Folder)
    }

    fun close() {
        scope.launch {
            progress.animateTo(0f, Motion.Folder)
            onDismiss()
        }
    }

    BackHandler { close() }

    val slice = remember(apps) { apps.take(6) }
    val iconShape = LocalIconShape.current.toShape()
    val iconFinish = LocalIconFinish.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.42f * progress.value.coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { close() } },
    ) {
        val radiusPx = with(density) { 148.dp.toPx() }
        val innerPx = with(density) { 84.dp.toPx() }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 28.dp, bottom = 36.dp),
        ) {
            slice.forEachIndexed { index, app ->
                // Fan cleanly in upper-left quadrant [105° .. 175°] (thumb arc)
                val isOuter = index % 2 == 0
                val r = (if (isOuter) radiusPx else innerPx) * progress.value
                val frac = if (slice.size <= 1) 0.5f else index.toFloat() / (slice.size - 1).toFloat()
                val angleDeg = 98f + frac * 78f
                val rad = angleDeg * (PI / 180.0)
                val dx = (cos(rad) * r).roundToInt()
                val dy = (-sin(rad) * r).roundToInt()

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset { IntOffset(dx, dy) }
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            alpha = p
                            scaleX = 0.65f + 0.35f * p
                            scaleY = 0.65f + 0.35f * p
                        },
                ) {
                    Pressable(
                        onClick = {
                            Haptics.confirm(view)
                            onLaunch(app)
                            close()
                        },
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(56.dp)
                            .glassCard(ControlGlass.copy(cornerRadius = 28.dp), CircleShape)
                            .padding(8.dp),
                    ) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            colorFilter = iconFinish.colorFilter(),
                            alpha = iconFinish.alpha(),
                            modifier = Modifier
                                .fillMaxSize()
                                .let { m -> if (iconShape != null) m.clip(iconShape) else m },
                        )
                    }
                    BasicText(
                        text = app.label,
                        style = DialAppLabelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Close hub button right under thumb
            Pressable(
                onClick = ::close,
                pressedScale = 0.9f,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(52.dp)
                    .glassCard(ControlGlass.copy(cornerRadius = 26.dp, tint = Color.White.copy(alpha = 0.9f)), CircleShape),
            ) {
                BasicText(
                    text = "✕",
                    style = TextStyle(color = Color(0xFF141416), fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

private val DialAppLabelStyle = TextStyle(
    color = Color.White,
    fontSize = 10.sp,
    fontWeight = FontWeight.Medium,
)
