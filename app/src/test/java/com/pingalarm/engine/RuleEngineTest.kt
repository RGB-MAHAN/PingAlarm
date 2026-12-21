package com.pingalarm.engine

import com.pingalarm.model.AlarmSettings
import com.pingalarm.model.Contact
import com.pingalarm.model.IncomingNotification
import com.pingalarm.model.Rule
import com.pingalarm.model.TimeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {

    private val elisa = Contact(id = "c1", name = "Elisa", aliases = listOf("الیسا"))
    private val noon = TimeContext(minuteOfDay = 12 * 60, dayOfWeek = 3)
    private val now = 10_000_000_000L

    private fun msg(
        title: String? = "Elisa",
        text: String? = "hello",
        pkg: String = "org.telegram.messenger",
        conv: String? = null,
        silent: Boolean = false,
        t: Long = now,
    ) = IncomingNotification(pkg, title, text, conv, t, silent)

    private fun engine(
        rules: List<Rule> = emptyList(),
        contacts: List<Contact> = listOf(elisa),
        globalEnabled: Boolean = true,
    ) = RuleEngine(AlarmSettings(globalEnabled = globalEnabled, contacts = contacts, rules = rules))

    private fun rule(id: String = "r", name: String = "rule", block: (Rule) -> Rule = { it }) =
        block(Rule(id = id, contactId = "c1", name = name))

    @Test fun privateMessageFromSelectedContactTriggers() {
        val m = engine().evaluate(msg(), noon, emptyMap())
        assertNotNull(m)
        assertEquals("Elisa", m!!.contact.name)
    }

    @Test fun unknownSenderDoesNotTrigger() {
        assertNull(engine().evaluate(msg(title = "Someone"), noon, emptyMap()))
    }

    @Test fun aliasMatchesSender() {
        assertNotNull(engine().evaluate(msg(title = "الیسا"), noon, emptyMap()))
    }

    @Test fun disabledContactDoesNotTrigger() {
        val off = elisa.copy(enabled = false)
        assertNull(engine(contacts = listOf(off)).evaluate(msg(), noon, emptyMap()))
    }

    @Test fun disabledCustomRulesDoNotFallBackToImplicitRule() {
        val off = rule { it.copy(enabled = false) }
        assertNull(engine(rules = listOf(off)).evaluate(msg(), noon, emptyMap()))
    }

    @Test fun globalSwitchOffBlocksEverything() {
        assertNull(engine(globalEnabled = false).evaluate(msg(), noon, emptyMap()))
    }

    @Test fun groupMessagesIgnoredByDefault() {
        val m = msg(title = "Family", text = "Elisa: hi", conv = "Family")
        assertNull(engine().evaluate(m, noon, emptyMap()))
    }

    @Test fun groupMessagesAllowedWhenRuleAllowsThem() {
        val m = msg(title = "Family", text = "Elisa: hi", conv = "Family")
        val e = engine(rules = listOf(rule { it.copy(allowGroups = true) }))
        assertNotNull(e.evaluate(m, noon, emptyMap()))
    }

    @Test fun keywordMustBePresent() {
        val e = engine(rules = listOf(rule { it.copy(keyword = "urgent") }))
        assertNotNull(e.evaluate(msg(text = "URGENT!! call me"), noon, emptyMap()))
        assertNull(e.evaluate(msg(text = "hello"), noon, emptyMap()))
    }

    @Test fun overnightWindowWorks() {
        val e = engine()
        assertTrue(e.inWindow(22 * 60, 6 * 60, 23 * 60))
        assertTrue(e.inWindow(22 * 60, 6 * 60, 5 * 60))
        assertFalse(e.inWindow(22 * 60, 6 * 60, 12 * 60))
    }

    @Test fun ruleOutsideTimeWindowDoesNotTrigger() {
        val e = engine(rules = listOf(rule { it.copy(startMinute = 22 * 60, endMinute = 6 * 60) }))
        assertNull(e.evaluate(msg(), noon, emptyMap()))
    }

    @Test fun weekdayFilterBlocksOtherDays() {
        val e = engine(rules = listOf(rule { it.copy(weekdays = setOf(1)) }))
        assertNull(e.evaluate(msg(), noon, emptyMap())) // noon is Wednesday (3)
    }

    @Test fun silentModeBlocksWhenRequired() {
        val e = engine(rules = listOf(rule { it.copy(requireNotSilent = true) }))
        assertNull(e.evaluate(msg(silent = true), noon, emptyMap()))
        assertNotNull(e.evaluate(msg(silent = false), noon, emptyMap()))
    }

    @Test fun firstInWindowSkipsRecentlyFiredRule() {
        val e = engine(rules = listOf(rule(id = "r") { it.copy(firstInWindowMinutes = 10) }))
        val recent = mapOf("r" to now - 5 * 60_000L)
        val old = mapOf("r" to now - 30 * 60_000L)
        assertNull(e.evaluate(msg(), noon, recent))
        assertNotNull(e.evaluate(msg(), noon, old))
    }

    @Test fun packageFilterRestrictsApps() {
        val e = engine(rules = listOf(rule { it.copy(packages = setOf("com.whatsapp")) }))
        assertNull(e.evaluate(msg(pkg = "org.telegram.messenger"), noon, emptyMap()))
        assertNotNull(e.evaluate(msg(pkg = "com.whatsapp"), noon, emptyMap()))
    }

    @Test fun higherPriorityRuleWins() {
        val low = rule(id = "low", name = "low") { it.copy(priority = 1) }
        val high = rule(id = "high", name = "high") { it.copy(priority = 5) }
        val m = engine(rules = listOf(low, high)).evaluate(msg(), noon, emptyMap())
        assertEquals("high", m!!.rule.name)
    }
}
