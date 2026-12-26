package com.example.ui.terminal

import androidx.lifecycle.ViewModel
import com.example.data.ConnectionProfile
import com.example.tn5250.ConnectionState
import com.example.tn5250.ScreenSnapshot
import com.example.tn5250.Tn5250Client
import kotlinx.coroutines.flow.StateFlow

class TerminalViewModel(profile: ConnectionProfile) : ViewModel() {
    val client = Tn5250Client(profile)
    val connectionState: StateFlow<ConnectionState> = client.connectionState
    val screen: StateFlow<ScreenSnapshot> = client.screen
    val logs: StateFlow<List<String>> = client.logs

    init {
        client.connect()
    }

    fun reconnect() = client.connect()
    fun disconnect() = client.disconnect()
    fun updateField(fieldId: Int, text: String) = client.updateField(fieldId, text)
    fun selectField(fieldId: Int) = client.selectField(fieldId)
    fun tabNext() = client.tabField(1)
    fun tabPrev() = client.tabField(-1)
    fun clearActiveField() = client.clearActiveField()
    fun resetError() = client.resetError()
    fun sendAid(aidCode: Int, isSysReq: Boolean = false, isAttn: Boolean = false) =
        client.sendAid(aidCode, isSysReq = isSysReq, isAttn = isAttn)

    override fun onCleared() {
        super.onCleared()
        client.release()
    }
}
