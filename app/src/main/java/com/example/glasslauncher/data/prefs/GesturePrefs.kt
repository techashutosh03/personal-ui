package com.example.glasslauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class SwipeDownAction { Spotlight, Notifications }

/** Tiny SharedPreferences-backed settings holder. Replace with DataStore when pins land. */
@Stable
class GesturePrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("gestures", Context.MODE_PRIVATE)

    var swipeDown by mutableStateOf(load())
        private set

    fun toggleSwipeDown() {
        swipeDown = when (swipeDown) {
            SwipeDownAction.Spotlight -> SwipeDownAction.Notifications
            SwipeDownAction.Notifications -> SwipeDownAction.Spotlight
        }
        prefs.edit().putString(KEY_SWIPE_DOWN, swipeDown.name).apply()
    }

    private fun load(): SwipeDownAction =
        runCatching { SwipeDownAction.valueOf(prefs.getString(KEY_SWIPE_DOWN, null).orEmpty()) }
            .getOrDefault(SwipeDownAction.Spotlight)

    private companion object {
        const val KEY_SWIPE_DOWN = "swipe_down"
    }
}
