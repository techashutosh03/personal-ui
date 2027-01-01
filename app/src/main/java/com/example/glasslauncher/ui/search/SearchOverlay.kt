package com.example.glasslauncher.ui.search

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.GlassStyle
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.flow.first

@Composable
fun SearchOverlay(
    state: SearchState,
    glass: GlassStyle,
    blurEnabled: Boolean,
    onCommand: (SearchItem.Command) -> Unit,
    onLaunchApp: (AppModel) -> Unit,
) {
    // Registered outside the conditional content so a result can't be lost if the overlay closes.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { state.onContactsPermissionResult() }

    // derivedStateOf: recomposes only when the boolean flips, not on every animation frame.
    val visible by remember { derivedStateOf { state.progress.value > 0f } }
    BackHandler(enabled = visible) { state.close() }

    if (visible) {
        SearchContent(
            state = state,
            glass = glass,
            blurEnabled = blurEnabled,
            onCommand = onCommand,
            onLaunchApp = onLaunchApp,
            onRequestContacts = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
        )
    }
}

@Composable
private fun SearchContent(
    state: SearchState,
    glass: GlassStyle,
    blurEnabled: Boolean,
    onCommand: (SearchItem.Command) -> Unit,
    onLaunchApp: (AppModel) -> Unit,
    onRequestContacts: () -> Unit,
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scrimMax = if (blurEnabled) 0.28f else 0.62f

    // Raise the keyboard when the card has nearly landed, so the IME animation doesn't
    // compete with the spring for the same frames.
    val isOpen = state.isOpen
    LaunchedEffect(isOpen) {
        if (isOpen) {
            snapshotFlow { state.progress.value }.first { it > 0.9f }
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    val activate: (SearchItem) -> Unit = { item ->
        when (item) {
            is SearchItem.Command -> { onCommand(item); state.close() }
            is SearchItem.App -> { onLaunchApp(item.app); state.close() }
            is SearchItem.Contact -> { context.openContact(item); state.close() }
            is SearchItem.Web -> { context.openWeb(item.query); state.close() }
            is SearchItem.Calc -> context.copyToClipboard(item.result)
            SearchItem.GrantContacts -> onRequestContacts()
            is SearchItem.Header -> Unit
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black, alpha = (scrimMax * state.progress.value).coerceIn(0f, 1f))
            }
            // Tap outside the panel or drag up on empty space to dismiss.
            .pointerInput(Unit) { detectTapGestures { state.close() } }
            .draggable(
                state = rememberDraggableState { dy -> state.dragByPx(dy) },
                orientation = Orientation.Vertical,
                onDragStopped = { v -> state.settlePx(v) },
            ),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = state.progress.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = -(1f - p) * 48.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            SearchField(
                value = state.query,
                onValueChange = { state.query = it },
                onGo = { state.results.firstOrNull { it !is SearchItem.Header }?.let(activate) },
                glass = glass,
                focusRequester = focusRequester,
            )
            Spacer(Modifier.height(8.dp))
            SearchChips(
                glass = glass,
                onApps = {
                    runCatching { focusRequester.requestFocus() }
                    keyboard?.show()
                },
                onWeb = {
                    if (state.query.isNotBlank()) {
                        context.openWeb(state.query.trim())
                        state.close()
                    } else {
                        context.openWebSearch()
                        state.close()
                    }
                },
                onMath = {
                    val calcResult = state.results.filterIsInstance<SearchItem.Calc>().firstOrNull()
                    if (calcResult != null) {
                        context.copyToClipboard(calcResult.result)
                    } else {
                        runCatching { focusRequester.requestFocus() }
                        keyboard?.show()
                    }
                },
                onContacts = {
                    val contactsGrant = state.results.any { it === SearchItem.GrantContacts }
                    if (contactsGrant) {
                        onRequestContacts()
                    } else {
                        context.openContactsApp()
                        state.close()
                    }
                },
            )

            if (state.results.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        // glassCard BEFORE animateContentSize so the border follows the animated size.
                        .glassCard(glass)
                        .animateContentSize(Motion.ContentSize),
                ) {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(
                            items = state.results,
                            key = { it.key },
                            contentType = { it::class },
                        ) { item ->
                            ResultRow(item = item, onClick = { activate(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onGo: () -> Unit,
    glass: GlassStyle,
    focusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .glassCard(glass.copy(cornerRadius = 18.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = InputStyle,
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false, // Compose 1.7+ (BOM 2024.09)
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onGo() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        BasicText("Search apps, contacts, math", style = PlaceholderStyle)
                    }
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Pressable(onClick = { onValueChange("") }, pressedScale = 0.85f) {
                BasicText("✕", style = PlaceholderStyle, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun ResultRow(item: SearchItem, onClick: () -> Unit) {
    when (item) {
        is SearchItem.Header -> BasicText(
            text = item.title.uppercase(),
            style = HeaderStyle,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        )

        is SearchItem.Calc -> ResultLine(
            onClick = onClick,
            leading = { Glyph("=") },
            title = item.result,
            subtitle = "${item.expression}  ·  Tap to copy",
            titleStyle = CalcStyle,
        )

        is SearchItem.Command -> ResultLine(
            onClick = onClick,
            leading = { Glyph("⌘") },
            title = item.title,
            subtitle = item.subtitle,
        )

        is SearchItem.App -> ResultLine(
            onClick = onClick,
            leading = {
                Image(
                    bitmap = item.app.icon,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            },
            title = item.app.label,
        )

        is SearchItem.Contact -> ResultLine(
            onClick = onClick,
            leading = { Glyph(item.name.firstOrNull()?.uppercase() ?: "?") },
            title = item.name,
        )

        is SearchItem.Web -> ResultLine(
            onClick = onClick,
            leading = { Glyph("↗") },
            title = "Search the web",
            subtitle = "“${item.query}”",
        )

        SearchItem.GrantContacts -> ResultLine(
            onClick = onClick,
            leading = { Glyph("+") },
            title = "Allow contacts",
            subtitle = "Include people in search results",
        )
    }
}

@Composable
private fun ResultLine(
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
    titleStyle: TextStyle = TitleStyle,
) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                BasicText(title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    BasicText(subtitle, style = SubtitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Glyph(text: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TitleStyle)
    }
}

// ---- actions -----------------------------------------------------------------------------

private const val WEB_SEARCH_URL = "https://www.google.com/search?q=" // swap for your engine

private fun Context.openWeb(query: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(WEB_SEARCH_URL + Uri.encode(query)))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { }
}

private fun Context.openWebSearch() {
    val intent = Intent(Intent.ACTION_WEB_SEARCH)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { }
}

private fun Context.openContactsApp() {
    val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { }
}

private fun Context.openContact(contact: SearchItem.Contact) {
    val uri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { }
}

private fun Context.copyToClipboard(text: String) {
    getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("result", text))
}

// ---- type --------------------------------------------------------------------------------

private val Shadowed = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), 4f)
private val InputStyle = TextStyle(color = Color.White, fontSize = 17.sp)
private val PlaceholderStyle = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 17.sp)
private val TitleStyle = TextStyle(color = Color.White, fontSize = 16.sp, shadow = Shadowed)
private val CalcStyle = TextStyle(color = Color.White, fontSize = 24.sp, shadow = Shadowed)
private val SubtitleStyle = TextStyle(color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp)
private val HeaderStyle = TextStyle(
    color = Color.White.copy(alpha = 0.55f),
    fontSize = 11.sp,
    letterSpacing = 0.8.sp,
)
