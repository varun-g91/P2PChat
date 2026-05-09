package com.example.peerdirect.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val peerId: String,
    val username: String,
    val profileImageUri: String?,
    val publicKey: String? // Base64 encoded public key
)