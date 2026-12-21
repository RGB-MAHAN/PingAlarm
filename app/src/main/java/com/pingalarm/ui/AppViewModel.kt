package com.pingalarm.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.pingalarm.data.SettingsStore
import com.pingalarm.model.AlarmSettings
import com.pingalarm.model.Contact
import com.pingalarm.model.HistoryEntry
import com.pingalarm.model.Rule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore(app)

    private val _settings = MutableStateFlow(store.load())
    val settings: StateFlow<AlarmSettings> = _settings.asStateFlow()

    private val _history = MutableStateFlow(store.loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    fun refreshHistory() {
        _history.value = store.loadHistory()
    }

    private fun update(transform: (AlarmSettings) -> AlarmSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        store.save(next)
    }

    fun setGlobalEnabled(enabled: Boolean) = update { it.copy(globalEnabled = enabled) }

    fun upsertContact(c: Contact) = update { s ->
        s.copy(contacts = s.contacts.filterNot { it.id == c.id } + c)
    }

    fun deleteContact(id: String) = update { s ->
        s.copy(
            contacts = s.contacts.filterNot { it.id == id },
            rules = s.rules.filterNot { it.contactId == id },
        )
    }

    fun upsertRule(r: Rule) = update { s ->
        s.copy(rules = s.rules.filterNot { it.id == r.id } + r)
    }

    fun deleteRule(id: String) = update { s ->
        s.copy(rules = s.rules.filterNot { it.id == id })
    }

    fun clearHistory() {
        store.clearHistory()
        _history.value = emptyList()
    }

    fun deleteAllData() {
        store.clearAll()
        _settings.value = AlarmSettings()
        _history.value = emptyList()
    }
}
