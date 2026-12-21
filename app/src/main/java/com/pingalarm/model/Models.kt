package com.pingalarm.model

/** Per-contact alarm sound and playback settings. */
data class AlarmProfile(
    val soundUri: String? = null,      // null = system default alarm sound
    val volume: Float = 0.8f,          // 0.0..1.0 (MediaPlayer volume)
    val durationSec: Int = 30,         // 0 = play until stopped manually
    val repeatCount: Int = 1,          // 0 = repeat until stopped manually
    val vibrate: Boolean = true,
    val delayMs: Long = 0L,            // delay before the sound starts
)

data class Contact(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val enabled: Boolean = true,
    val profile: AlarmProfile = AlarmProfile(),
)

/** A condition set for one contact. All conditions must hold (AND). */
data class Rule(
    val id: String,
    val contactId: String,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 0,                  // higher is checked first
    val packages: Set<String> = emptySet(), // empty = every app
    val keyword: String? = null,
    val startMinute: Int? = null,           // minute of day, 0..1439
    val endMinute: Int? = null,             // start > end means overnight window
    val weekdays: Set<Int> = emptySet(),    // java.time.DayOfWeek.value: 1=Mon .. 7=Sun
    val requireNotSilent: Boolean = false,
    val firstInWindowMinutes: Int? = null,  // only the first message within N minutes
    val allowGroups: Boolean = false,
)

data class IncomingNotification(
    val packageName: String,
    val title: String?,
    val text: String?,
    val conversationTitle: String?,
    val timeMillis: Long,
    val isSilentMode: Boolean,
)

data class TimeContext(val minuteOfDay: Int, val dayOfWeek: Int)

/** History stores no message text on purpose. */
data class HistoryEntry(
    val timeMillis: Long,
    val contactName: String,
    val packageName: String,
    val ruleName: String,
)

data class AlarmSettings(
    val globalEnabled: Boolean = true,
    val contacts: List<Contact> = emptyList(),
    val rules: List<Rule> = emptyList(),
)
