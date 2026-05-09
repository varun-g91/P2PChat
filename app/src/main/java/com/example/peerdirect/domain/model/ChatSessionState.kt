package com.example.peerdirect.domain.model

import androidx.compose.runtime.Immutable
import javax.crypto.SecretKey

@Immutable
data class ChatSessionState(
    val thisPeerId: String,
    val thisPeerName: String,
    val otherPeerId: String?,
    val otherPeerName: String,
    val otherPeerImageBase64: String? = null,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val messages: List<Message> = emptyList(),
    val sessionKey: SecretKey? = null
)