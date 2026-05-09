package com.example.peerdirect.domain.repository

import android.util.Log
import com.example.peerdirect.data.local.UserDao
import com.example.peerdirect.data.models.UserProfile
import com.example.peerdirect.domain.managers.CryptoManager // Import CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class UserProfileRepository(private val userDao: UserDao) {
    val _TAG = this::class.simpleName
    val userProfile: Flow<UserProfile?> = userDao.getProfile()

    suspend fun saveProfile(username: String, imageUri: String?) {
        // Check if a profile already exists to preserve the peerId
        val currentProfile = userProfile.first()
        val peerId = currentProfile?.peerId ?: UUID.randomUUID().toString()

        // Generate a new key pair only if one doesn't already exist.
        val publicKey = if (currentProfile?.publicKey == null) {
            val keyPair = CryptoManager.generateEcdhKeyPair()
            CryptoManager.publicKeyToString(keyPair.public)
        } else {
            currentProfile.publicKey
        }

        val newProfile = UserProfile(
            id = 1,
            peerId = peerId,
            username = username,
            profileImageUri = imageUri,
            publicKey = publicKey
        )
        userDao.saveProfile(newProfile)
    }

    suspend fun userExists(): Boolean {
        val currentUser = userProfile.first()
        Log.d(_TAG, "Current User: ${currentUser?.username}")
        if (currentUser == null) return false;
        return true;
    }

    // New functions to retrieve keys
    suspend fun getPublicKey(): String? {
        return userProfile.first()?.publicKey
    }
}