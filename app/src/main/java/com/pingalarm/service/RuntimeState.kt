package com.pingalarm.service

/** In-process state shared by the listener and the alarm service. Not persisted. */
object RuntimeState {
    val lastFired: MutableMap<String, Long> = mutableMapOf()
    @Volatile var soundError: Boolean = false
}
