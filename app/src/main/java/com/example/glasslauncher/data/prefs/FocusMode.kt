package com.example.glasslauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Focus Modes reshape the launcher's feel in one tap:
 * icon finish, quiet notification filtering, and Control Center status.
 */
enum class FocusMode(
    val label: String,
    val suggestedFinish: IconFinish,
    val quietNonPriority: Boolean,
) {
    All("All", IconFinish.Default, quietNonPriority = false),
    Work("Work", IconFinish.Default, quietNonPriority = true),
    Personal("Personal", IconFinish.Tinted, quietNonPriority = false),
    Gym("Gym", IconFinish.Dark, quietNonPriority = true),
    Sleep("Sleep", IconFinish.Clear, quietNonPriority = true),
}

private val Context.focusStore by preferencesDataStore("focus_mode")
private val KEY_FOCUS = stringPreferencesKey("mode")

@Stable
class FocusModePrefs(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val store = context.applicationContext.focusStore

    var mode by mutableStateOf(FocusMode.All)
        private set

    init {
        scope.launch {
            val raw = try {
                store.data.first()[KEY_FOCUS]
            } catch (_: IOException) {
                null
            }
            mode = raw?.let { runCatching { FocusMode.valueOf(it) }.getOrNull() } ?: FocusMode.All
        }
    }

    fun select(next: FocusMode, launcherPrefs: LauncherPrefs? = null) {
        mode = next
        launcherPrefs?.selectIconFinish(next.suggestedFinish)
        scope.launch { store.edit { it[KEY_FOCUS] = next.name } }
    }

    fun cycle(launcherPrefs: LauncherPrefs? = null) {
        val entries = FocusMode.entries
        val next = entries[(mode.ordinal + 1) % entries.size]
        select(next, launcherPrefs)
    }
}
