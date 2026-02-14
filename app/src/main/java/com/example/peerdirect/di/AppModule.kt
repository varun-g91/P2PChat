package com.example.peerdirect.di

import androidx.room.Room
import com.example.peerdirect.data.local.UserDatabase
import com.example.peerdirect.data.remote.P2pRepositoryImpl
import com.example.peerdirect.domain.interfaces.P2pRepository
import com.example.peerdirect.domain.managers.ChatSocketManager
import com.example.peerdirect.domain.repository.UserProfileRepository
import com.example.peerdirect.presentation.viewmodels.ChatViewModel
import com.example.peerdirect.presentation.viewmodels.OnboardingViewModel
import com.example.peerdirect.presentation.viewmodels.PeerDiscoveryViewModel
import com.example.peerdirect.presentation.viewmodels.UserProfileViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * 1. Database & User Profile Module
 */
val databaseModule = module {
    // Room Database setup
    single {
        Room.databaseBuilder(
            androidApplication(),
            UserDatabase::class.java,
            "aware_chat_db"
        )
        .fallbackToDestructiveMigration() // Handle version changes gracefully for dev
        .build()
    }

    // DAOs
    single { get<UserDatabase>().userDao() }
    single { get<UserDatabase>().connectedPeerDao() }

    // UserProfileRepository depends on the DAO
    single { UserProfileRepository(get()) }
}

/**
 * 2. Core Module (P2P and Chat Management)
 * This replaces your original 'appModule' and fixes the dependency chain.
 */
val coreModule = module {
    // CoroutineScope for P2P operations
    single { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    // Chat Socket Manager
    single { ChatSocketManager() }

    // WifiP2pRepository needs Application, Scope, ChatSocketManager, UserProfileRepository AND ConnectedPeerDao
    single {
        P2pRepositoryImpl(
            androidApplication(),
            get(), // CoroutineScope
            get(), // ChatSocketManager
            get(), // UserProfileRepository
            get()  // ConnectedPeerDao
        )
    } bind P2pRepository::class
}

/**
 * 3. ViewModel Module
 */
val viewModelModule = module {
    viewModelOf(::PeerDiscoveryViewModel)
    viewModelOf(::ChatViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::UserProfileViewModel)
}

/**
 * Main Koin Module List.
 * This list MUST be loaded in your Application class (e.g., KoinApplication.modules(appModules)).
 */
val appModules = listOf(databaseModule, coreModule, viewModelModule)
