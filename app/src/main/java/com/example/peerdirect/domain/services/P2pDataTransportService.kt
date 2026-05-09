package com.example.peerdirect.domain.services

import android.util.Log
import com.example.peerdirect.domain.managers.ChatSocketManager
import com.example.peerdirect.domain.model.PacketHeader
import com.example.peerdirect.domain.model.PacketType
import com.example.peerdirect.domain.model.P2pPacket
import com.example.peerdirect.domain.model.PeerProfile
import com.example.peerdirect.domain.repository.UserProfileRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

class P2pDataTransportService(
    private val scope: CoroutineScope,
    private val isGroupOwner: Boolean,
    private val groupOwnerAddress: String,
    private val userProfileRepository: UserProfileRepository,
    private val chatSocketManager: ChatSocketManager,
    private val json: Json,
    private val onConnectionFailed: () -> Unit,
    private val onHandshakeCompleted: (PeerProfile) -> Unit,
    private val onPacketReceived: (P2pPacket) -> Unit
) {
    private val CONNECTION_TIMEOUT = 15000 // 15 seconds
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var serviceJob: Job? = null

    private val TAG = this::class.simpleName
    private val PORT = 8000

    fun start() {
        serviceJob?.cancel()
        serviceJob = scope.launch(Dispatchers.IO) {
            try {
                val localProfile = userProfileRepository.userProfile.first()
                if (localProfile == null) {
                    Log.e(TAG, "Local user profile not found. Cannot start service.")
                    onConnectionFailed()
                    return@launch
                }

                val localPeerId = localProfile.peerId
                val localUserName = localProfile.username
                val localPublicKey = localProfile.publicKey ?: ""

                if (isGroupOwner) {
                    Log.d(TAG, "Starting as Group Owner (Server)")
                    val MAX_RETRIES = 5
                    val RETRY_DELAY_MS = 2000L

                    var success = false
                    for (i in 0 until MAX_RETRIES) {
                        try {
                            if (!isActive) return@launch
                            
                            // To use reuseAddress effectively, it must be set BEFORE binding.
                            // ServerSocket(port) binds immediately.
                            serverSocket = ServerSocket().apply {
                                reuseAddress = true
                                bind(InetSocketAddress(PORT))
                                soTimeout = CONNECTION_TIMEOUT
                            }
                            Log.d(TAG, "ServerSocket bound successfully on attempt ${i + 1}")

                            val socket = try {
                                serverSocket!!.accept()
                            } catch (e: SocketTimeoutException) {
                                Log.e(TAG, "Server timed out waiting for client. Retrying...")
                                serverSocket?.close()
                                serverSocket = null
                                continue
                            }
                            chatSocketManager.attachSocket(socket)

                            val localHandshakePacket = P2pPacket.Handshake(
                                header = PacketHeader(
                                    sourceDeviceId = localPeerId,
                                    destinationDeviceId = "",
                                    ttl = 1,
                                    packetType = PacketType.HANDSHAKE
                                ),
                                peerId = localPeerId,
                                deviceName = localProfile.username,
                                userName = localUserName,
                                publicKey = localPublicKey
                            )
                            send(localHandshakePacket)
                            Log.d(TAG, "Sent local handshake packet to peer")

                            val remoteHandshakePacket = withTimeoutOrNull(CONNECTION_TIMEOUT.toLong()) {
                                var receivedPacket: P2pPacket? = null
                                val listenJob = launch {
                                    startListening { packet ->
                                        if (packet is P2pPacket.Handshake) {
                                            receivedPacket = packet
                                            this@launch.cancel()
                                        }
                                    }
                                }
                                listenJob.join()
                                receivedPacket
                            }

                            if (remoteHandshakePacket == null || remoteHandshakePacket !is P2pPacket.Handshake) {
                                Log.e(TAG, "Failed to receive remote handshake or timed out.")
                                throw Exception("Handshake failed")
                            }

                            val remotePeerProfile = PeerProfile(
                                peerId = remoteHandshakePacket.peerId,
                                deviceName = remoteHandshakePacket.deviceName,
                                userName = remoteHandshakePacket.userName,
                                publicKey = remoteHandshakePacket.publicKey
                            )
                            onHandshakeCompleted(remotePeerProfile)
                            Log.d(TAG, "Handshake completed with peer: ${remotePeerProfile.userName}")

                            success = true
                            startListening(onPacketReceived)
                            break 
                        } catch (e: java.net.BindException) {
                            Log.w(TAG, "Bind failed on attempt ${i + 1}: ${e.message}")
                            serverSocket?.close()
                            serverSocket = null
                            if (i < MAX_RETRIES - 1 && isActive) {
                                delay(RETRY_DELAY_MS)
                            } else if (isActive) {
                                throw e
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error during GO initialization: ${e.message}")
                            serverSocket?.close()
                            serverSocket = null
                            if (i < MAX_RETRIES - 1 && isActive) {
                                delay(RETRY_DELAY_MS)
                            } else if (isActive) {
                                throw e
                            }
                        }
                    }
                    
                    if (!success && isActive) {
                        onConnectionFailed()
                    }

                } else {
                    Log.d(TAG, "Starting as Client connecting to $groupOwnerAddress")
                    try {
                        clientSocket = Socket()
                        clientSocket!!.connect(InetSocketAddress(groupOwnerAddress, PORT), CONNECTION_TIMEOUT)
                        chatSocketManager.attachSocket(clientSocket!!)

                        val localHandshakePacket = P2pPacket.Handshake(
                            header = PacketHeader(
                                sourceDeviceId = localPeerId,
                                destinationDeviceId = "",
                                ttl = 1,
                                packetType = PacketType.HANDSHAKE
                            ),
                            peerId = localPeerId,
                            deviceName = localProfile.username,
                            userName = localUserName,
                            publicKey = localPublicKey
                        )
                        send(localHandshakePacket)
                        Log.d(TAG, "Client socket attached, sent local handshake.")

                        val remoteHandshakePacket = withTimeoutOrNull(CONNECTION_TIMEOUT.toLong()) {
                            var receivedPacket: P2pPacket? = null
                            val listenJob = launch {
                                startListening { packet ->
                                    if (packet is P2pPacket.Handshake) {
                                        receivedPacket = packet
                                        this@launch.cancel()
                                    }
                                }
                            }
                            listenJob.join()
                            receivedPacket
                        }

                        if (remoteHandshakePacket == null || remoteHandshakePacket !is P2pPacket.Handshake) {
                            Log.e(TAG, "Failed to receive remote handshake or timed out.")
                            if (isActive) onConnectionFailed()
                            return@launch
                        }

                        val remotePeerProfile = PeerProfile(
                            peerId = remoteHandshakePacket.peerId,
                            deviceName = remoteHandshakePacket.deviceName,
                            userName = remoteHandshakePacket.userName,
                            publicKey = remoteHandshakePacket.publicKey
                        )
                        onHandshakeCompleted(remotePeerProfile)
                        Log.d(TAG, "Handshake completed with peer: ${remotePeerProfile.userName}")

                        startListening(onPacketReceived)
                    } catch (e: Exception) {
                        Log.e(TAG, "Client failed to connect to GO.", e)
                        clientSocket?.close()
                        clientSocket = null
                        if (isActive) onConnectionFailed()
                        return@launch
                    }
                }
                
                if (isActive) {
                    Log.d(TAG, "Connection loop finished normally.")
                    onConnectionFailed()
                }
            } catch (e: Exception) {
                if (e !is CancellationException) {
                    Log.e(TAG, "P2pDataTransportService error", e)
                    if (isActive) onConnectionFailed()
                }
            } finally {
                withContext(NonCancellable) {
                    serverSocket?.close()
                    clientSocket?.close()
                }
            }
        }
    }

    private suspend fun startListening(onPacketReceived: (P2pPacket) -> Unit) {
        chatSocketManager.startListening { jsonString ->
            try {
                val packet = json.decodeFromString<P2pPacket>(jsonString)
                onPacketReceived(packet)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode packet", e)
            }
        }
    }

    suspend fun stop() {
        withContext(NonCancellable) {
            serviceJob?.cancelAndJoin()
            try {
                serverSocket?.close()
                clientSocket?.close()
                chatSocketManager.close()
                Log.d(TAG, "Data transfer service stopped.")
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping service", e)
            }
        }
    }

    fun send(packet: P2pPacket) {
        scope.launch(Dispatchers.IO) {
            try {
                val jsonString = json.encodeToString(P2pPacket.serializer(), packet)
                chatSocketManager.sendMessage(jsonString)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to encode and send packet", e)
            }
        }
    }
}
