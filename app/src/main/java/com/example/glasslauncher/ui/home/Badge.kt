package com.example.glasslauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.services.BadgeStore

/**
 * Holds the State object itself, which never changes identity. Providing it does not
 * recompose anything; only the readers inside each BadgeBubble's derivedStateOf do.
 */
val LocalBadgeCounts = staticCompositionLocalOf<State<Map<String, Int>>> {
    mutableStateOf(emptyMap())
}

@Composable
fun BadgeBubble(app: AppModel, modifier: Modifier = Modifier) {
    val counts = LocalBadgeCounts.current
    val key = remember(app.key) { BadgeStore.key(app.component.packageName, app.user) }
    val count by remember(key) { derivedStateOf { counts.value[key] ?: 0 } }
    if (count <= 0) return

    Box(
        modifier = modifier
            .offset(x = 6.dp, y = (-4).dp)
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .background(Color(0xFFFF3B30), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = if (count > 99) "99+" else count.toString(),
            style = BadgeStyle,
        )
    }
}

private val BadgeStyle = TextStyle(
    color = Color.White,
    fontSize = 11.sp,
    lineHeight = 13.sp,
    fontWeight = FontWeight.SemiBold,
    textAlign = TextAlign.Center,
)
