package com.pingalarm.engine

import com.pingalarm.model.IncomingNotification

/**
 * Works only with what the notification exposes (title, text, conversation title).
 * Android does not give message databases, so group senders are best-effort.
 */
object SenderParser {

    data class Parsed(val sender: String?, val isGroup: Boolean, val body: String)

    private val prefixRegex = Regex("^(.{1,40}?):\\s+(.+)$", RegexOption.DOT_MATCHES_ALL)

    fun parse(n: IncomingNotification): Parsed {
        val title = n.title?.trim()?.takeIf { it.isNotEmpty() }
        val text = n.text?.trim()?.takeIf { it.isNotEmpty() }
        val conversation = n.conversationTitle?.trim()?.takeIf { it.isNotEmpty() }

        if (conversation != null) {
            // Group chat: messenger usually writes "Sender: message" in the text.
            val m = text?.let { prefixRegex.matchEntire(it) }
            return if (m != null) {
                Parsed(sender = m.groupValues[1].trim(), isGroup = true, body = m.groupValues[2])
            } else {
                Parsed(sender = title, isGroup = true, body = text.orEmpty())
            }
        }
        return Parsed(sender = title, isGroup = false, body = text.orEmpty())
    }
}
