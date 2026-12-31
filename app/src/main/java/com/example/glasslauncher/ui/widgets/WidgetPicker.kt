package com.example.glasslauncher.ui.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Immutable
private class WidgetOption(
    val info: AppWidgetProviderInfo,
    val label: String,
    val app: String,
    val preview: ImageBitmap?,
) {
    val key = "${info.provider.flattenToString()}#${info.profile.hashCode()}"
}

@Composable
fun WidgetPicker(controller: WidgetController, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.Drawer) }

    fun dismiss() { scope.launch { progress.animateTo(0f, Motion.Drawer); onDismiss() } }
    BackHandler { dismiss() }

    // Previews are decoded off the main thread, only while the picker is open.
    val options by produceState<List<WidgetOption>?>(null) {
        value = withContext(Dispatchers.Default) { loadOptions(context, controller.manager) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.5f * progress.value) }
            .pointerInput(Unit) { detectTapGestures { dismiss() } },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .graphicsLayer { translationY = (1f - progress.value) * size.height }
                .navigationBarsPadding()
                .padding(12.dp)
                .glassCard(
                    ControlGlass.copy(
                        cornerRadius = 24.dp,
                        tint = Color.Black.copy(alpha = 0.55f),
                    ),
                )
                .pointerInput(Unit) { detectTapGestures { } }, // taps on the sheet don't dismiss
        ) {
            BasicText("Add widget", style = TitleStyle, modifier = Modifier.padding(20.dp))

            val list = options
            if (list == null) {
                BasicText("Loading…", style = SubtitleStyle, modifier = Modifier.padding(20.dp))
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(list, key = { it.key }) { option ->
                        OptionRow(option) {
                            onDismiss()
                            controller.beginAdd(option.info)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(option: WidgetOption, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val box = Modifier.size(width = 96.dp, height = 64.dp).clip(RoundedCornerShape(12.dp))
            if (option.preview != null) {
                Image(option.preview, null, box, contentScale = ContentScale.Fit)
            } else {
                Box(box.background(Color.White.copy(alpha = 0.08f)))
            }
            Column(Modifier.weight(1f)) {
                BasicText(option.label, style = RowTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(option.app, style = SubtitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun loadOptions(context: Context, manager: AppWidgetManager): List<WidgetOption> {
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val maxW = (200 * density).roundToInt()
    val maxH = (128 * density).roundToInt()

    return manager.installedProviders
        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
        .mapNotNull { info ->
            runCatching {
                val drawable = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0)
                val appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                }.getOrDefault(info.provider.packageName)
                WidgetOption(
                    info = info,
                    label = info.loadLabel(pm),
                    app = appLabel,
                    preview = drawable?.toPreview(maxW, maxH),
                )
            }.getOrNull()
        }
        .sortedBy { it.label.lowercase() }
}

private fun Drawable.toPreview(maxW: Int, maxH: Int): ImageBitmap {
    val iw = intrinsicWidth.takeIf { it > 0 } ?: maxW
    val ih = intrinsicHeight.takeIf { it > 0 } ?: maxH
    val scale = minOf(maxW.toFloat() / iw, maxH.toFloat() / ih, 1f)
    return toBitmap(
        (iw * scale).roundToInt().coerceAtLeast(1),
        (ih * scale).roundToInt().coerceAtLeast(1),
    ).asImageBitmap()
}

private val TitleStyle = TextStyle(color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
private val RowTitleStyle = TextStyle(color = Color.White, fontSize = 16.sp)
private val SubtitleStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
