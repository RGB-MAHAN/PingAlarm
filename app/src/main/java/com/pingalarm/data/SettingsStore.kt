package com.pingalarm.data

import android.content.Context
import com.pingalarm.model.AlarmProfile
import com.pingalarm.model.AlarmSettings
import com.pingalarm.model.Contact
import com.pingalarm.model.HistoryEntry
import com.pingalarm.model.Rule
import org.json.JSONArray
import org.json.JSONObject

/** Persists settings and history as JSON in private SharedPreferences. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("ping_alarm", Context.MODE_PRIVATE)

    fun load(): AlarmSettings = try {
        decodeSettings(JSONObject(prefs.getString(KEY_SETTINGS, null) ?: "{}"))
    } catch (e: Exception) {
        AlarmSettings()
    }

    fun save(settings: AlarmSettings) {
        prefs.edit().putString(KEY_SETTINGS, encodeSettings(settings).toString()).apply()
    }

    fun loadHistory(): List<HistoryEntry> = try {
        val arr = JSONArray(prefs.getString(KEY_HISTORY, null) ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            HistoryEntry(o.getLong("t"), o.getString("c"), o.getString("p"), o.getString("r"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun addHistory(entry: HistoryEntry) {
        val list = (listOf(entry) + loadHistory()).take(MAX_HISTORY)
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().put("t", e.timeMillis).put("c", e.contactName).put("p", e.packageName).put("r", e.ruleName))
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    // ---- encoding ----

    private fun encodeSettings(s: AlarmSettings): JSONObject = JSONObject()
        .put("globalEnabled", s.globalEnabled)
        .put("contacts", JSONArray(s.contacts.map { encodeContact(it) }))
        .put("rules", JSONArray(s.rules.map { encodeRule(it) }))

    private fun encodeContact(c: Contact): JSONObject = JSONObject()
        .put("id", c.id)
        .put("name", c.name)
        .put("aliases", JSONArray(c.aliases))
        .put("enabled", c.enabled)
        .put("profile", encodeProfile(c.profile))

    private fun encodeProfile(p: AlarmProfile): JSONObject = JSONObject().apply {
        p.soundUri?.let { put("soundUri", it) }
        put("volume", p.volume.toDouble())
        put("durationSec", p.durationSec)
        put("repeatCount", p.repeatCount)
        put("vibrate", p.vibrate)
        put("delayMs", p.delayMs)
    }

    private fun encodeRule(r: Rule): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("contactId", r.contactId)
        put("name", r.name)
        put("enabled", r.enabled)
        put("priority", r.priority)
        put("packages", JSONArray(r.packages.toList()))
        put("weekdays", JSONArray(r.weekdays.toList()))
        put("requireNotSilent", r.requireNotSilent)
        put("allowGroups", r.allowGroups)
        r.keyword?.let { put("keyword", it) }
        r.startMinute?.let { put("startMinute", it) }
        r.endMinute?.let { put("endMinute", it) }
        r.firstInWindowMinutes?.let { put("firstInWindowMinutes", it) }
    }

    // ---- decoding ----

    private fun decodeSettings(o: JSONObject): AlarmSettings = AlarmSettings(
        globalEnabled = o.optBoolean("globalEnabled", true),
        contacts = o.optJSONArray("contacts").objects { decodeContact(it) },
        rules = o.optJSONArray("rules").objects { decodeRule(it) },
    )

    private fun decodeContact(o: JSONObject): Contact = Contact(
        id = o.getString("id"),
        name = o.getString("name"),
        aliases = o.optJSONArray("aliases").strings(),
        enabled = o.optBoolean("enabled", true),
        profile = decodeProfile(o.optJSONObject("profile") ?: JSONObject()),
    )

    private fun decodeProfile(o: JSONObject): AlarmProfile = AlarmProfile(
        soundUri = o.optString("soundUri", "").ifEmpty { null },
        volume = o.optDouble("volume", 0.8).toFloat(),
        durationSec = o.optInt("durationSec", 30),
        repeatCount = o.optInt("repeatCount", 1),
        vibrate = o.optBoolean("vibrate", true),
        delayMs = o.optLong("delayMs", 0L),
    )

    private fun decodeRule(o: JSONObject): Rule = Rule(
        id = o.getString("id"),
        contactId = o.getString("contactId"),
        name = o.optString("name", "قانون"),
        enabled = o.optBoolean("enabled", true),
        priority = o.optInt("priority", 0),
        packages = o.optJSONArray("packages").strings().toSet(),
        keyword = o.optString("keyword", "").ifEmpty { null },
        startMinute = if (o.has("startMinute")) o.getInt("startMinute") else null,
        endMinute = if (o.has("endMinute")) o.getInt("endMinute") else null,
        weekdays = o.optJSONArray("weekdays").ints(),
        requireNotSilent = o.optBoolean("requireNotSilent", false),
        firstInWindowMinutes = if (o.has("firstInWindowMinutes")) o.getInt("firstInWindowMinutes") else null,
        allowGroups = o.optBoolean("allowGroups", false),
    )

    private fun <T> JSONArray?.objects(f: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }

    private fun JSONArray?.ints(): Set<Int> =
        if (this == null) emptySet() else (0 until length()).map { getInt(it) }.toSet()

    companion object {
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_HISTORY = "history_json"
        private const val MAX_HISTORY = 100
    }
}
