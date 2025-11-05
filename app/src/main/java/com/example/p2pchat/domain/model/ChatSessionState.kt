package com.example.p2pchat.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ChatSessionState(
    val thisPeer: Peer,
    val otherPeer: Peer,
    val messages: List<Message> = emptyList(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val typingPeer: Peer? = null
)