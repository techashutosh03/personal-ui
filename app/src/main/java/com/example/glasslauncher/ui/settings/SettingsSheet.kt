package com.example.glasslauncher.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.IconPackInfo
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.FocusMode
import com.example.glasslauncher.data.prefs.FocusModePrefs
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.GlassTheme
import com.example.glasslauncher.data.prefs.GridPreset
import com.example.glasslauncher.data.prefs.HomeLayout
import com.example.glasslauncher.data.prefs.IconFinish
import com.example.glasslauncher.data.prefs.IconShapeOption
import com.example.glasslauncher.data.prefs.LauncherBackup
import com.example.glasslauncher.data.prefs.LauncherPrefs
import com.example.glasslauncher.data.prefs.SwipeDownAction
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.services.BadgeStore
import com.example.glasslauncher.services.GestureService
import com.example.glasslauncher.ui.Motion
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.LuxuryTheme
import com.example.glasslauncher.ui.glass.glassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Material-free in-window Settings sheet matching the launcher's glass surface system.
 * Uses a 4dp spacing grid and quiet neutral chrome.
 */
@Composable
fun SettingsSheet(
    apps: List<AppModel>,
    iconPacks: List<IconPackInfo>,
    themePrefs: ThemePrefs,
    focusModePrefs: FocusModePrefs,
    gesturePrefs: GesturePrefs,
    launcherPrefs: LauncherPrefs,
    pins: DockPins,
    layout: HomeLayout,
    onOpenStandBy: () -> Unit,
    onOpenAod: () -> Unit,
    onOpenPowerMenu: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val badgesOn by BadgeStore.connected.collectAsState()
    val lockOn by GestureService.connected.collectAsState()
    var showHiddenList by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = LauncherBackup.exportJson(themePrefs, gesturePrefs, launcherPrefs, pins, layout)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            }
            backupStatus = if (ok) "Backup exported" else "Export failed"
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                backupStatus = "Could not read file"
                return@launch
            }
            val result = LauncherBackup.importJson(raw, themePrefs, gesturePrefs, launcherPrefs, pins, layout)
            backupStatus = result.fold(
                onSuccess = { count -> "Restored settings and $count home items" },
                onFailure = { "Invalid backup file" },
            )
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.Drawer) }

    fun dismiss() {
        scope.launch {
            progress.animateTo(0f, Motion.Drawer)
            onDismiss()
        }
    }

    BackHandler { dismiss() }

    val hiddenApps = remember(apps, launcherPrefs.hiddenKeys) {
        if (launcherPrefs.hiddenKeys.isEmpty()) emptyList()
        else apps.filter { it.key in launcherPrefs.hiddenKeys }
    }

    val currentPackLabel = remember(iconPacks, launcherPrefs.iconPackPackage) {
        val pkg = launcherPrefs.iconPackPackage ?: return@remember "System"
        iconPacks.firstOrNull { it.packageName == pkg }?.label ?: "System"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.48f * progress.value.coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { dismiss() } },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .graphicsLayer { translationY = (1f - progress.value).coerceAtLeast(0f) * size.height }
                .navigationBarsPadding()
                .padding(12.dp)
                .glassCard(LuxuryTheme.CardGlass.copy(cornerRadius = 28.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "Settings",
                    style = TitleStyle,
                    modifier = Modifier.weight(1f),
                )
                Pressable(onClick = ::dismiss, pressedScale = 0.94f) {
                    BasicText(
                        text = "Done",
                        style = ActionStyle,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Glass appearance", style = SectionStyle)
                SegmentedControl(
                    options = GlassTheme.entries.map { it.label },
                    selectedIndex = themePrefs.mode.ordinal,
                    onSelect = { themePrefs.select(GlassTheme.entries[it]) },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Home grid", style = SectionStyle)
                SegmentedControl(
                    options = GridPreset.entries.map { it.label },
                    selectedIndex = launcherPrefs.gridPreset.ordinal,
                    onSelect = { launcherPrefs.selectGrid(GridPreset.entries[it]) },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Icon shape", style = SectionStyle)
                SegmentedControl(
                    options = IconShapeOption.entries.map { it.label },
                    selectedIndex = launcherPrefs.iconShape.ordinal,
                    onSelect = { launcherPrefs.selectIconShape(IconShapeOption.entries[it]) },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Icon finish", style = SectionStyle)
                SegmentedControl(
                    options = IconFinish.entries.map { it.label },
                    selectedIndex = launcherPrefs.iconFinish.ordinal,
                    onSelect = { launcherPrefs.selectIconFinish(IconFinish.entries[it]) },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Focus mode", style = SectionStyle)
                SegmentedControl(
                    options = FocusMode.entries.map { it.label },
                    selectedIndex = focusModePrefs.mode.ordinal,
                    onSelect = { focusModePrefs.select(FocusMode.entries[it], launcherPrefs) },
                )
            }

            SettingsRow(
                title = "Always-On Display (AOD)",
                subtitle = "Pure black low-power gold ring clock",
                actionLabel = "Launch",
                onClick = onOpenAod,
            )

            SettingsRow(
                title = "Power & Display Menu",
                subtitle = "Quick lock, system power dialog, StandBy & AOD",
                actionLabel = "Open",
                onClick = onOpenPowerMenu,
            )

            SettingsRow(
                title = "Adaptive Blur",
                subtitle = if (launcherPrefs.adaptiveBlur) {
                    "On · live window blur (falls back on battery saver)"
                } else {
                    "Off · lighter scrim for max 120Hz battery life"
                },
                actionLabel = if (launcherPrefs.adaptiveBlur) "On" else "Off",
                onClick = launcherPrefs::toggleAdaptiveBlur,
            )

            SettingsRow(
                title = "StandBy bedside clock",
                subtitle = "Full-screen OLED clock · auto-opens on sideways charge",
                actionLabel = "Launch",
                onClick = onOpenStandBy,
            )

            SettingsRow(
                title = "Double-tap to turn on screen",
                subtitle = "Enable Samsung's native wake gesture (zero battery drain)",
                actionLabel = "Open",
                onClick = { context.openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS) },
            )

            SettingsRow(
                title = "Icon pack",
                subtitle = if (iconPacks.isEmpty()) {
                    "System (no icon packs installed)"
                } else {
                    "$currentPackLabel · Tap to switch"
                },
                actionLabel = if (iconPacks.isEmpty()) "System" else "Cycle",
                onClick = {
                    if (iconPacks.isEmpty()) return@SettingsRow
                    val allChoices: List<String?> = listOf(null) + iconPacks.map { it.packageName }
                    val curIdx = allChoices.indexOf(launcherPrefs.iconPackPackage).coerceAtLeast(0)
                    val nextPkg = allChoices[(curIdx + 1) % allChoices.size]
                    launcherPrefs.selectIconPack(nextPkg)
                },
            )

            Hairline()

            SettingsRow(
                title = "Swipe down on home",
                subtitle = if (gesturePrefs.swipeDown == SwipeDownAction.Notifications) {
                    "Opens Glass Shade & Controls"
                } else {
                    "Opens Spotlight search"
                },
                actionLabel = if (gesturePrefs.swipeDown == SwipeDownAction.Notifications) {
                    "Alerts"
                } else {
                    "Search"
                },
                onClick = gesturePrefs::toggleSwipeDown,
            )

            SettingsRow(
                title = "Hidden apps",
                subtitle = if (hiddenApps.isEmpty()) {
                    "Long-press any app to hide from drawer"
                } else {
                    "${hiddenApps.size} hidden"
                },
                actionLabel = if (hiddenApps.isEmpty()) "None" else if (showHiddenList) "Close" else "Manage",
                onClick = { if (hiddenApps.isNotEmpty()) showHiddenList = !showHiddenList },
            )

            if (showHiddenList && hiddenApps.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    hiddenApps.forEach { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BasicText(
                                text = app.label,
                                style = RowTitleStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            PillButton("Unhide") { launcherPrefs.unhide(app.key) }
                        }
                    }
                }
            }

            Hairline()

            SettingsRow(
                title = "Notification badges & media",
                subtitle = if (badgesOn) "Enabled" else "Off in system settings",
                actionLabel = if (badgesOn) "Manage" else "Enable",
                onClick = { context.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
            )

            SettingsRow(
                title = "Double-tap to lock",
                subtitle = if (lockOn) "Enabled" else "Off in Accessibility settings",
                actionLabel = if (lockOn) "Manage" else "Enable",
                onClick = { context.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
            )

            Hairline()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(text = "Backup & restore", style = SectionStyle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pressable(
                        onClick = { exportLauncher.launch("glass-launcher-backup.json") },
                        pressedScale = 0.96f,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        BasicText("Export JSON", style = SegmentOnStyle, modifier = Modifier.align(Alignment.Center))
                    }
                    Pressable(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        pressedScale = 0.96f,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        BasicText("Import JSON", style = SegmentOnStyle, modifier = Modifier.align(Alignment.Center))
                    }
                }
                if (backupStatus != null) {
                    BasicText(text = backupStatus!!, style = SubtitleStyle)
                }
            }

            Hairline()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(text = "Glass Launcher", style = RowTitleStyle)
                BasicText(
                    text = "Version 2.2.0 · Full Luxury Quick Settings Panel",
                    style = SubtitleStyle,
                )
            }
        }
    }
}

@Composable
private fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val pos = remember { Animatable(safeIndex.toFloat()) }
    LaunchedEffect(safeIndex) { pos.animateTo(safeIndex.toFloat(), Motion.Drawer) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(1f / options.size.coerceAtLeast(1))
                .graphicsLayer { translationX = pos.value * size.width }
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LuxuryTheme.Gold),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == safeIndex
                Pressable(
                    onClick = { onSelect(idx) },
                    pressedScale = 0.96f,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    BasicText(
                        text = label,
                        style = if (isSelected) SegmentOnStyle else SegmentOffStyle,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(text = title, style = RowTitleStyle)
            BasicText(text = subtitle, style = SubtitleStyle)
        }
        PillButton(actionLabel, onClick)
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LuxuryTheme.Gold),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(text = label, style = SegmentOnStyle)
        }
    }
}

@Composable
private fun Hairline() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    )
}

private fun Context.openSystemSettings(action: String) {
    try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

private val TitleStyle = TextStyle(color = LuxuryTheme.Gold, fontSize = 18.sp, fontWeight = FontWeight.Medium)
private val ActionStyle = TextStyle(color = LuxuryTheme.Gold, fontSize = 14.sp, fontWeight = FontWeight.Medium)
private val SectionStyle = TextStyle(color = LuxuryTheme.GoldMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp)
private val RowTitleStyle = TextStyle(color = LuxuryTheme.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
private val SubtitleStyle = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 12.sp)
private val SegmentOnStyle = TextStyle(color = LuxuryTheme.ObsidianDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
private val SegmentOffStyle = TextStyle(color = LuxuryTheme.TextSecondary, fontSize = 13.sp)
