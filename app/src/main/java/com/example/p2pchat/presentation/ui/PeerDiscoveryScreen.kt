package com.example.p2pchat.presentation.ui

import android.Manifest
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.p2pchat.domain.model.DiscoveryState
import com.example.p2pchat.domain.model.Peer
import com.example.p2pchat.presentation.viewmodels.PeerDiscoveryViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
@RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
fun PeerDiscoveryScreen(
    modifier: Modifier = Modifier,
    viewModel: PeerDiscoveryViewModel = koinViewModel(),
) {
    val coroutineScope = rememberCoroutineScope()
    val _label = "PeerDiscoveryScreen"

    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val discoveredPeers by viewModel.discoveredPeers.collectAsState()



    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Peer Discovery") },
                navigationIcon = {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                viewModel.disconnect()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Disconnect")
                    }
                }
            )
        },
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            // Use SpaceBetween to keep the button at the bottom
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Section: Radiating Animation and Status
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (isDiscovering) {
                    Log.d(_label, "isDiscovering: $isDiscovering")
                    RadiatingAnimation()
                }

                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Aware Chat Network",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(32.dp))

                    // Clean List View
                    if (discoveredPeers.isEmpty()) {
                        Text(
                            text = if (isDiscovering) "Scanning for devices..." else "No peers found yet. Start scanning!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    } else {
                        // Display the clean list of peers
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(0.95f)
                        ) {
                            Text(
                                text = "Available Peers (${discoveredPeers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            HorizontalDivider(
                                Modifier,
                                DividerDefaults.Thickness,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                            discoveredPeers.forEach { peer ->
                                PeerListItem(
                                    peer = peer,
                                    onSelect = {
                                        Log.d(_label, "Peer selected: $peer")
                                        viewModel.connectToPeer(peer)
                                    }
                                )
                                // Subtle divider between items
                                HorizontalDivider(
                                    Modifier,
                                    DividerDefaults.Thickness,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Section: Toggle Scan Button
            Button(
                colors = ButtonDefaults.buttonColors(
                    // Change color to error/alert style when scanning is active
                    containerColor = if (isDiscovering) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                onClick = {
                    if (isDiscovering) {
                        viewModel.stopDiscovery()
                    } else {
                        viewModel.startDiscovery()
                    }
                },
                modifier = modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
                    .height(56.dp)
            ) {
                Text(
                    text = if (isDiscovering) "Stop Scanning" else "Discover Peers",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}