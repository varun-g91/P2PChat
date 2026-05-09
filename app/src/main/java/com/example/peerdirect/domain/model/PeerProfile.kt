package com.example.peerdirect.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class PeerProfile(
    val peerId: String,
    val deviceName: String,
    val userName: String,
    val publicKey: String
)
