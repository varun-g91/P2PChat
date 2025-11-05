package com.example.p2pchat.di

import com.example.p2pchat.data.WifiP2pRepository
import com.example.p2pchat.domain.interfaces.P2pRepository
import com.example.p2pchat.domain.managers.ChatSocketManager
import com.example.p2pchat.presentation.viewmodels.ChatViewModel
import com.example.p2pchat.presentation.viewmodels.PeerDiscoveryViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidApplication
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<P2pRepository> {
        WifiP2pRepository(androidApplication(), CoroutineScope(SupervisorJob() + Dispatchers.IO), get())
    }
    single {
        ChatSocketManager()
    }
    viewModel { PeerDiscoveryViewModel(get()) }
    viewModel { ChatViewModel(get()) }
}