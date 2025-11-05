package com.example.p2pchat.domain.model

data class Peer(
    val peerName: String? = null,
    val deviceName: String,
    val deviceAddress: String, // MAC Address
    val isGroupOwner: Boolean = false,
    val ipAddress: String? = null // Only valid after connection established
)