package com.example.peerdirect.domain.model

import kotlinx.serialization.Serializable

@Serializable
sealed class P2pPacket {
    /**
     * Sent once by each device upon connection to exchange IDs and names.
     */
    @Serializable
    data class Handshake(
        val peerId: String,
        val deviceName: String,
        val userName: String
    ) : P2pPacket()

    /**
     * Sent to share the user's profile image.
     */
    @Serializable
    data class ProfileImage(
        val peerId: String,
        val imageBase64: String
    ) : P2pPacket()

    /**
     * Sent for all subsequent chat messages.
     */
    @Serializable
    data class Chat(val message: Message) : P2pPacket()
}