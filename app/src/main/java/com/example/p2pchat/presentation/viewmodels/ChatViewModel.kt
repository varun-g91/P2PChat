package com.example.p2pchat.presentation.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.p2pchat.domain.interfaces.P2pRepository
import com.example.p2pchat.domain.managers.ChatSocketManager
import com.example.p2pchat.domain.model.Message
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.uuid.Uuid

class ChatViewModel(
    private val p2pRepository: P2pRepository,
) : ViewModel() {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages = p2pRepository.chatSessionState
        .map { it?.messages ?: emptyList()}
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val chatSessionState = p2pRepository.chatSessionState

    private val _tag = "ChatViewModel"

    fun sendMessage(text: String) {
        if (text.isBlank()) return


        Log.d(_tag, "Message that has to be sent: ${text}")
        p2pRepository.sendMessage(text)
    }

    fun disconnect() {
        Log.d(_tag, "Stopping chat session.")
        p2pRepository.stopChatSession()
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
