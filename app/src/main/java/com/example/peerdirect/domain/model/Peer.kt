package com.example.peerdirect.domain.model

data class Peer(
    val userName: String? = null,
    val deviceName: String,
    val deviceAddress: String, // MAC Address
    val isGroupOwner: Boolean = false,
    val ipAddress: String? = null // Only valid after connection established
)