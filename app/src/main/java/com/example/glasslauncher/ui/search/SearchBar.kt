package com.example.glasslauncher.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.glassCard

/**
 * Quiet quick-action chips shown beneath the Spotlight input.
 * Uses only Compose Foundation primitives (no Material dependency).
 */
@Composable
fun SearchChips(
    glass: GlassStyle,
    onApps: () -> Unit,
    onWeb: () -> Unit,
    onMath: () -> Unit,
    onContacts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchChip("Apps", glass, onApps)
        SearchChip("Web", glass, onWeb)
        SearchChip("Math", glass, onMath)
        SearchChip("Contacts", glass, onContacts)
    }
}

@Composable
private fun SearchChip(
    label: String,
    glass: GlassStyle,
    onClick: () -> Unit,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = Modifier
            .height(32.dp)
            .glassCard(glass.copy(cornerRadius = 16.dp)),
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(text = label, style = ChipStyle)
        }
    }
}

private val ChipStyle = TextStyle(
    color = Color.White,
    fontSize = 13.sp,
)
