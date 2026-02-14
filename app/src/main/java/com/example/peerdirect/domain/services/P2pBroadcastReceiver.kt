package com.example.peerdirect.domain.services

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.peerdirect.domain.interfaces.P2pRepository

class P2pBroadcastReceiver(
    private val manager: WifiP2pManager,
    private val channel: WifiP2pManager.Channel,
    private val connectivityManager: P2pRepository
) : BroadcastReceiver() {

    private val TAG = "P2pBroadcastReceiver"

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {

            WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                Log.d(TAG, "Wi-Fi P2P state changed: ${if (state == WifiP2pManager.WIFI_P2P_STATE_ENABLED) "ENABLED" else "DISABLED"}")
            }

            WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                manager.requestPeers(channel) { devices ->
                    val list = devices?.deviceList ?: emptyList()
                    Log.d(TAG, "New list of peers: $list")
                    connectivityManager.updatePeersList(list)
                }
            }

            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                Log.d(TAG, "Connection state changed")
                connectivityManager.handleConnectionChange()
            }

            WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                val device: WifiP2pDevice? =
                    intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                if (device != null) {
                    Log.d(TAG, "This device changed: ${device.deviceName}, status=${device.status}")
                    connectivityManager.updateThisDevice(device)
                } else {
                    Log.w(TAG, "WIFI_P2P_THIS_DEVICE_CHANGED_ACTION received but device is null")
                }
            }
        }
    }
}
