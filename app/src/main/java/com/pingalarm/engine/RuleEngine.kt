package com.pingalarm.engine

import com.pingalarm.model.AlarmSettings
import com.pingalarm.model.Contact
import com.pingalarm.model.IncomingNotification
import com.pingalarm.model.Rule
import com.pingalarm.model.TimeContext

class RuleEngine(private val settings: AlarmSettings) {

    data class Match(val contact: Contact, val rule: Rule, val parsed: SenderParser.Parsed)

    fun evaluate(n: IncomingNotification, time: TimeContext, lastFired: Map<String, Long>): Match? {
        if (!settings.globalEnabled) return null
        val parsed = SenderParser.parse(n)
        for (contact in settings.contacts) {
            if (!contact.enabled || !senderMatches(contact, parsed.sender)) continue
            val configured = settings.rules.filter { it.contactId == contact.id }
            // Only a contact with no configured rules gets the default any-message rule.
            // If the user configured rules and disabled all of them, the contact stays quiet.
            val rules = if (configured.isEmpty()) {
                listOf(Rule(id = "implicit-${contact.id}", contactId = contact.id, name = contact.name))
            } else {
                configured.filter { it.enabled }.sortedByDescending { it.priority }
            }
            val hit = rules.firstOrNull { matches(it, n, parsed, time, lastFired) } ?: continue
            return Match(contact, hit, parsed)
        }
        return null
    }

    private fun senderMatches(contact: Contact, sender: String?): Boolean {
        val s = sender?.let { TextUtils.normalize(it) }.orEmpty()
        if (s.isEmpty()) return false
        return (listOf(contact.name) + contact.aliases).any { TextUtils.normalize(it) == s }
    }

    fun matches(
        rule: Rule,
        n: IncomingNotification,
        parsed: SenderParser.Parsed,
        time: TimeContext,
        lastFired: Map<String, Long>,
    ): Boolean {
        if (rule.packages.isNotEmpty() && n.packageName !in rule.packages) return false
        if (parsed.isGroup && !rule.allowGroups) return false
        if (rule.requireNotSilent && n.isSilentMode) return false
        if (rule.weekdays.isNotEmpty() && time.dayOfWeek !in rule.weekdays) return false
        if (!inWindow(rule.startMinute, rule.endMinute, time.minuteOfDay)) return false
        val keyword = rule.keyword?.trim().orEmpty()
        if (keyword.isNotEmpty() &&
            !TextUtils.normalize(parsed.body).contains(TextUtils.normalize(keyword))
        ) return false
        val windowMin = rule.firstInWindowMinutes
        if (windowMin != null) {
            val last = lastFired[rule.id]
            if (last != null && n.timeMillis - last < windowMin * 60_000L) return false
        }
        return true
    }

    /** Overnight windows (start > end), e.g. 22:00 to 06:00, are supported. */
    fun inWindow(start: Int?, end: Int?, minute: Int): Boolean {
        if (start == null || end == null) return true
        return if (start <= end) minute in start..end else minute >= start || minute <= end
    }
}
