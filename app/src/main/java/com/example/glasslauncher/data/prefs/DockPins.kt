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
import com.example.glasslauncher.data.AppModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

private val Context.pinsDataStore: DataStore<Preferences> by preferencesDataStore(name = "dock_pins")
private val KEY_PINS = stringPreferencesKey("pins")

/**
 * Dock contents. [dock] is Compose state, so readers recompose when it changes.
 * Main-thread only (call from composition / UI callbacks).
 */
@Stable
class DockPins(
    context: Context,
    private val apps: StateFlow<List<AppModel>>,
    private val scope: CoroutineScope,
) {
    private val store = context.applicationContext.pinsDataStore

    var dock by mutableStateOf<List<AppModel>>(emptyList())
        private set

    /** null = never customised -> show defaults. Empty list = user cleared the dock. */
    private var keys: List<String>? = null

    val isFull: Boolean get() = dock.size >= MAX_PINS
    fun isPinned(app: AppModel): Boolean = dock.any { it.key == app.key }

    init {
        scope.launch {
            keys = try {
                store.data.first()[KEY_PINS]?.split('\n')?.filter { it.isNotEmpty() }
            } catch (_: IOException) {
                null
            }
            apps.collect { recompute(it) }
        }
    }

    fun pin(app: AppModel) {
        if (isPinned(app) || isFull) return
        commit(dock + app)
    }

    fun unpin(app: AppModel) = commit(dock.filterNot { it.key == app.key })

    fun reorder(newOrder: List<AppModel>) = commit(newOrder.take(MAX_PINS))

    fun currentKeys(): List<String> = dock.map { it.key }

    fun restoreKeys(restoredKeys: List<String>) {
        val limited = restoredKeys.distinct().take(MAX_PINS)
        keys = limited
        recompute(apps.value)
        scope.launch { store.edit { it[KEY_PINS] = limited.joinToString("\n") } }
    }

    private fun commit(list: List<AppModel>) {
        val newKeys = list.map { it.key }
        keys = newKeys
        dock = list // optimistic: UI updates now, disk catches up
        scope.launch { store.edit { it[KEY_PINS] = newKeys.joinToString("\n") } }
    }

    private fun recompute(all: List<AppModel>) {
        val k = keys
        dock = if (k == null) {
            all.take(DEFAULT_PINS)
        } else {
            val byKey = all.associateBy { it.key }
            k.mapNotNull { byKey[it] }
        }
    }

    companion object {
        const val MAX_PINS = 5
        private const val DEFAULT_PINS = 4
    }
}
