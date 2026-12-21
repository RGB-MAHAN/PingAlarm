package com.pingalarm.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextUtilsTest {

    @Test fun persianDigitsAreNormalized() {
        assertEquals("12:30", TextUtils.normalize("۱۲:۳۰"))
    }

    @Test fun arabicLetterVariantsMatchPersian() {
        assertEquals(TextUtils.normalize("علی"), TextUtils.normalize("علي"))
    }

    @Test fun parseHmAcceptsPersianDigits() {
        assertEquals(23 * 60 + 5, TextUtils.parseHm("۲۳:۰۵"))
    }

    @Test fun parseHmRejectsInvalidTime() {
        assertNull(TextUtils.parseHm("25:00"))
        assertNull(TextUtils.parseHm("nope"))
        assertNull(TextUtils.parseHm(null))
    }
}
