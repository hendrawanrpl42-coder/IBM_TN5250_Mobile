package com.example.ui.terminal

import androidx.lifecycle.ViewModel
import com.example.data.ConnectionProfile
import com.example.tn5250.Tn5250Client
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class TerminalSessionEntry(
    val sessionId: String,
    val tabTitle: String,
    val profile: ConnectionProfile,
    val client: Tn5250Client
)

/**
 * Holds all live TN5250 sessions across screen navigation so leaving the Hosts/Terminal view
 * never disconnects active IBM i connections. Supports multiple simultaneous tabs.
 */
class TerminalSessionManager : ViewModel() {

    private val _sessions = MutableStateFlow<List<TerminalSessionEntry>>(emptyList())
    val sessions: StateFlow<List<TerminalSessionEntry>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val hostCounters = mutableMapOf<String, Int>()

    fun openNewSession(profile: ConnectionProfile): TerminalSessionEntry {
        val count = (hostCounters[profile.id] ?: 0) + 1
        hostCounters[profile.id] = count

        val shortName = profile.name
            .substringBefore(" (")
            .trim()
            .ifBlank { profile.host }
            .take(12)
        val tabTitle = if (count == 1 && _sessions.value.none { it.profile.id == profile.id }) {
            shortName
        } else {
            "$shortName #$count"
        }

        val client = Tn5250Client(profile)
        val entry = TerminalSessionEntry(
            sessionId = UUID.randomUUID().toString(),
            tabTitle = tabTitle,
            profile = profile,
            client = client
        )

        _sessions.value = _sessions.value + entry
        _activeSessionId.value = entry.sessionId
        client.connect()
        return entry
    }

    fun switchToSession(sessionId: String) {
        if (_sessions.value.any { it.sessionId == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

    /**
     * Returns to the Hosts / main navigation view while keeping ALL live 5250 sockets connected.
     */
    fun minimizeToMenu() {
        _activeSessionId.value = null
    }

    /**
     * Explicitly disconnects and closes a single session tab.
     */
    fun closeSession(sessionId: String) {
        val current = _sessions.value
        val idx = current.indexOfFirst { it.sessionId == sessionId }
        if (idx < 0) return

        val removed = current[idx]
        removed.client.release()

        val updated = current.filterNot { it.sessionId == sessionId }
        _sessions.value = updated

        if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = when {
                updated.isEmpty() -> null
                idx < updated.size -> updated[idx].sessionId
                else -> updated.last().sessionId
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        _sessions.value.forEach { it.client.release() }
        _sessions.value = emptyList()
        _activeSessionId.value = null
    }
}
