package com.example.glasslauncher.services

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.StatusBarNotification

class BadgeListenerService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val recompute = Runnable { publish() }
    private val appLabels = HashMap<String, String>()

    override fun onListenerConnected() {
        instance = this
        BadgeStore.setConnected(true)
        publish()
    }

    override fun onListenerDisconnected() {
        handler.removeCallbacks(recompute)
        if (instance === this) instance = null
        BadgeStore.setConnected(false)
        BadgeStore.publish(emptyMap())
        BadgeStore.publishNotifications(emptyList())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = schedule()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = schedule()

    override fun onDestroy() {
        handler.removeCallbacks(recompute)
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Coalesces bursts (e.g. a chat app posting 20 messages) into one recount. */
    private fun schedule() {
        handler.removeCallbacks(recompute)
        handler.postDelayed(recompute, 150)
    }

    private fun appLabelFor(pkg: String): String = appLabels.getOrPut(pkg) {
        runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    private fun publish() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val ranking = Ranking()
        val rankingMap = runCatching { currentRanking }.getOrNull()
        val counts = HashMap<String, Int>()
        val items = ArrayList<NotificationItem>(active.size)

        for (sbn in active) {
            val notification = sbn.notification
            val flags = notification.flags

            // Badge counts skip ongoing, group summaries, and foreground services.
            val skipBadge = Notification.FLAG_ONGOING_EVENT or
                Notification.FLAG_GROUP_SUMMARY or
                Notification.FLAG_FOREGROUND_SERVICE
            if (flags and skipBadge == 0) {
                val allowed = rankingMap?.getRanking(sbn.key, ranking) != true || ranking.canShowBadge()
                if (allowed) {
                    val key = BadgeStore.key(sbn.packageName, sbn.user)
                    counts[key] = (counts[key] ?: 0) + 1
                }
            }

            // Shade list skips group summary headers (children carry the real content).
            if (flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
            val extras = notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (
                extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras?.getCharSequence(Notification.EXTRA_TEXT)
                    ?: extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)
                )?.toString()?.trim().orEmpty()
            if (title.isEmpty() && text.isEmpty()) continue

            items += NotificationItem(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appLabelFor(sbn.packageName),
                title = title.ifEmpty { appLabelFor(sbn.packageName) },
                text = text,
                postTime = sbn.postTime,
                clearable = sbn.isClearable,
                contentIntent = notification.contentIntent,
            )
        }

        items.sortByDescending { it.postTime }
        BadgeStore.publish(counts)
        BadgeStore.publishNotifications(items)
    }

    companion object {
        @Volatile private var instance: BadgeListenerService? = null

        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAll() {
            runCatching { instance?.cancelAllNotifications() }
        }
    }
}
