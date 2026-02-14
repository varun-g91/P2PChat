package com.example.peerdirect.data.remote

import android.Manifest
import android.content.Context
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Looper
import android.util.Base64
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import com.example.peerdirect.data.local.ConnectedPeerDao
import com.example.peerdirect.data.models.ConnectedPeer
import com.example.peerdirect.domain.interfaces.P2pRepository
import com.example.peerdirect.domain.managers.ChatSocketManager
import com.example.peerdirect.domain.model.ChatSessionState
import com.example.peerdirect.domain.model.ConnectionState
import com.example.peerdirect.domain.model.ConnectionStatus
import com.example.peerdirect.domain.model.DiscoveryState
import com.example.peerdirect.domain.model.Message
import com.example.peerdirect.domain.model.P2pPacket
import com.example.peerdirect.domain.model.Peer
import com.example.peerdirect.domain.repository.UserProfileRepository
import com.example.peerdirect.domain.services.P2pBroadcastReceiver
import com.example.peerdirect.domain.services.P2pDataTransportService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.coroutines.resume
import androidx.core.graphics.scale
import androidx.core.net.toUri

class P2pRepositoryImpl(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val chatSocketManager: ChatSocketManager,
    private val userProfileRepository: UserProfileRepository,
    private val connectedPeerDao: ConnectedPeerDao
) : P2pRepository {


    private val _TAG = this::class.simpleName

    private val manager: WifiP2pManager =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager
    private val channel: WifiP2pManager.Channel =
        manager.initialize(context, Looper.getMainLooper(), null)

    // State Flows
    private val _discoveryState = MutableStateFlow(DiscoveryState.IDLE)
    override val discoveryState: StateFlow<DiscoveryState> = _discoveryState.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredPeers = MutableStateFlow<List<Peer>>(emptyList())
    override val discoveredPeers: StateFlow<List<Peer>> = _discoveredPeers.asStateFlow()

    // Map internal DB entity to Domain model
    override val recentPeers: Flow<List<Peer>> = connectedPeerDao.getAllConnectedPeers()
        .map { list ->
            list.map { dbPeer ->
                Peer(
                    deviceName = dbPeer.deviceName,
                    deviceAddress = dbPeer.deviceAddress ?: "",
                    // We don't know if they are group owner or what their IP is right now
                    isGroupOwner = false,
                    ipAddress = null
                )
            }
        }

    private val _chatSessionState = MutableStateFlow<ChatSessionState?>(null)
    override val chatSessionState: StateFlow<ChatSessionState?> = _chatSessionState.asStateFlow()

    // Peer Id
    private val thisPeerId = UUID.randomUUID().toString()
    private var otherPeerId: String? = null

    private var thisDevice: Peer? = null
    private var otherDevice: Peer? = null
    private var dataTransferService: P2pDataTransportService? = null
    private var connectionJob: Job? = null

    private val receiver = P2pBroadcastReceiver(manager, channel, this)
    private val intentFilter = IntentFilter().apply {
        addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
    }

    init {
        ContextCompat.registerReceiver(
            context,
            receiver,
            intentFilter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun initialize() {}

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    override fun startDiscovery() {
        manager.discoverPeers(
            channel,
            actionListener(
                "Peer discovery started successfully.",
                "Peer discovery failed to start."
            ) {
                _discoveryState.value = DiscoveryState.DISCOVERING
            })
    }

    override fun stopDiscovery() {
        manager.stopPeerDiscovery(
            channel,
            actionListener("Peer discovery stopped.", "Failed to stop peer discovery.") {
                _discoveryState.value = DiscoveryState.IDLE
            })
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    override fun createGroup() {
        manager.createGroup(
            channel,
            actionListener("Group created successfully.", "Failed to create group.")
        )
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    override fun connect(peer: Peer) {
        val config =
            WifiP2pConfig().apply { deviceAddress = peer.deviceAddress; wps.setup = WpsInfo.PBC }
        manager.connect(
            channel,
            config,
            actionListener(
                "Connection request to ${peer.deviceName} successful.",
                "Failed to connect to ${peer.deviceName}."
            )
        )
    }

    override suspend fun disconnect() {
        connectionJob?.cancel()
        withContext(Dispatchers.IO) {
            clearConnectionAndStopService()
            suspendCancellableCoroutine<Unit> { continuation ->
                manager.removeGroup(
                    channel,
                    actionListener(
                        "Group removed successfully.",
                        "Failed to remove group."
                    ) { continuation.resume(Unit) })
            }
        }
    }

    override fun updateThisDevice(device: WifiP2pDevice) {
        thisDevice = device.toPeer()
    }

    override fun updatePeersList(devices: Collection<WifiP2pDevice>) {
        coroutineScope.launch(Dispatchers.IO) {
            val currentDeviceAddress = thisDevice?.deviceAddress
            val peers =
                devices.map { it.toPeer() }.filter { it.deviceAddress != currentDeviceAddress }
            withContext(Dispatchers.Main) { _discoveredPeers.value = peers }
        }
    }

    private suspend fun clearConnectionAndStopService() {
        dataTransferService?.stop()
        dataTransferService = null
        otherPeerId = null
        chatSocketManager.close()
        withContext(Dispatchers.Main) {
            _connectionState.value = ConnectionState.Disconnected
            _chatSessionState.value = null
        }
    }

    private fun onDataReceived(rawData: String) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val packet = Json.Default.decodeFromString<P2pPacket>(rawData)
                when(packet) {
                    is P2pPacket.Handshake -> {
                        Log.d(_TAG, "Received handshake packet, PeerID: ${packet.peerId}, userName: ${packet.userName}")

                        otherPeerId = packet.peerId
                        withContext(Dispatchers.Main) {
                            _chatSessionState.update { state ->
                                state?.copy(
                                    otherPeerId = packet.peerId,
                                    otherPeerName = packet.userName
                                )
                            }
                        }
                    }

                    is P2pPacket.ProfileImage -> {
                        Log.d(_TAG, "Received profile image from: ${packet.peerId}")
                        withContext(Dispatchers.Main) {
                            _chatSessionState.update { state ->
                                state?.copy(otherPeerImageBase64 = packet.imageBase64)
                            }
                        }
                    }

                    is P2pPacket.Chat -> {
                        val message = packet.message
                        Log.d(_TAG, "Chat message received from: ${message.senderId}")
                        withContext(Dispatchers.Main) {
                            _chatSessionState.update { state ->
                                state?.copy(messages = state.messages + message)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(_TAG, "Failed to parse message: $rawData due to $e")
            }
        }
    }

    override fun sendMessage(text: String) {
        val currentSession = _chatSessionState.value
        if (currentSession == null) {
            Log.e(_TAG, "Cannot send message, no active session.")
            return
        }

        val senderId = currentSession.thisPeerId
        Log.d(_TAG, "Sending message from $senderId to ${currentSession.otherPeerId}")
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val message = Message(
                    id = UUID.randomUUID().toString(),
                    text = text,
                    senderId = senderId
                )

                val localMessage = message.copy().apply { isSentByMe = true }
                withContext(Dispatchers.Main) {
                    _chatSessionState.update { state ->
                        // Add the 'localMessage' to the list
                        state?.copy(messages = state.messages + localMessage)
                    }
                }

                val packet = P2pPacket.Chat(message)

                dataTransferService?.send(Json.Default.encodeToString<P2pPacket>(packet))
            } catch (e: Exception) {
                Log.e(_TAG, "Failed to send message: ${e.message}", e)
            }
        }
    }

    // Helper to compress and encode image
    private fun encodeProfileImage(uriString: String?): String? {
        if (uriString == null) return null
        return try {
            val uri = uriString.toUri()
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            
            // Resize to max 200x200
            val scaledBitmap = bitmap.scale(200, 200)
            
            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(_TAG, "Error encoding image: ${e.message}")
            null
        }
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    override fun handleConnectionChange() {
        connectionJob?.cancel()
        connectionJob = coroutineScope.launch(Dispatchers.IO) {
            val info = requestConnectionInfo()
            if (info?.groupFormed == true && info.groupOwnerAddress != null) {
                val goIpAddress = info.groupOwnerAddress.hostAddress
                if (goIpAddress.isNullOrEmpty()) {
                    Log.e(_TAG, "Group Owner IP is null or empty, cannot proceed.")
                    clearConnectionAndStopService()
                    return@launch
                }

                val group = requestGroupInfo()
                if (group == null || thisDevice == null) {
                    Log.w(_TAG, "Group info or thisDevice is null. Resetting.")
                    clearConnectionAndStopService()
                    return@launch
                }

                Log.d(_TAG, "Group formed!\nSSID: ${group.networkName}\nPassphrase:${group.passphrase}")

                val isGroupOwner = group.isGroupOwner
                val otherPeerDevice =
                    if (isGroupOwner) group.clientList.firstOrNull() else group.owner
                otherDevice = otherPeerDevice?.toPeer()
                if (otherPeerDevice == null) {
                    Log.w(_TAG, "Could not determine the other peer. Resetting.")
                    clearConnectionAndStopService()
                    return@launch
                }

                // SAVE PEER TO DB
                connectedPeerDao.insertPeer(
                    ConnectedPeer(
                        deviceAddress = otherPeerDevice.deviceAddress,
                        deviceName = otherPeerDevice.deviceName ?: "Unknown",
                        lastConnected = System.currentTimeMillis()
                    )
                )

                val thisPeerName = thisDevice!!.deviceName
                val otherPeerName = otherPeerDevice.deviceName
                otherPeerId = null

                val currentProfile = userProfileRepository.userProfile.first()
                val currentUserName = currentProfile?.username ?: "Unknown"
                val currentImageUri = currentProfile?.profileImageUri

                val handshakePacket = P2pPacket.Handshake(thisPeerId, thisPeerName, currentUserName)
                val handshakePacketJson = Json.Default.encodeToString<P2pPacket>(handshakePacket)

                dataTransferService?.stop()
                dataTransferService = null
                dataTransferService = P2pDataTransportService(
                    coroutineScope,
                    isGroupOwner = isGroupOwner,
                    groupOwnerAddress = goIpAddress,
                    onDataReceived = ::onDataReceived,
                    chatSocketManager = chatSocketManager,
                    handshakePacketJson = handshakePacketJson,
                    onConnectionFailed = {
                        Log.e(_TAG, "P2P Transport Service failed to connect. Disconnecting.")
                        // We must disconnect fully
                        coroutineScope.launch {
                            disconnect()
                        }
                    }
                ).apply {
                    delay(1000)
                    start()
                    
                    // Send Profile Image if available, right after start
                    // We delay slightly more to ensure handshake is sent first (Handshake is sent by start())
                    delay(500) 
                    val encodedImage = encodeProfileImage(currentImageUri)
                    if (encodedImage != null) {
                        Log.d(_TAG, "Sending profile image packet...")
                        val imagePacket = P2pPacket.ProfileImage(thisPeerId, encodedImage)
                        send(Json.Default.encodeToString<P2pPacket>(imagePacket))
                    }
                }

                withContext(Dispatchers.Main) {
                    _chatSessionState.value = ChatSessionState(
                        thisPeerId = thisPeerId,
                        thisPeerName = thisPeerName,
                        otherPeerId = null,
                        otherPeerName = otherPeerName,
                        messages = emptyList(),
                        connectionStatus = ConnectionStatus.CONNECTED
                    )
                    _connectionState.value = ConnectionState.Connected(otherPeerDevice.toPeer())
                }
                Log.d(_TAG, "Session and services are ready. This device is GO: $isGroupOwner.")
            } else {
                Log.d(_TAG, "Connection lost or failed to form. Resetting state.")
                clearConnectionAndStopService()
            }
        }
    }

    override fun stopChatSession() {
        coroutineScope.launch { disconnect() }
    }

    suspend fun onDestroy() {
        context.unregisterReceiver(receiver)
        disconnect()
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    private suspend fun requestConnectionInfo(): WifiP2pInfo? =
        suspendCancellableCoroutine { continuation ->
            manager.requestConnectionInfo(channel) { info -> continuation.resume(info) }
        }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    private suspend fun requestGroupInfo(): WifiP2pGroup? =
        suspendCancellableCoroutine { continuation ->
            manager.requestGroupInfo(channel) { group -> continuation.resume(group) }
        }

    private fun actionListener(
        successMessage: String,
        errorMessage: String,
        onSuccess: (() -> Unit)? = null
    ) = object : WifiP2pManager.ActionListener {
        override fun onSuccess() {
            Log.d(_TAG, successMessage); onSuccess?.invoke()
        }

        override fun onFailure(reason: Int) {
            Log.e(_TAG, "$errorMessage Reason: $reason")
        }
    }
}

private fun WifiP2pDevice.toPeer(): Peer {
    return Peer(
        deviceName = this.deviceName ?: "Unknown Device",
        deviceAddress = this.deviceAddress,
        isGroupOwner = this.isGroupOwner
    )
}

private fun Peer.toWifiP2pDevice(): WifiP2pDevice {
    return WifiP2pDevice().apply {
        deviceAddress = this@toWifiP2pDevice.deviceAddress; deviceName =
        this@toWifiP2pDevice.deviceName
    }
}