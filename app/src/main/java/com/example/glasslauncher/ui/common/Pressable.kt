package com.example.glasslauncher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.example.glasslauncher.ui.Motion
import kotlinx.coroutines.flow.collectLatest

@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.97f,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interaction) {
        interaction.interactions.collectLatest { i ->
            when (i) {
                is PressInteraction.Press -> scale.animateTo(pressedScale, Motion.IconPress)
                is PressInteraction.Release,
                is PressInteraction.Cancel -> scale.animateTo(1f, Motion.IconPress)
            }
        }
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        content = content,
    )
}
