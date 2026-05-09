package com.example.peerdirect.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

enum class PacketType {
    HANDSHAKE,
    PROFILE_IMAGE,
    CHAT,
    ENCRYPTED_MESSAGE, // New type for encrypted messages
    SOS_BROADCAST, // For FR-1.4.3
    GROUP_MESSAGE // For FR-1.4.2
}

@Serializable
data class PacketHeader(
    val packetId: String = UUID.randomUUID().toString(),
    val sourceDeviceId: String,
    val destinationDeviceId: String, // Final destination
    val ttl: Int,
    val hopCount: Int = 0,
    val packetType: PacketType
)

@Serializable
sealed class P2pPacket {
    // Common header for all packets
    abstract val header: PacketHeader

    /**
     * Sent once by each device upon connection to exchange IDs, names, and public key.
     */
    @Serializable
    data class Handshake(
        override val header: PacketHeader,
        val peerId: String, // This is the DeviceID (UUID)
        val deviceName: String,
        val userName: String,
        val publicKey: String // Base64 encoded public key
    ) : P2pPacket()

    /**
     * Sent to share the user's profile image.
     */
    @Serializable
    data class ProfileImage(
        override val header: PacketHeader,
        val peerId: String,
        val imageBase64: String
    ) : P2pPacket()

    /**
     * Sent for all subsequent chat messages.
     */
    @Serializable
    data class Chat(
        override val header: PacketHeader,
        val message: Message
    ) : P2pPacket()

    /**
     * Encrypted message payload. Intermediate nodes can only read the header.
     */
    @Serializable
    data class EncryptedMessage(
        override val header: PacketHeader,
        val encryptedPayload: String, // Base64 encoded encrypted message
        val iv: String // Base64 encoded IV for AES-GCM
    ) : P2pPacket()
}