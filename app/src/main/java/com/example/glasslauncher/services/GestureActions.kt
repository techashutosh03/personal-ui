package com.example.glasslauncher.services

import android.content.Context

object GestureActions {

    /** Needs the accessibility service. Returns false if it isn't enabled. */
    fun lockScreen(): Boolean = GestureService.lockScreen()

    /** Public API first, hidden API second. Returns false only if both fail. */
    fun openNotifications(context: Context): Boolean =
        GestureService.openNotifications() || expandViaStatusBarManager(context)

    /**
     * Hidden StatusBarManager.expandNotificationsPanel(). Needs only the normal
     * EXPAND_STATUS_BAR permission, but it's unsupported API: wrapped so that any
     * OEM or future-Android change degrades to "returns false" instead of crashing.
     */
    private fun expandViaStatusBarManager(context: Context): Boolean = runCatching {
        val manager = context.getSystemService("statusbar")
        if (manager == null) {
            false
        } else {
            manager.javaClass.getMethod("expandNotificationsPanel").invoke(manager)
            true
        }
    }.getOrDefault(false)
}
