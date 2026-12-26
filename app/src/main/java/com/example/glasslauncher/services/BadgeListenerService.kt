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

    override fun onListenerConnected() {
        BadgeStore.setConnected(true)
        publish()
    }

    override fun onListenerDisconnected() {
        handler.removeCallbacks(recompute)
        BadgeStore.setConnected(false)
        BadgeStore.publish(emptyMap())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = schedule()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = schedule()

    override fun onDestroy() {
        handler.removeCallbacks(recompute)
        super.onDestroy()
    }

    /** Coalesces bursts (e.g. a chat app posting 20 messages) into one recount. */
    private fun schedule() {
        handler.removeCallbacks(recompute)
        handler.postDelayed(recompute, 150)
    }

    private fun publish() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val ranking = Ranking()
        val rankingMap = runCatching { currentRanking }.getOrNull()
        val counts = HashMap<String, Int>()

        for (sbn in active) {
            val skip = Notification.FLAG_ONGOING_EVENT or
                Notification.FLAG_GROUP_SUMMARY or
                Notification.FLAG_FOREGROUND_SERVICE
            if (sbn.notification.flags and skip != 0) continue
            // Respect the channel's "show notification dot" setting.
            if (rankingMap?.getRanking(sbn.key, ranking) == true && !ranking.canShowBadge()) continue

            val key = BadgeStore.key(sbn.packageName, sbn.user)
            counts[key] = (counts[key] ?: 0) + 1
        }
        BadgeStore.publish(counts)
    }
}
