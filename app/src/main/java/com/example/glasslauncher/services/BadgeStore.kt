package com.example.glasslauncher.services

import android.app.PendingIntent
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class NotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val clearable: Boolean,
    val contentIntent: PendingIntent?,
)

/** Process-wide badge counts and live notifications. Written by the listener service, read by the UI. */
object BadgeStore {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications

    /** True while the system has our listener bound, i.e. Notification access is granted. */
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    fun key(packageName: String, user: UserHandle) = "$packageName#${user.hashCode()}"

    internal fun publish(counts: Map<String, Int>) { _counts.value = counts } // equal maps are deduped
    internal fun publishNotifications(items: List<NotificationItem>) { _notifications.value = items }
    internal fun setConnected(value: Boolean) { _connected.value = value }
}
