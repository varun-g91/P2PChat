package com.example.p2pchat.presentation.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.p2pchat.domain.interfaces.P2pRepository
import com.example.p2pchat.domain.model.DiscoveryState
import com.example.p2pchat.domain.model.Peer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PeerDiscoveryViewModel(private val p2pRepository: P2pRepository) : ViewModel() {

    val discoveryState: StateFlow<DiscoveryState> = p2pRepository.discoveryState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DiscoveryState.IDLE
    )

    // Transform the discoveryState flow into a statusMessage flow
    val statusMessage: StateFlow<String> = discoveryState.map { state ->
        when (state) {
            DiscoveryState.IDLE -> "No peers found yet. Start scanning!"
            DiscoveryState.DISCOVERING -> "Scanning for peers..."
            DiscoveryState.DISCOVERY_FAILED -> "Discovery failed. Please try again."
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "No peers found yet. Start scanning!"
    )

    val isDiscovering: StateFlow<Boolean> = discoveryState.map { state ->
        when(state) {
            DiscoveryState.IDLE -> false
            DiscoveryState.DISCOVERING -> true
            DiscoveryState.DISCOVERY_FAILED -> false
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val discoveredPeers: StateFlow<List<Peer>> = p2pRepository.discoveredPeers.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    fun startDiscovery() {
        p2pRepository.startDiscovery()
    }

    fun stopDiscovery() {
        p2pRepository.stopDiscovery()
    }

    fun connectToPeer(peer: Peer) {
        Log.d("PeerDiscoveryViewModel", "Connecting to peer: $peer")
        p2pRepository.connect(peer)
    }

    suspend fun disconnect() {
        Log.d("PeerDiscoveryViewModel", "Disconnecting")
        p2pRepository.disconnect()
        p2pRepository.stopChatSession()
    }
}
