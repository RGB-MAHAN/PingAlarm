package com.pingalarm.engine

object TextUtils {

    /** Lowercases, maps Persian/Arabic digits and letter variants, collapses whitespace. */
    fun normalize(s: String): String {
        val mapped = buildString {
            for (c in s) {
                when (c) {
                    '\u200C', '\u200E', '\u200F' -> Unit           // ZWNJ, LRM, RLM
                    '\u064A' -> append('\u06CC')                    // Arabic yeh -> Persian yeh
                    '\u0643' -> append('\u06A9')                    // Arabic kaf -> Persian kaf
                    in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0'))
                    in '\u0660'..'\u0669' -> append('0' + (c - '\u0660'))
                    else -> append(c)
                }
            }
        }
        return mapped.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Parses "HH:mm" (Latin or Persian digits) into minute-of-day, or null if invalid. */
    fun parseHm(s: String?): Int? {
        if (s == null) return null
        val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(normalize(s)) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }
}
