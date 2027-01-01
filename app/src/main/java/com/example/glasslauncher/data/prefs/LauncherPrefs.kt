package com.example.glasslauncher.data.prefs

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

enum class GridPreset(val cols: Int, val rows: Int, val label: String) {
    Compact4x5(4, 5, "4×5"),
    Tall4x6(4, 6, "4×6"),
    Wide5x5(5, 5, "5×5"),
    Dense5x6(5, 6, "5×6"),
}

enum class IconShapeOption(val label: String) {
    System("System"),
    Squircle("Squircle"),
    Circle("Circle"),
    Rounded("Rounded");

    fun toShape(): Shape? = when (this) {
        System -> null
        Squircle -> RoundedCornerShape(percent = 28)
        Circle -> CircleShape
        Rounded -> RoundedCornerShape(percent = 18)
    }
}

enum class IconFinish(val label: String) {
    Gold("Gold"),
    Default("Default"),
    Dark("Dark"),
    Tinted("Tinted"),
    Clear("Clear");

    fun colorFilter(): ColorFilter? = when (this) {
        Gold -> {
            // Warm champagne-gold metallic monochrome tint matching the Luxury Edition mockup
            val matrix = ColorMatrix(
                floatArrayOf(
                    0.38f, 0.38f, 0.14f, 0f, 16f,
                    0.32f, 0.34f, 0.12f, 0f, 8f,
                    0.22f, 0.24f, 0.10f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            ColorFilter.colorMatrix(matrix)
        }
        Default -> null
        Dark -> {
            // Subtle dim + desaturation for calm dark-mode icon harmony
            val matrix = ColorMatrix().apply { setToSaturation(0.75f) }
            val scale = 0.72f
            matrix[0, 0] *= scale; matrix[1, 1] *= scale; matrix[2, 2] *= scale
            ColorFilter.colorMatrix(matrix)
        }
        Tinted -> {
            // Cool slate monochrome tint
            val matrix = ColorMatrix().apply { setToSaturation(0.15f) }
            ColorFilter.colorMatrix(matrix)
        }
        Clear -> {
            // Frosted monochrome glass finish
            val matrix = ColorMatrix().apply { setToSaturation(0.05f) }
            ColorFilter.colorMatrix(matrix)
        }
    }

    fun alpha(): Float = when (this) {
        Clear -> 0.78f
        else -> 1f
    }
}

val LocalIconShape = staticCompositionLocalOf<IconShapeOption> { IconShapeOption.Squircle }
val LocalIconFinish = staticCompositionLocalOf<IconFinish> { IconFinish.Gold }

private val Context.launcherPrefsStore by preferencesDataStore("launcher_prefs")
private val KEY_GRID = stringPreferencesKey("grid_preset")
private val KEY_ICON_SHAPE = stringPreferencesKey("icon_shape")
private val KEY_ICON_FINISH = stringPreferencesKey("icon_finish")
private val KEY_ICON_PACK = stringPreferencesKey("icon_pack")
private val KEY_HIDDEN = stringPreferencesKey("hidden_apps")
private val KEY_LOCKED = stringPreferencesKey("locked_apps")
private val KEY_ADAPTIVE_BLUR = androidx.datastore.preferences.core.booleanPreferencesKey("adaptive_blur")

/**
 * Central non-root customization store: home grid dimensions, icon shape,
 * third-party icon pack selection, and hidden apps.
 */
@Stable
class LauncherPrefs(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val store = context.applicationContext.launcherPrefsStore

    var gridPreset by mutableStateOf(GridPreset.Compact4x5)
        private set

    var iconShape by mutableStateOf(IconShapeOption.Squircle)
        private set

    var iconFinish by mutableStateOf(IconFinish.Gold)
        private set

    var iconPackPackage by mutableStateOf<String?>(null)
        private set

    var hiddenKeys by mutableStateOf<Set<String>>(emptySet())
        private set

    var lockedKeys by mutableStateOf<Set<String>>(emptySet())
        private set

    var adaptiveBlur by mutableStateOf(true)
        private set

    init {
        scope.launch {
            val prefs = try {
                store.data.first()
            } catch (_: IOException) {
                null
            }
            if (prefs != null) {
                gridPreset = prefs[KEY_GRID]?.let { runCatching { GridPreset.valueOf(it) }.getOrNull() }
                    ?: GridPreset.Compact4x5
                iconShape = prefs[KEY_ICON_SHAPE]?.let { runCatching { IconShapeOption.valueOf(it) }.getOrNull() }
                    ?: IconShapeOption.Squircle
                iconFinish = prefs[KEY_ICON_FINISH]?.let { runCatching { IconFinish.valueOf(it) }.getOrNull() }
                    ?: IconFinish.Gold
                iconPackPackage = prefs[KEY_ICON_PACK]?.takeIf { it.isNotBlank() }
                hiddenKeys = prefs[KEY_HIDDEN]
                    ?.split('\n')
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet()
                lockedKeys = prefs[KEY_LOCKED]
                    ?.split('\n')
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet()
                adaptiveBlur = prefs[KEY_ADAPTIVE_BLUR] ?: true
            }
        }
    }

    fun selectGrid(preset: GridPreset) {
        if (gridPreset == preset) return
        gridPreset = preset
        scope.launch { store.edit { it[KEY_GRID] = preset.name } }
    }

    fun selectIconShape(shape: IconShapeOption) {
        if (iconShape == shape) return
        iconShape = shape
        scope.launch { store.edit { it[KEY_ICON_SHAPE] = shape.name } }
    }

    fun selectIconFinish(finish: IconFinish) {
        if (iconFinish == finish) return
        iconFinish = finish
        scope.launch { store.edit { it[KEY_ICON_FINISH] = finish.name } }
    }

    fun selectIconPack(packageName: String?) {
        val clean = packageName?.takeIf { it.isNotBlank() }
        if (iconPackPackage == clean) return
        iconPackPackage = clean
        scope.launch { store.edit { it[KEY_ICON_PACK] = clean.orEmpty() } }
    }

    fun isHidden(appKey: String): Boolean = appKey in hiddenKeys

    fun isLocked(appKey: String): Boolean = appKey in lockedKeys

    fun toggleLock(appKey: String) {
        val next = if (appKey in lockedKeys) lockedKeys - appKey else lockedKeys + appKey
        lockedKeys = next
        scope.launch { store.edit { it[KEY_LOCKED] = next.joinToString("\n") } }
    }

    fun toggleAdaptiveBlur() {
        val next = !adaptiveBlur
        adaptiveBlur = next
        scope.launch { store.edit { it[KEY_ADAPTIVE_BLUR] = next } }
    }

    fun hide(appKey: String) {
        if (appKey in hiddenKeys) return
        val next = hiddenKeys + appKey
        hiddenKeys = next
        scope.launch { store.edit { it[KEY_HIDDEN] = next.joinToString("\n") } }
    }

    fun unhide(appKey: String) {
        if (appKey !in hiddenKeys) return
        val next = hiddenKeys - appKey
        hiddenKeys = next
        scope.launch { store.edit { it[KEY_HIDDEN] = next.joinToString("\n") } }
    }

    fun restoreAll(
        grid: GridPreset,
        shape: IconShapeOption,
        pack: String?,
        hidden: Set<String>,
    ) {
        gridPreset = grid
        iconShape = shape
        iconPackPackage = pack?.takeIf { it.isNotBlank() }
        hiddenKeys = hidden
        scope.launch {
            store.edit {
                it[KEY_GRID] = grid.name
                it[KEY_ICON_SHAPE] = shape.name
                it[KEY_ICON_PACK] = pack.orEmpty()
                it[KEY_HIDDEN] = hidden.joinToString("\n")
            }
        }
    }
}
