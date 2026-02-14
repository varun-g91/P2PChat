package com.example.peerdirect.presentation.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.peerdirect.domain.interfaces.P2pRepository
import com.example.peerdirect.domain.model.ConnectionState
import com.example.peerdirect.domain.model.DiscoveryState
import com.example.peerdirect.domain.model.Peer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecentPeerUiModel(
    val peer: Peer,
    val isOnline: Boolean
)

class PeerDiscoveryViewModel(private val p2pRepository: P2pRepository) : ViewModel() {

    private val _navigationEvent = MutableSharedFlow<Unit>()
    val navigationEvent: SharedFlow<Unit> = _navigationEvent.asSharedFlow()

    val discoveryState: StateFlow<DiscoveryState> = p2pRepository.discoveryState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DiscoveryState.IDLE
    )

    val statusMessage: StateFlow<String> = discoveryState.map { state ->
        when (state) {
            DiscoveryState.IDLE -> "Idle"
            DiscoveryState.DISCOVERING -> "Scanning..."
            DiscoveryState.DISCOVERY_FAILED -> "Discovery failed"
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Idle"
    )

    val isDiscovering: StateFlow<Boolean> = discoveryState.map { state ->
        state == DiscoveryState.DISCOVERING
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

    // Recent peers with online status
    val recentPeers: StateFlow<List<RecentPeerUiModel>> = combine(
        p2pRepository.recentPeers,
        p2pRepository.discoveredPeers
    ) { recent, discovered ->
        val discoveredAddresses = discovered.map { it.deviceAddress }.toSet()
        recent.map { peer ->
            RecentPeerUiModel(
                peer = peer,
                isOnline = discoveredAddresses.contains(peer.deviceAddress)
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val connectedPeer = p2pRepository.connectionState.map { state ->
        if (state is ConnectionState.Connected) state.peer else null
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    fun startDiscovery() {
        p2pRepository.startDiscovery()
    }

    fun stopDiscovery() {
        p2pRepository.stopDiscovery()
    }

    fun connectToPeer(peer: Peer) {
        val currentPeer = connectedPeer.value
        if (currentPeer != null && currentPeer.deviceAddress == peer.deviceAddress) {
            Log.d("PeerDiscoveryViewModel", "Already connected to ${peer.deviceName}. Navigating to chat.")
            viewModelScope.launch {
                _navigationEvent.emit(Unit)
            }
        } else {
            Log.d("PeerDiscoveryViewModel", "Connecting to peer: $peer")
            p2pRepository.connect(peer)
        }
    }

    suspend fun disconnect() {
        Log.d("PeerDiscoveryViewModel", "Disconnecting")
        p2pRepository.disconnect()
        p2pRepository.stopChatSession()
    }
}
