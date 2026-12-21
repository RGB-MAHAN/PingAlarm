package com.pingalarm.engine

import com.pingalarm.model.IncomingNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenderParserTest {

    private fun n(title: String?, text: String?, conv: String? = null) =
        IncomingNotification("org.telegram.messenger", title, text, conv, 0L, false)

    @Test fun privateChatUsesTitleAsSender() {
        val p = SenderParser.parse(n("Elisa", "hi"))
        assertEquals("Elisa", p.sender)
        assertFalse(p.isGroup)
        assertEquals("hi", p.body)
    }

    @Test fun groupMessageTakesSenderFromPrefix() {
        val p = SenderParser.parse(n("Family", "Mom: dinner at 8", conv = "Family"))
        assertTrue(p.isGroup)
        assertEquals("Mom", p.sender)
        assertEquals("dinner at 8", p.body)
    }
}
