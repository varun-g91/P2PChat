package com.example.p2pchat.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ChatSessionState(
    val thisPeerId: String,
    val thisPeerName: String,
    val otherPeerId: String?,
    val otherPeerName: String,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val messages: List<Message> = emptyList(),
)