package com.example.glasslauncher.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Performs system-wide actions on the launcher's behalf. Deliberately inert otherwise:
 * no events are requested, so the system never wakes us for UI changes.
 */
class GestureService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
        _connected.value = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun release() {
        if (instance === this) instance = null
        _connected.value = false
    }

    companion object {
        @Volatile private var instance: GestureService? = null

        private val _connected = MutableStateFlow(false)

        /** True while the user has the service enabled and the system has it bound. */
        val connected: StateFlow<Boolean> = _connected

        fun lockScreen(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false

        fun openNotifications(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ?: false
    }
}
