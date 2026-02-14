package com.example.peerdirect.domain.interfaces

import android.net.wifi.p2p.WifiP2pDevice
import com.example.peerdirect.domain.model.ChatSessionState
import com.example.peerdirect.domain.model.ConnectionState
import com.example.peerdirect.domain.model.DiscoveryState
import com.example.peerdirect.domain.model.Peer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface P2pRepository {
    val discoveryState: StateFlow<DiscoveryState>
    val connectionState: StateFlow<ConnectionState>
    val discoveredPeers: StateFlow<List<Peer>>
    
    // New: Expose persistent peers
    val recentPeers: Flow<List<Peer>>

    val chatSessionState: StateFlow<ChatSessionState?>

    /** Initiates Wi-Fi Direct peer discovery. */
    fun startDiscovery()

    /** Stops Wi-Fi Direct peer discovery. */
    fun stopDiscovery()

    /** Initiates connection/group formation with the selected peer. */
    fun connect(peer: Peer)

    /** Disconnects the current group. */
    suspend fun disconnect()

    fun updatePeersList(devices: Collection<WifiP2pDevice>)

    fun updateThisDevice(device: WifiP2pDevice)

    fun handleConnectionChange()

    fun initialize()

    fun createGroup()

    fun sendMessage(text: String)

    fun stopChatSession()

}