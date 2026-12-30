package com.example.glasslauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

enum class GlassTheme(val label: String) {
    Auto("Auto"),
    Light("Light"),
    Dark("Dark"),
}

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")
private val KEY_GLASS_THEME = stringPreferencesKey("glass_theme")

/**
 * Persisted glass appearance override (Auto follows wallpaper luminance).
 * Optimistic in-memory state backed by DataStore.
 */
@Stable
class ThemePrefs(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.themeDataStore

    var mode by mutableStateOf(GlassTheme.Auto)
        private set

    init {
        scope.launch {
            val raw = try {
                store.data.first()[KEY_GLASS_THEME]
            } catch (_: IOException) {
                null
            }
            mode = GlassTheme.entries.firstOrNull { it.name == raw } ?: GlassTheme.Auto
        }
    }

    fun setMode(next: GlassTheme) {
        if (next == mode) return
        mode = next
        scope.launch { store.edit { it[KEY_GLASS_THEME] = next.name } }
    }

    fun resolveIsLight(wallpaperIsLight: Boolean): Boolean = when (mode) {
        GlassTheme.Auto -> wallpaperIsLight
        GlassTheme.Light -> true
        GlassTheme.Dark -> false
    }
}
