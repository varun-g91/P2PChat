package com.example.peerdirect.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.util.UUID

enum class MessageStatus {
    PENDING,
    DELIVERED,
    FORWARDED,
    FAILED
}

@Serializable
@Immutable
data class Message(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val senderId: String? = null,
    val status: MessageStatus = MessageStatus.PENDING, // New field
    val path: List<String> = emptyList() // New field
) {
    @Transient
    var isSentByMe: Boolean = false
}
