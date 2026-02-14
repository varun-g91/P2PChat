package com.example.peerdirect.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "connected_peers")
data class ConnectedPeer(
    val userName: String? = null,
    val profileImageUrl: String? = null,
    @PrimaryKey val deviceAddress: String, // MAC address as ID
    val deviceName: String,
    val lastConnected: Long
)