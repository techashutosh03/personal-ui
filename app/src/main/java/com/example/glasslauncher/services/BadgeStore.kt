package com.example.glasslauncher.services

import android.os.UserHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Process-wide badge counts. Written by the listener service, read by the UI. */
object BadgeStore {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts

    /** True while the system has our listener bound, i.e. Notification access is granted. */
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    fun key(packageName: String, user: UserHandle) = "$packageName#${user.hashCode()}"

    internal fun publish(counts: Map<String, Int>) { _counts.value = counts } // equal maps are deduped
    internal fun setConnected(value: Boolean) { _connected.value = value }
}
