package com.example.p2pchat.domain.model

import kotlinx.serialization.Serializable

@Serializable
sealed class P2pPacket {
    /**
     * Sent once by each device upon connection to exchange IDs and names.
     */
    @Serializable
    data class Handshake(val peerId: String, val deviceName: String) : P2pPacket()

    /**
     * Sent for all subsequent chat messages.
     */
    @Serializable
    data class Chat(val message: Message) : P2pPacket()
}