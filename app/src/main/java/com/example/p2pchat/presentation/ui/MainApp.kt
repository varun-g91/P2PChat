package com.example.p2pchat.presentation.ui

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.p2pchat.domain.interfaces.P2pRepository
import com.example.p2pchat.presentation.viewmodels.ChatViewModel
import com.example.p2pchat.presentation.viewmodels.PeerDiscoveryViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

sealed class Screen(val route: String) {
    object PeerDiscovery : Screen("peer_discovery")
    object Chat : Screen("chat")
}

@RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
@Composable
fun MainApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val p2pRepository: P2pRepository = koinInject()

    LaunchedEffect(Unit) {
        try {
            p2pRepository.initialize()
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    val chatSessionState by p2pRepository.chatSessionState.collectAsState()

    // Determine the start destination based on the initial state
    val startDestination = if (chatSessionState != null) Screen.Chat.route else Screen.PeerDiscovery.route

    // This effect will navigate based on the connection state
    LaunchedEffect(chatSessionState, navController) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (chatSessionState != null && currentRoute != Screen.Chat.route) {
            navController.navigate(Screen.Chat.route) {
                popUpTo(Screen.PeerDiscovery.route) { inclusive = true }
            }
        } else if (chatSessionState == null && currentRoute != Screen.PeerDiscovery.route) {
            navController.navigate(Screen.PeerDiscovery.route) {
                popUpTo(Screen.Chat.route) { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.PeerDiscovery.route) {
            val viewModel: PeerDiscoveryViewModel = koinViewModel()
            PeerDiscoveryScreen(
                viewModel = viewModel,
            )
        }
        composable(Screen.Chat.route) {
            val viewModel: ChatViewModel = koinViewModel()
            val sessionState by viewModel.chatSessionState.collectAsState()

            if (sessionState != null) {
                ChatScreen(
                    viewModel = viewModel,
                )
            } else  {
                // This Box will be shown briefly while the LaunchedEffect navigates away
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
