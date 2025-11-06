package com.example.p2pchat.domain.services

import android.util.Log
import com.example.p2pchat.domain.exceptions.DataTransferServiceException
import com.example.p2pchat.domain.managers.ChatSocketManager
import kotlinx.coroutines.*
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

class P2pDataTransportService(
    private val scope: CoroutineScope,
    private val isGroupOwner: Boolean,
    private val groupOwnerAddress: String,
    private val onDataReceived: (String) -> Unit,
    private val chatSocketManager: ChatSocketManager,
    private val handshakePacketJson: String,
    private val onConnectionFailed: () -> Unit
) {
    private val CONNECTION_TIMEOUT = 15000 // 15 seconds
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null

    private val TAG = this::class.simpleName
    private val PORT = 8000

    fun start() {
        scope.launch(Dispatchers.IO) {
            try {
                if (isGroupOwner) {
                    Log.d(TAG, "Starting as Group Owner (Server)")
                    serverSocket = ServerSocket(PORT)
                    serverSocket!!.soTimeout = CONNECTION_TIMEOUT
                    serverSocket!!.soTimeout = CONNECTION_TIMEOUT
                    val socket = try {
                        serverSocket!!.accept()
                    } catch (e: SocketTimeoutException) {
                        Log.e(TAG, "Server timed out waiting for client.")
                        onConnectionFailed()
                        return@launch
                    }
                    chatSocketManager.attachSocket(socket)
                    // send handshake packet
                    chatSocketManager.sendMessage(handshakePacketJson)
                    Log.d(TAG, "Send handshake packet to peer")
                    chatSocketManager.startListening(onDataReceived)

                } else {
                    Log.d(TAG, "Starting as Client connecting to $groupOwnerAddress")
                    clientSocket = Socket()
                    try {
                        // Add a connect timeout to the client
                        clientSocket!!.connect(InetSocketAddress(groupOwnerAddress, PORT), CONNECTION_TIMEOUT)
                    } catch (e: Exception) { // Catches SocketTimeoutException, ConnectionRefused, etc.
                        Log.e(TAG, "Client failed to connect to GO.", e)
                        onConnectionFailed() // <-- NOTIFY REPO
                        return@launch
                    }
                    chatSocketManager.attachSocket(clientSocket!!)
                    chatSocketManager.sendMessage(handshakePacketJson)
                    Log.d(TAG, "Client socket attached, sent handshake.")
                    chatSocketManager.startListening(onDataReceived)
                }
                // When startListening finishes, it means the connection is dead.
                Log.d(TAG, "Connection loop finished.")
                onConnectionFailed() // Tell the repo to clean up
            } catch (e: Exception) {
                onConnectionFailed()
                // Ensure cleanup is called on failure
                scope.launch(Dispatchers.IO) { stop() }
            }
        }
    }

    suspend fun stop() {
        withContext(Dispatchers.IO) {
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

    fun send(message: String) {
        scope.launch(Dispatchers.IO) {
            chatSocketManager.sendMessage(message)
        }
    }
}
