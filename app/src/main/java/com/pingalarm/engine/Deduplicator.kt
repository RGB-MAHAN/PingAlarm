package com.pingalarm.engine

/** Drops the same message key seen again within [windowMs] (one message often posts several notifications). */
class Deduplicator(private val windowMs: Long = 5_000L) {

    private val seen = LinkedHashMap<String, Long>()

    @Synchronized
    fun isDuplicate(key: String, nowMs: Long): Boolean {
        val it = seen.entries.iterator()
        while (it.hasNext()) {
            if (nowMs - it.next().value > windowMs) it.remove() else break
        }
        if (seen.containsKey(key)) return true
        seen[key] = nowMs
        if (seen.size > 200) seen.remove(seen.keys.first())
        return false
    }
}
