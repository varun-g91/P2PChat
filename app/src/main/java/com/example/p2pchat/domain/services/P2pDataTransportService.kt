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
    private val chatSocketManager: ChatSocketManager
) {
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
                    serverSocket!!.soTimeout = 15000 // 15 seconds
                    serverSocket!!.soTimeout = 15000 // 15 seconds
                    val socket = try {
                        serverSocket!!.accept()
                    } catch (e: SocketTimeoutException) {
                        Log.e(TAG, "Server timed out waiting for client.")
                        return@launch
                    }
                    chatSocketManager.attachSocket(socket)
                } else {
                    Log.d(TAG, "Starting as Client connecting to $groupOwnerAddress")
                    clientSocket = Socket().apply {
                        connect(InetSocketAddress(groupOwnerAddress, PORT))
                    }
                    chatSocketManager.attachSocket(clientSocket!!)
                }
                chatSocketManager.startListening(onDataReceived)
            } catch (e: Exception) {
                if (e is DataTransferServiceException) {
                    Log.e(TAG, "Connection failed: ${e.message}", e)
                } else {
                    Log.e(TAG, "An error occurred during connection setup: ${e.message}", e)
                }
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
        chatSocketManager.sendMessage(message)
    }

    fun listen() {
        chatSocketManager.startListening(onDataReceived)
    }
}
