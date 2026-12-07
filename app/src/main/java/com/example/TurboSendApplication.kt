package com.example

import android.app.Application
import com.example.core.data.LocalItemRepository
import com.example.core.data.TransferCoordinator
import com.example.core.database.HistoryRepository
import com.example.core.database.TurboSendDatabase
import com.example.core.datastore.SettingsRepository
import com.example.core.network.NsdDiscoveryManager
import com.example.core.network.RustTransferBridge
import com.example.core.network.WebShareServer
import com.example.service.TransferService

class TurboSendApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var localItemRepository: LocalItemRepository
        private set
    lateinit var discoveryManager: NsdDiscoveryManager
        private set
    lateinit var webShareServer: WebShareServer
        private set
    lateinit var coordinator: TransferCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        RustTransferBridge.ensureLoaded()
        TransferService.ensureChannels(this)
        val db = TurboSendDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        historyRepository = HistoryRepository(db.transferDao())
        localItemRepository = LocalItemRepository(this)
        discoveryManager = NsdDiscoveryManager(this)
        webShareServer = WebShareServer(this)
        coordinator = TransferCoordinator(
            context = this,
            settingsRepository = settingsRepository,
            historyRepository = historyRepository,
            localItemRepository = localItemRepository,
            discoveryManager = discoveryManager,
            webShareServer = webShareServer
        )
    }
}
