package com.example.p2pchat.domain.managers

import android.util.Log
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Socket

class ChatSocketManager {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null
    private var listeningJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _TAG = this::class.simpleName
    fun attachSocket(socket: Socket) {
        // Close existing socket if any
        close()

        this.socket = socket
        reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
    }

    fun startListening(onDataReceived: (String) -> Unit) {
        listeningJob?.cancel()

        listeningJob = scope.launch {
            try {
                while (isActive) {
                    Log.d(_TAG, "Trying to read incoming messages...")
                    val line = reader?.readLine()
                    Log.d(_TAG, "Message received: $line")
                    if (line == null) {
                        Log.d("ChatSocketManager", "Connection closed by peer")
                        break
                    }
                    onDataReceived(line)
                }
            } catch (e: CancellationException) {
                Log.d("ChatSocketManager", "Listening cancelled")
            } catch (e: Exception) {
                Log.e("ChatSocketManager", "Error reading data", e)
            }
        }
    }

    fun sendMessage(message: String) {
        scope.launch {
            try {
                Log.d(_TAG, "Sending message: $message")
                writer?.write(message)
                writer?.newLine()
                writer?.flush()
                Log.d(_TAG, "Flushed message to buffer writer")
            } catch (e: Exception) {
                Log.e("ChatSocketManager", "Error sending message", e)
            }
        }
    }

    fun close() {
        listeningJob?.cancel()
        listeningJob = null

        try {
            reader?.close()
            writer?.close()
            socket?.close()
        } catch (e: Exception) {
            Log.e("ChatSocketManager", "Error closing socket", e)
        } finally {
            reader = null
            writer = null
            socket = null
        }
    }
}