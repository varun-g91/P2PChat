package com.example.peerdirect.presentation.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToPeerDiscovery: () -> Unit,
    onNavigateToPacketTracing: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("P2PChat") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                ),
                actions = {
                    IconButton(onClick = onNavigateToPeerDiscovery) {
                        Icon(Icons.Filled.Add, contentDescription = "Discover Peers")
                    }
                    IconButton(onClick = onNavigateToPacketTracing) {
                        Icon(Icons.Filled.Info, contentDescription = "Packet Tracing")
                    }
                }
            )
        }
    ) { innerPadding ->
        // Content of the home screen can be placed here
        Text(modifier = Modifier.padding(innerPadding), text = "Welcome to AwareChat!")
    }
}
