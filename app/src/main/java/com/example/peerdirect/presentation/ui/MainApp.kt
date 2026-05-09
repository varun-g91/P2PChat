package com.example.peerdirect.presentation.ui

import android.Manifest
import android.annotation.SuppressLint
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.peerdirect.domain.interfaces.P2pRepository
import com.example.peerdirect.domain.repository.UserProfileRepository
import com.example.peerdirect.presentation.viewmodels.ChatViewModel
import com.example.peerdirect.presentation.viewmodels.OnboardingViewModel
import com.example.peerdirect.presentation.viewmodels.PeerDiscoveryViewModel
import com.example.peerdirect.presentation.viewmodels.UserProfileViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

// 1. Add Onboarding to your Screen sealed class
sealed class Screen(val route: String) {
    object Profile : Screen("profile")
    object Onboarding : Screen("onboarding")
    object PeerDiscovery : Screen("peer_discovery")
    object Chat : Screen("chat")
    object PacketTracing : Screen("packet_tracing") // New Route
}

@SuppressLint("ComposableDestinationInComposeScope")
@RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.NEARBY_WIFI_DEVICES])
@Composable
fun MainApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    // 2. Inject both repositories
    val p2pRepository: P2pRepository = koinInject()
    val userProfileRepository: UserProfileRepository = koinInject()

    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            p2pRepository.initialize()
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
        
        // Check if user exists to determine start destination
        if (userProfileRepository.userExists()) {
            startDestination = Screen.PeerDiscovery.route
        } else {
            startDestination = Screen.Onboarding.route
        }
    }

    val chatSessionState by p2pRepository.chatSessionState.collectAsState()

    // Track previous connection state to detect NEW connections
    var wasConnected by remember { mutableStateOf(false) }

    // This effect handles P2P connection state changes (auto-navigation to Chat)
    LaunchedEffect(chatSessionState, navController) {
        val isConnected = chatSessionState != null
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        
        // 1. Auto-navigate TO Chat only on NEW connection
        if (isConnected && !wasConnected) {
            if (currentRoute != Screen.Chat.route) {
                navController.navigate(Screen.Chat.route) {
                    popUpTo(Screen.PeerDiscovery.route)
                }
            }
        } 
        // 2. Auto-navigate FROM Chat if disconnected
        else if (!isConnected && wasConnected) {
             if (currentRoute == Screen.Chat.route) {
                 // If we are in Chat and get disconnected, go back to Discovery
                 navController.popBackStack(Screen.PeerDiscovery.route, false)
             }
        }
        
        // Update history
        wasConnected = isConnected
    }

    // 4. Show a loading spinner while we wait for the Database to read the profile
    if (startDestination == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        // 5. Setup the NavHost with the dynamic startDestination
        NavHost(navController = navController, startDestination = startDestination!!) {

            composable(Screen.Onboarding.route) {
                val viewModel: OnboardingViewModel = koinViewModel()
                // We already checked userExists in the LaunchedEffect, but the VM might want to re-verify or handle state
                OnboardingScreen(
                    viewModel = viewModel,
                    onOnboardingComplete = {
                        // When user clicks "Save", go to PeerDiscovery
                        navController.navigate(Screen.PeerDiscovery.route) {
                            // Clear Onboarding from backstack so back button doesn't return to it
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.PeerDiscovery.route) {
                val viewModel: PeerDiscoveryViewModel = koinViewModel()
                
                // Handle re-entry to chat for already connected peers
                LaunchedEffect(Unit) {
                    viewModel.navigationEvent.collect {
                        navController.navigate(Screen.Chat.route)
                    }
                }

                PeerDiscoveryScreen(
                    viewModel = viewModel,
                    onProfileSelected = {
                        navController.navigate(Screen.Profile.route)
                    },
                    onNavigateToPacketTracing = {
                        navController.navigate(Screen.PacketTracing.route)
                    }
                )
            }

            composable(Screen.Chat.route) {
                val viewModel: ChatViewModel = koinViewModel()
                val sessionState by viewModel.chatSessionState.collectAsState()

                if (sessionState != null) {
                    // CHANGED: Simply pop back stack instead of disconnecting
                    ChatScreen(
                        viewModel = viewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            composable(Screen.Profile.route) {
                val viewModel: UserProfileViewModel = koinViewModel()
                ProfileScreen(viewModel = viewModel)
            }

            composable(Screen.PacketTracing.route) {
                PacketTracingScreen(onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}