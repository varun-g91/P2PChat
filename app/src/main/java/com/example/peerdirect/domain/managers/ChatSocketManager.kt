package com.example.peerdirect.domain.managers

import android.util.Log
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Socket

class ChatSocketManager {
    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var reader: BufferedReader? = null

    @Volatile
    private var writer: BufferedWriter? = null
    private var listeningJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _TAG = this::class.simpleName
    fun attachSocket(socket: Socket) {
        Log.d(_TAG, "Attaching socket...")
        close() // Close any old socket first

        try {
            this.socket = socket
            // 1. Create a WRITER that adds a newline
            this.writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
            // 2. Create a READER that reads by newline
            this.reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            Log.d(_TAG, "Socket attached with Reader/Writer: $socket")
        } catch (e: IOException) {
            Log.e(_TAG, "Error attaching socket streams", e)
            close() // Clean up if fails
        }
    }

    suspend fun startListening(onDataReceived: (String) -> Unit) {
        val stream = reader
        if (stream == null) {
            Log.e(_TAG, "Cannot listen, reader is null.")
            return
        }

        Log.d(_TAG, "Starting read loop...")
        // Run the blocking read loop on Dispatchers.IO
        withContext(Dispatchers.IO) {
            try {
                while (isActive) {
                    Log.d(_TAG, "Waiting for a line...")
                    val line = stream.readLine()

                    if (line == null) {
                        Log.d(_TAG, "Connection closed by peer (readLine returned null).")
                        break // Exit the loop
                    } else {
                        Log.d(_TAG, "Message received.")
                        onDataReceived(line)
                    }
                }
            } catch (e: IOException) {
                Log.w(_TAG, "Listening error or socket closed", e)
            } finally {
                Log.d(_TAG, "Listening loop finished.")
                // Do NOT close here, as the socket might be reused for subsequent listening
                // The P2pDataTransportService is responsible for calling close() on the manager
            }
        }
    }

    suspend fun sendMessage(message: String) {
        val stream = writer
        if (stream == null) {
            Log.e("ChatSocketManager", "Cannot send message, output stream is null.")
            return
        }

        Log.d(_TAG, "Message to be sent: ${message.toString()}")

        // Run blocking I/O on the IO dispatcher
        withContext(Dispatchers.IO) {
            try {
                stream.write(message)
                stream.newLine()
                stream.flush()
                Log.d(_TAG, "Flushed message to writer")
            } catch (e: IOException) {
                Log.e(_TAG, "Failed to send message", e)
                close() // Close connection on a write error
            }
        }
    }

    fun close() {
        try {
            // Close streams first, then socket
            reader?.close()
            writer?.close()
            socket?.close()
        } catch (e: IOException) {
            Log.w("ChatSocketManager", "Error closing socket", e)
        }
        socket = null
        writer = null
        reader = null
        Log.d("ChatSocketManager", "Socket manager closed and cleaned up.")
    }
}