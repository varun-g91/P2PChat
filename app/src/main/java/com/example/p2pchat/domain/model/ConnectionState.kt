package com.example.p2pchat.domain.model

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data class Connecting(val peer: Peer?) : ConnectionState()
    data class Connected(val peer: Peer?) : ConnectionState()
    data class GroupFormed(val groupOwner: Peer) : ConnectionState()
}