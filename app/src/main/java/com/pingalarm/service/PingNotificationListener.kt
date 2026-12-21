package com.pingalarm.service

import android.app.Notification
import android.media.AudioManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pingalarm.data.SettingsStore
import com.pingalarm.engine.Deduplicator
import com.pingalarm.engine.RuleEngine
import com.pingalarm.engine.TextUtils
import com.pingalarm.model.HistoryEntry
import com.pingalarm.model.IncomingNotification
import com.pingalarm.model.TimeContext
import java.time.ZonedDateTime

/**
 * Reads only the notification content the system already exposes (Notification Access).
 * No accessibility, no message database, no network.
 */
class PingNotificationListener : NotificationListenerService() {

    private val dedup = Deduplicator()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        if (sbn.packageName == packageName) return
        val extras = sbn.notification.extras ?: return
        val store = SettingsStore(this)
        val settings = store.load()
        if (!settings.globalEnabled || settings.contacts.none { it.enabled }) return

        val now = System.currentTimeMillis()
        val zdt = ZonedDateTime.now()
        val time = TimeContext(zdt.hour * 60 + zdt.minute, zdt.dayOfWeek.value)
        val silent = getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL

        val incoming = IncomingNotification(
            packageName = sbn.packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            conversationTitle = extras.getCharSequence("android.conversationTitle")?.toString(),
            timeMillis = now,
            isSilentMode = silent,
        )

        val match = RuleEngine(settings).evaluate(incoming, time, RuntimeState.lastFired) ?: return
        val dedupKey = "${match.contact.id}|${sbn.packageName}|${sbn.key}|${TextUtils.normalize(match.parsed.body)}"
        if (dedup.isDuplicate(dedupKey, now)) return

        RuntimeState.lastFired[match.rule.id] = now
        store.addHistory(HistoryEntry(now, match.contact.name, sbn.packageName, match.rule.name))
        AlarmService.start(this, match.contact.id)
    }
}
