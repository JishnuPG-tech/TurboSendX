package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.PeerOfferStatus
import com.example.core.datastore.UserSettings
import com.example.core.domain.ActiveTransferState
import com.example.core.domain.HistoryRecord
import com.example.core.domain.IncomingOffer
import com.example.core.domain.ItemKind
import com.example.core.domain.Peer
import com.example.core.domain.SharedItem
import com.example.core.network.WebShareState
import com.example.core.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PickTab {
    Files,
    Media,
    Apps,
    Folders
}

enum class HistoryFilter {
    All,
    Sent,
    Received
}

@Immutable
data class PickUiState(
    val activeTab: PickTab = PickTab.Files,
    val fileItems: List<SharedItem> = emptyList(),
    val mediaItems: List<SharedItem> = emptyList(),
    val appItems: List<SharedItem> = emptyList(),
    val folderItems: List<SharedItem> = emptyList(),
    val selectedUris: Set<String> = emptySet(),
    val isLoadingApps: Boolean = false,
    val forWebShare: Boolean = false
) {
    val currentTabItems: List<SharedItem>
        get() = when (activeTab) {
            PickTab.Files -> fileItems
            PickTab.Media -> mediaItems
            PickTab.Apps -> appItems
            PickTab.Folders -> folderItems
        }

    val allKnownItemsByUri: Map<String, SharedItem>
        get() {
            val map = LinkedHashMap<String, SharedItem>()
            fileItems.forEach { map[it.uri] = it }
            mediaItems.forEach { map[it.uri] = it }
            appItems.forEach { map[it.uri] = it }
            folderItems.forEach { map[it.uri] = it }
            return map
        }

    val selectedItems: List<SharedItem>
        get() {
            val lookup = allKnownItemsByUri
            return selectedUris.mapNotNull { lookup[it] }
        }
}

class TurboSendViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TurboSendApplication
    private val settingsRepo = app.settingsRepository
    private val historyRepo = app.historyRepository
    private val itemRepo = app.localItemRepository
    private val coordinator = app.coordinator

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val peers: StateFlow<List<Peer>> = app.discoveryManager.peers
    val isWifiAvailable: StateFlow<Boolean> = app.discoveryManager.isWifiAvailable
    val discoveryTimedOut: StateFlow<Boolean> = app.discoveryManager.timedOutEmpty

    val incomingOffer: StateFlow<IncomingOffer?> = coordinator.incomingOffer
    val activeTransfer: StateFlow<ActiveTransferState?> = coordinator.activeTransfer
    val completedSummary: StateFlow<ActiveTransferState?> = coordinator.completedSummary
    val peerOfferStatus: StateFlow<Map<String, PeerOfferStatus>> = coordinator.peerOfferStatus
    val directPeer: StateFlow<Peer?> = coordinator.directPeer
    val webShareState: StateFlow<WebShareState> = app.webShareServer.state

    val historyRecords: StateFlow<List<HistoryRecord>> = historyRepo.records
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _targetPeer = MutableStateFlow<Peer?>(null)
    val targetPeer: StateFlow<Peer?> = _targetPeer.asStateFlow()

    private val _pickState = MutableStateFlow(PickUiState())
    val pickState: StateFlow<PickUiState> = _pickState.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.All)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    val isWifiOn = MutableStateFlow(true)
    val isLocationOn = MutableStateFlow(true)
    val isHotspotOn = MutableStateFlow(false)
    val wifiDirectQrPayload: StateFlow<String?> = coordinator.wifiDirectQrPayload

    // Track user-picked URIs from system document & photo pickers for current session
    private val sessionAddedFiles = MutableStateFlow<List<SharedItem>>(emptyList())
    private val sessionAddedMedia = MutableStateFlow<List<SharedItem>>(emptyList())

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                if (!_settingsLoaded.value) _settingsLoaded.value = true
                refreshFolderBackedItems(s.grantedFolderUris)
            }
        }
        viewModelScope.launch {
            combine(sessionAddedFiles, sessionAddedMedia) { files, media -> files to media }
                .collect { (files, media) ->
                    _pickState.update { state ->
                        val mergedFiles = (files + state.fileItems).distinctBy { it.uri }
                        val mergedMedia = (media + state.mediaItems).distinctBy { it.uri }
                        state.copy(fileItems = mergedFiles, mediaItems = mergedMedia)
                    }
                }
        }
    }

    private fun refreshFolderBackedItems(folderUris: Set<String>) {
        viewModelScope.launch {
            val folderFiles = itemRepo.loadFilesFromGrantedFolders(folderUris)
            val folders = itemRepo.loadGrantedFolders(folderUris)
            val mediaFromFolders = folderFiles.filter {
                it.kind == ItemKind.Image || it.kind == ItemKind.Video
            }
            val docsFromFolders = folderFiles.filter {
                it.kind != ItemKind.Image && it.kind != ItemKind.Video
            }
            _pickState.update { state ->
                state.copy(
                    fileItems = (sessionAddedFiles.value + docsFromFolders + folderFiles).distinctBy { it.uri },
                    mediaItems = (sessionAddedMedia.value + mediaFromFolders).distinctBy { it.uri },
                    folderItems = folders
                )
            }
        }
    }

    fun loadAppsIfNeeded() {
        if (_pickState.value.appItems.isNotEmpty() || _pickState.value.isLoadingApps) return
        viewModelScope.launch {
            _pickState.update { it.copy(isLoadingApps = true) }
            val apps = itemRepo.loadInstalledApps()
            _pickState.update { it.copy(appItems = apps, isLoadingApps = false) }
        }
    }

    fun updateDeviceName(name: String) {
        viewModelScope.launch {
            settingsRepo.setName(name)
            coordinator.refreshAdvertisement()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setTransferMode(mode: com.example.core.datastore.TransferMode) {
        viewModelScope.launch { settingsRepo.setTransferMode(mode) }
    }

    fun setFastLink(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFastLink(enabled)
            coordinator.refreshAdvertisement()
        }
    }

    fun setAskBeforeAccept(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAskBeforeAccept(enabled) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboarded(true) }
    }

    fun onSaveFolderSelected(uri: Uri) {
        takePersistableUriPermission(uri)
        val label = itemRepo.readableFolderLabel(uri)
        viewModelScope.launch {
            settingsRepo.setSaveFolder(uri.toString(), label)
        }
    }

    fun onGrantedFolderAdded(uri: Uri) {
        takePersistableUriPermission(uri)
        viewModelScope.launch {
            settingsRepo.addGrantedFolder(uri.toString())
        }
    }

    fun onSystemFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = uris.mapNotNull { itemRepo.resolveContentUri(it) }
            if (resolved.isEmpty()) return@launch
            sessionAddedFiles.update { (resolved + it).distinctBy { item -> item.uri } }
            _pickState.update { state ->
                state.copy(selectedUris = state.selectedUris + resolved.map { it.uri })
            }
        }
    }

    fun onSystemMediaPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = uris.mapNotNull { itemRepo.resolveContentUri(it) }
            if (resolved.isEmpty()) return@launch
            sessionAddedMedia.update { (resolved + it).distinctBy { item -> item.uri } }
            _pickState.update { state ->
                state.copy(selectedUris = state.selectedUris + resolved.map { it.uri })
            }
        }
    }

    fun handleIncomingShareIntent(uris: List<Uri>, onReadyForScan: () -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = uris.mapNotNull { itemRepo.resolveContentUri(it) }
            if (resolved.isEmpty()) return@launch
            _targetPeer.value = null
            sessionAddedFiles.update { (resolved + it).distinctBy { item -> item.uri } }
            _pickState.update { state ->
                state.copy(
                    fileItems = (resolved + state.fileItems).distinctBy { it.uri },
                    selectedUris = resolved.map { it.uri }.toSet(),
                    forWebShare = false
                )
            }
            onReadyForScan()
        }
    }

    fun startFreshSendFlow() {
        _targetPeer.value = null
        coordinator.clearPeerOfferStatuses()
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = false, activeTab = PickTab.Files) }
    }

    fun startFreshWebSharePickFlow() {
        _targetPeer.value = null
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = true, activeTab = PickTab.Files) }
    }

    fun startFreshReceiveFlow() {
        _targetPeer.value = null
        coordinator.clearPeerOfferStatuses()
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = false) }
    }

    fun selectTargetPeer(peer: Peer) {
        _targetPeer.value = peer
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = false) }
    }

    fun disconnectTargetPeer() {
        _targetPeer.value = null
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = false) }
    }

    fun selectPickTab(tab: PickTab) {
        _pickState.update { it.copy(activeTab = tab) }
        if (tab == PickTab.Apps) loadAppsIfNeeded()
    }

    fun toggleSelectItem(uri: String) {
        _pickState.update { state ->
            val next = if (uri in state.selectedUris) {
                state.selectedUris - uri
            } else {
                state.selectedUris + uri
            }
            state.copy(selectedUris = next)
        }
    }

    fun sendToPeer(peer: Peer, onTransferStarted: (String) -> Unit) {
        val selected = _pickState.value.selectedItems
        if (selected.isEmpty()) return
        _targetPeer.value = peer
        coordinator.sendFilesToPeer(peer, selected) { sessionId ->
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                onTransferStarted(sessionId)
            }
        }
    }

    fun sendToPeers(peers: List<Peer>, onTransferStarted: (String) -> Unit) {
        val selected = _pickState.value.selectedItems
        if (selected.isEmpty() || peers.isEmpty()) return
        _targetPeer.value = peers.first()
        coordinator.sendFilesToPeers(peers, selected) { sessionId ->
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                onTransferStarted(sessionId)
            }
        }
    }

    fun updateSendingAdvertisement(isSending: Boolean) {
        coordinator.setSendingState(
            isSending = isSending && _pickState.value.selectedItems.isNotEmpty(),
            fileCount = _pickState.value.selectedItems.size
        )
    }

    fun connectToSender(peer: Peer, onConnected: () -> Unit = {}) {
        val ip = peer.primaryAddress ?: return
        coordinator.sendHelloToSender(
            targetIp = ip,
            targetPort = peer.port,
            fingerprint = peer.fingerprint,
            token = "",
            onSuccess = onConnected
        )
    }

    fun startWebShareWithSelected() {
        viewModelScope.launch {
            val expanded = itemRepo.expandSelection(_pickState.value.selectedItems)
            app.webShareServer.start(expanded)
        }
    }

    fun approveBrowserClient(clientId: String) {
        app.webShareServer.approveClient(clientId)
    }

    fun stopWebShare() {
        app.webShareServer.stop()
        _pickState.update { it.copy(forWebShare = false) }
    }

    fun startDiscovery() {
        coordinator.startDiscoverySession()
    }

    fun stopDiscovery() {
        coordinator.stopDiscoverySession()
    }

    fun refreshWifi() {
        app.discoveryManager.refreshWifiState()
        refreshSystemConnectivityState()
    }

    fun refreshSystemConnectivityState() {
        val context = app.applicationContext
        isWifiOn.value = com.example.core.network.NetworkUtils.isWifiEnabled(context)
        isLocationOn.value = com.example.core.network.NetworkUtils.isLocationEnabled(context)
        isHotspotOn.value = com.example.core.network.NetworkUtils.isHotspotActive(context)
    }

    fun connectViaQrPayload(payloadJson: String, onConnected: (Peer) -> Unit) {
        val payload = com.example.core.network.WifiDirectQrPayload.fromJson(payloadJson) ?: return
        val afterWifi = {
            coordinator.sendHelloToSender(
                targetIp = payload.ip,
                targetPort = payload.port,
                fingerprint = payload.fp,
                token = payload.tok
            ) {
                val peer = Peer(
                    id = "p2p-${payload.name}",
                    name = payload.name,
                    type = com.example.core.domain.DeviceType.Phone,
                    addresses = listOf(payload.ip),
                    port = payload.port,
                    fingerprint = payload.fp,
                    fastLink = true
                )
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    _targetPeer.value = peer
                    onConnected(peer)
                }
            }
        }
        if (payload.ssid.isBlank()) {
            afterWifi()
        } else {
            coordinator.connectToWifiDirectGroup(payload.ssid, payload.pass) {
                afterWifi()
            }
        }
    }

    fun start5GhzWifiDirectGroup() {
        coordinator.start5GhzWifiDirectGroup()
    }

    fun stopWifiDirectGroup() {
        coordinator.stopWifiDirectGroup()
    }

    fun setReceiveVisible(visible: Boolean) {
        coordinator.setReceiveScreenVisible(visible)
    }

    fun acceptIncomingOffer(): String? = coordinator.acceptIncomingOffer()

    fun declineIncomingOffer() = coordinator.declineIncomingOffer()

    fun toggleTransferPause() = coordinator.togglePause()

    fun cancelTransfer() = coordinator.cancelActiveTransfer()

    fun finishDoneScreen() {
        _targetPeer.value = null
        _pickState.update { it.copy(selectedUris = emptySet(), forWebShare = false) }
        coordinator.clearActiveAndSummary()
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun deleteHistoryRecord(id: String) {
        viewModelScope.launch { historyRepo.removeRecord(id) }
    }

    private fun takePersistableUriPermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
