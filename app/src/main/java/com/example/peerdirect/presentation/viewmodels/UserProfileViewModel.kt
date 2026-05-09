package com.example.peerdirect.presentation.viewmodels

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.peerdirect.domain.managers.CryptoManager
import com.example.peerdirect.domain.repository.UserProfileRepository
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

@Serializable
data class ShareableProfileInfo(
    val peerId: String,
    val username: String,
    val publicKey: String
)

class UserProfileViewModel(
    private val repository: UserProfileRepository,
    private val json: Json
) : ViewModel() {
    private val _userExists = MutableStateFlow(false)
    val userExists: Flow<Boolean> = _userExists.asStateFlow()

    val userProfile = repository.userProfile
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val publicKeyFingerprint: Flow<String?> = userProfile.map { profile ->
        profile?.publicKey?.let { key ->
            generateSha256Fingerprint(key)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _qrCodeBitmap = MutableStateFlow<Bitmap?>(null)
    val qrCodeBitmap: Flow<Bitmap?> = _qrCodeBitmap.asStateFlow()

    init {
        viewModelScope.launch {
            userProfile.collect { profile ->
                profile?.let {
                    generateQrCode(it.peerId, it.username, it.publicKey ?: "")
                }
            }
        }
    }

    fun checkUserExistance() {
        viewModelScope.launch {
            val exists = repository.userExists()
            _userExists.value = exists
        }
    }

    fun updateProfileImage(newUri: String) {
        val currentProfile = userProfile.value
        if (currentProfile != null) {
            viewModelScope.launch {
                repository.saveProfile(currentProfile.username, newUri)
            }
        }
    }

    private fun generateSha256Fingerprint(publicKey: String): String {
        return try {
            val keyBytes = CryptoManager.stringToPublicKey(publicKey)?.encoded ?: return "Error"
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(keyBytes)
            hash.joinToString(":") { "%02x".format(it) }.uppercase()
        } catch (e: Exception) {
            "Error generating fingerprint"
        }
    }

    private suspend fun generateQrCode(peerId: String, username: String, publicKey: String) {
        withContext(Dispatchers.IO) {
            try {
                val shareableInfo = ShareableProfileInfo(peerId, username, publicKey)
                val jsonString = json.encodeToString(shareableInfo)

                val writer = QRCodeWriter()
                val bitMatrix = writer.encode(jsonString, BarcodeFormat.QR_CODE, 512, 512)
                val width = bitMatrix.width
                val height = bitMatrix.height
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                for (x in 0 until width) {
                    for (y in 0 until height) {
                        bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                }
                _qrCodeBitmap.value = bitmap
            } catch (e: Exception) {
                e.printStackTrace()
                _qrCodeBitmap.value = null
            }
        }
    }
}