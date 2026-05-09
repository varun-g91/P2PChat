package com.example.peerdirect.domain.managers

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

object CryptoManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val ECDH_KEY_ALIAS = "p2p_chat_ecdh_key"

    private const val EC_ALGORITHM = KeyProperties.KEY_ALGORITHM_EC
    private const val ECDH_AGREEMENT_ALGORITHM = "ECDH"

    private const val AES_ALGORITHM = KeyProperties.KEY_ALGORITHM_AES
    private const val AES_BLOCK_MODE = KeyProperties.BLOCK_MODE_GCM
    private const val AES_PADDING = KeyProperties.ENCRYPTION_PADDING_NONE
    private const val AES_TRANSFORMATION = "$AES_ALGORITHM/$AES_BLOCK_MODE/$AES_PADDING"
    private const val GCM_TAG_LENGTH = 128 // 128-bit tag

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    /**
     * Generates an ECDH key pair for key agreement and stores it in the Android Keystore.
     * If a key pair with the alias already exists, it will be overwritten.
     */
    fun generateEcdhKeyPair(): KeyPair {
        // Delete old key if it exists, to ensure clean state
        if (keyStore.containsAlias(ECDH_KEY_ALIAS)) {
            keyStore.deleteEntry(ECDH_KEY_ALIAS)
        }

        val keyPairGenerator = KeyPairGenerator.getInstance(
            EC_ALGORITHM,
            ANDROID_KEYSTORE
        )
        val parameterSpec = KeyGenParameterSpec.Builder(
            ECDH_KEY_ALIAS,
            KeyProperties.PURPOSE_AGREE_KEY // Purpose is for key agreement
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1")) // Standard curve
            .setUserAuthenticationRequired(false)
            .build()

        keyPairGenerator.initialize(parameterSpec)
        return keyPairGenerator.generateKeyPair()
    }

    

    /**
     * Retrieves the ECDH private key from the Android Keystore.
     * The key material itself is not exposed.
     */
    private fun getPrivateKey(): PrivateKey? {
        return (keyStore.getKey(ECDH_KEY_ALIAS, null) as? PrivateKey)
    }

    /**
     * Performs key agreement using ECDH to derive a shared secret AES key.
     * @param remotePublicKey The public key received from the other peer.
     * @return A SecretKey (AES) to be used for symmetric encryption, or null on failure.
     */
    fun performKeyAgreement(remotePublicKey: PublicKey): SecretKey? {
        return try {
            val privateKey = getPrivateKey() ?: return null
            val keyAgreement = KeyAgreement.getInstance(ECDH_AGREEMENT_ALGORITHM)
            keyAgreement.init(privateKey)
            keyAgreement.doPhase(remotePublicKey, true)

            val sharedSecret = keyAgreement.generateSecret()

            // Use SHA-256 as a simple Key Derivation Function (KDF)
            val messageDigest = MessageDigest.getInstance("SHA-256")
            val derivedKey = messageDigest.digest(sharedSecret)

            // Create an AES SecretKey from the derived key
            SecretKeySpec(derivedKey, AES_ALGORITHM)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Generates a new AES secret key.
     * This key will be used for symmetric encryption of messages.
     */
    fun generateAesKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(AES_ALGORITHM)
        keyGenerator.init(256) // 256-bit AES key
        return keyGenerator.generateKey()
    }

    /**
     * Encrypts data using an AES secret key.
     * Returns a Pair of (encryptedData, IV).
     */
    fun encryptWithAes(data: ByteArray, secretKey: SecretKey): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encryptedBytes = cipher.doFinal(data)
        return Pair(encryptedBytes, iv)
    }

    /**
     * Decrypts data using an AES secret key and IV.
     */
    fun decryptWithAes(encryptedData: ByteArray, iv: ByteArray, secretKey: SecretKey): ByteArray? {
        return try {
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            cipher.doFinal(encryptedData)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Converts a PublicKey to its Base64 encoded String representation.
     */
    fun publicKeyToString(publicKey: PublicKey): String {
        return Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Converts a Base64 encoded String back to a PublicKey object.
     */
    fun stringToPublicKey(publicKeyString: String): PublicKey? {
        return try {
            val keyBytes = Base64.decode(publicKeyString, Base64.NO_WRAP)
            val keyFactory = KeyFactory.getInstance(EC_ALGORITHM) // Use EC algorithm
            keyFactory.generatePublic(X509EncodedKeySpec(keyBytes))
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Converts a SecretKey to its Base64 encoded String representation.
     */
    fun secretKeyToString(secretKey: SecretKey): String {
        return Base64.encodeToString(secretKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Converts a Base64 encoded String back to a SecretKey object.
     */
    fun stringToSecretKey(secretKeyString: String): SecretKey? {
        return try {
            val keyBytes = Base64.decode(secretKeyString, Base64.NO_WRAP)
            SecretKeySpec(keyBytes, 0, keyBytes.size, AES_ALGORITHM)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
