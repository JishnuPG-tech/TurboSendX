package com.example.core.data

import android.content.Context
import com.example.core.database.HistoryRepository
import com.example.core.database.TransferFileEntity
import com.example.core.datastore.SettingsRepository
import com.example.core.domain.ActiveTransferState
import com.example.core.domain.FileProgressUi
import com.example.core.domain.FileTransferStatus
import com.example.core.domain.Formatters
import com.example.core.domain.IncomingOffer
import com.example.core.domain.Peer
import com.example.core.domain.SharedItem
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import com.example.core.network.DirectLinkManager
import com.example.core.network.DirectLinkState
import com.example.core.network.NsdDiscoveryManager
import com.example.core.network.RustTransferBridge
import com.example.core.network.TlsIdentityManager
import com.example.core.network.TransferProtocolClient
import com.example.core.network.TransferProtocolServer
import com.example.core.network.WebShareServer
import com.example.core.network.ReceiveCallbacks
import com.example.service.TransferService
import com.example.core.domain.DeviceType
import com.example.core.network.QrConnectState
import com.example.core.network.WifiDirectQrPayload
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.ArrayDeque
import java.util.UUID

enum class PeerOfferStatus {
    Waiting,
    Declined
}

/**
 * Coordinates local discovery, offer/accept handshake, active transfer sessions (Send & Receive),
 * 2-second smoothed throughput sampling (300 ms ticks), Room history persistence, and foreground service.
 */
class TransferCoordinator(
    private val context: Context,
    val settingsRepository: SettingsRepository,
    val historyRepository: HistoryRepository,
    val localItemRepository: LocalItemRepository,
    val discoveryManager: NsdDiscoveryManager,
    val webShareServer: WebShareServer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val directLinkManager = DirectLinkManager(context)
    private val tlsManager = TlsIdentityManager(context)
    private val client = TransferProtocolClient(context, tlsManager)

    private val _incomingOffer = MutableStateFlow<IncomingOffer?>(null)
    val incomingOffer: StateFlow<IncomingOffer?> = _incomingOffer.asStateFlow()

    private val _activeTransfer = MutableStateFlow<ActiveTransferState?>(null)
    val activeTransfer: StateFlow<ActiveTransferState?> = _activeTransfer.asStateFlow()

    private val _completedSummary = MutableStateFlow<ActiveTransferState?>(null)
    val completedSummary: StateFlow<ActiveTransferState?> = _completedSummary.asStateFlow()

    private val _peerOfferStatus = MutableStateFlow<Map<String, PeerOfferStatus>>(emptyMap())
    val peerOfferStatus: StateFlow<Map<String, PeerOfferStatus>> = _peerOfferStatus.asStateFlow()

    private val _directPeer = MutableStateFlow<Peer?>(null)
    val directPeer: StateFlow<Peer?> = _directPeer.asStateFlow()

    val directLinkState: StateFlow<DirectLinkState> = directLinkManager.state

    val wifiDirectQrPayload: StateFlow<String?> = combine(
        directLinkManager.state,
        settingsRepository.settingsFlow
    ) { directState, settings ->
        if (settings.transferMode != com.example.core.datastore.TransferMode.WIFI_DIRECT_5GHZ) {
            return@combine null
        }
        val live = directState is DirectLinkState.Active5GhzGroup || directState is DirectLinkState.ActiveHotspot
        if (!live) return@combine null
        val port = server.boundPort.takeIf { it > 0 } ?: return@combine null
        directLinkManager.createQrPayload(settings.displayName, port, tlsManager.getFingerprint())
    }.stateIn(scope, SharingStarted.Eagerly, null)

    private val _qrConnectState = MutableStateFlow<QrConnectState>(QrConnectState.Idle)
    val qrConnectState: StateFlow<QrConnectState> = _qrConnectState.asStateFlow()
    private val qrBusy = AtomicBoolean(false)

    // Track whether the Receive screen is currently open (v1: incoming offers accepted while Receive is visible)
    @Volatile
    private var receiveScreenActive = false

    @Volatile
    private var latestSaveTreeUri: String? = null

    @Volatile
    private var latestAskBeforeAccept: Boolean = true

    @Volatile
    private var sendPaused = false

    @Volatile
    private var sendCancelled = false

    @Volatile private var activeReceiveSenderPeer: Peer? = null
    private val activeSendJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    @Volatile private var isSendingFlag: Boolean = false
    @Volatile private var sendingFileCount: Int = 0
    private var activeSendPeer: Peer? = null
    private var activeSendClient: OkHttpClient? = null
    private var activeSendToken: String? = null
    private var throughputTickerJob: Job? = null

    // 2-second rolling window samples of (timestampMs, totalBytesTransferred)
    private val speedSamples = ArrayDeque<Pair<Long, Long>>()

    private val server = TransferProtocolServer(
        context = context,
        tlsManager = tlsManager,
        callbacks = ReceiveCallbacks(
            onOfferReceived = { offer ->
                _incomingOffer.value = offer
            },
            onPeerHello = { peer ->
                _directPeer.value = peer
            },
            onDirectLinkOffered = { ssid, pass ->
                val js = directLinkManager.joinState.value
                val already = (js is com.example.core.network.GroupJoinState.Joined && js.ssid == ssid) ||
                    (js is com.example.core.network.GroupJoinState.Joining && js.ssid == ssid)
                if (!already) directLinkManager.joinGroup(ssid, pass) { }
            },
            onOfferExpired = { offerId ->
                if (_incomingOffer.value?.offerId == offerId) {
                    _incomingOffer.value = null
                }
            },
            onReceiveStarted = { sessionId, offer ->
                startReceiveSessionState(sessionId, offer)
            },
            onFileProgress = { sessionId, fileIndex, doneBytes, _ ->
                updateReceiveFileProgress(sessionId, fileIndex, doneBytes)
            },
            onFileCompleted = { sessionId, fileIndex, sha256, savedUri ->
                completeReceiveFile(sessionId, fileIndex, sha256, savedUri)
            },
            onFileFailed = { sessionId, fileIndex ->
                markFileFailed(sessionId, fileIndex)
            },
            onRemoteControl = { sessionId, action ->
                handleRemoteControl(sessionId, action)
            },
            getSaveTreeUri = { latestSaveTreeUri },
            shouldAutoAccept = { receiveScreenActive && !latestAskBeforeAccept }
        )
    )

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { s ->
                latestSaveTreeUri = s.saveTreeUri
                latestAskBeforeAccept = s.askBeforeAccept
            }
        }
    }

    fun startDiscoverySession() {
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val deviceId = settingsRepository.ensureDeviceId()
            val port = server.start(TransferProtocolServer.DEFAULT_PORT)
            val fp = tlsManager.getFingerprint()
            discoveryManager.startDiscovery(
                selfId = deviceId,
                selfName = settings.displayName,
                port = port,
                fingerprint = fp,
                fastLink = settings.fastLink,
                isSending = isSendingFlag,
                sendingFileCount = sendingFileCount,
                isReceiving = receiveScreenActive
            )
        }
    }

    fun startSenderHosting() {
        scope.launch {
            server.start(TransferProtocolServer.DEFAULT_PORT)
            directLinkManager.startHosting()
        }
    }

    fun stopSenderHosting() {
        directLinkManager.stopHosting()
        _directPeer.value = null
    }

    fun onSenderScanScreenLeft() {
        if (_activeTransfer.value == null) stopSenderHosting()
    }

    fun consumeDirectPeer() {
        _directPeer.value = null
    }

    private fun releaseDirectLinks() {
        directLinkManager.stopHosting()
        directLinkManager.leaveGroup()
        qrBusy.set(false)
        _qrConnectState.value = QrConnectState.Idle
    }

    fun resetQrConnect() {
        qrBusy.set(false)
        _qrConnectState.value = QrConnectState.Idle
        directLinkManager.leaveGroup()
    }

    fun reportQrError(reason: String) {
        _qrConnectState.value = QrConnectState.Failed(reason)
    }

    fun connectViaQr(payload: WifiDirectQrPayload, onConnected: () -> Unit) {
        if (!qrBusy.compareAndSet(false, true)) return
        activeReceiveSenderPeer = Peer(
            id = "p2p-${payload.name}",
            name = payload.name,
            type = DeviceType.Phone,
            addresses = listOf(payload.ip),
            port = payload.port,
            fingerprint = payload.fp,
            fastLink = true
        )

        val sayHello: () -> Unit = {
            scope.launch {
                _qrConnectState.value = QrConnectState.SayingHello
                val settings = settingsRepository.settingsFlow.first()
                val deviceId = settingsRepository.ensureDeviceId()
                val selfPort = server.start(TransferProtocolServer.DEFAULT_PORT)
                val selfFp = tlsManager.getFingerprint()

                var ok = false
                var attempt = 0
                while (!ok && attempt < 12) {
                    ok = client.sendHello(
                        targetIp = payload.ip,
                        targetPort = payload.port,
                        targetFingerprint = payload.fp,
                        selfId = deviceId,
                        selfName = settings.displayName,
                        selfPort = selfPort,
                        selfFingerprint = selfFp,
                        token = payload.tok
                    )
                    attempt++
                    if (!ok) delay(800L)
                }
                if (ok) {
                    _qrConnectState.value = QrConnectState.WaitingForOffer(payload.name)
                    withContext(Dispatchers.Main) { onConnected() }
                } else {
                    _qrConnectState.value = QrConnectState.Failed(
                        "Joined Wi-Fi but couldn't reach ${payload.name} at ${payload.ip}:${payload.port}. " +
                            "Keep both phones close and try again."
                    )
                    qrBusy.set(false)
                }
            }
        }

        if (payload.ssid.isBlank()) {
            sayHello()
        } else {
            _qrConnectState.value = QrConnectState.JoiningWifi(payload.ssid)
            directLinkManager.joinGroup(payload.ssid, payload.pass) { result ->
                result.onSuccess { sayHello() }
                result.onFailure {
                    _qrConnectState.value = QrConnectState.Failed(it.message ?: "Couldn't join the sender's Wi-Fi")
                    qrBusy.set(false)
                }
            }
        }
    }

    fun sendHelloToSender(
        targetIp: String,
        targetPort: Int,
        fingerprint: String,
        token: String,
        onSuccess: () -> Unit
    ) {
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val deviceId = settingsRepository.ensureDeviceId()
            val selfPort = server.start(TransferProtocolServer.DEFAULT_PORT)
            val ok = client.sendHello(
                targetIp = targetIp,
                targetPort = targetPort,
                targetFingerprint = fingerprint,
                selfId = deviceId,
                selfName = settings.displayName,
                selfPort = selfPort,
                selfFingerprint = tlsManager.getFingerprint(),
                token = token
            )
            if (ok) {
                scope.launch(Dispatchers.Main) { onSuccess() }
            }
        }
    }

    fun stopDiscoverySession() {
        discoveryManager.stopDiscovery()
    }

    fun setSendingState(isSending: Boolean, fileCount: Int) {
        if (isSendingFlag == isSending && sendingFileCount == fileCount) return
        isSendingFlag = isSending
        sendingFileCount = fileCount
        refreshAdvertisement()
    }

    fun refreshAdvertisement() {
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val deviceId = settingsRepository.ensureDeviceId()
            val port = server.boundPort.takeIf { it > 0 } ?: return@launch
            discoveryManager.updateAdvertisement(
                selfId = deviceId,
                selfName = settings.displayName,
                port = port,
                fingerprint = tlsManager.getFingerprint(),
                fastLink = settings.fastLink,
                isSending = isSendingFlag,
                sendingFileCount = sendingFileCount,
                isReceiving = receiveScreenActive
            )
        }
    }

    fun getWifiDirectQrPayload(selfName: String): String? {
        val port = server.boundPort.takeIf { it > 0 } ?: TransferProtocolServer.DEFAULT_PORT
        val fp = tlsManager.getFingerprint()
        return directLinkManager.createQrPayload(selfName, port, fp)
    }



    fun setReceiveScreenVisible(visible: Boolean) {
        if (receiveScreenActive != visible) {
            receiveScreenActive = visible
            refreshAdvertisement()
        }
        if (visible) {
            scope.launch { server.start(TransferProtocolServer.DEFAULT_PORT) }
        }
    }

    fun clearPeerOfferStatuses() {
        _peerOfferStatus.value = emptyMap()
    }

    fun acceptIncomingOffer(): String? {
        val offer = _incomingOffer.value ?: return null
        _incomingOffer.value = null
        return server.acceptOffer(offer.offerId)
    }

    fun declineIncomingOffer() {
        val offer = _incomingOffer.value ?: return
        _incomingOffer.value = null
        server.declineOffer(offer.offerId)
    }

    /**
     * Initiates parallel offers to multiple peers and streams files concurrently.
     */
    fun sendFilesToPeers(
        peers: List<Peer>,
        rawSelection: List<SharedItem>,
        onSessionStarted: (String) -> Unit
    ) {
        activeSendJobs.values.forEach { it.cancel() }
        activeSendJobs.clear()
        peers.forEach { peer ->
            sendFilesToPeer(peer, rawSelection, onSessionStarted)
        }
    }

    /**
     * Initiates an offer to a peer, polls for acceptance, and streams files upon accept.
     * Calls [onSessionStarted] on the main/caller flow as soon as the peer accepts.
     */
    fun sendFilesToPeer(
        peer: Peer,
        rawSelection: List<SharedItem>,
        onSessionStarted: (String) -> Unit
    ) {
        activeSendJobs[peer.id]?.cancel()
        sendPaused = false
        sendCancelled = false
        _peerOfferStatus.update { it + (peer.id to PeerOfferStatus.Waiting) }

        activeSendJobs[peer.id] = scope.launch {
            val items = localItemRepository.expandSelection(rawSelection)
            if (items.isEmpty()) {
                _peerOfferStatus.update { it - peer.id }
                return@launch
            }
            val settings = settingsRepository.settingsFlow.first()
            val selfId = settingsRepository.ensureDeviceId()
            val selfPort = server.start(TransferProtocolServer.DEFAULT_PORT)
            val httpClient = client.buildClientForPeer(peer)

            val directState = if (settings.fastLink) directLinkManager.state.value else null
            val (directSsid, directPass) = when (directState) {
                is com.example.core.network.DirectLinkState.Active5GhzGroup -> directState.ssid to directState.passphrase
                is com.example.core.network.DirectLinkState.ActiveHotspot -> directState.ssid to directState.passphrase
                else -> null to null
            }

            val offerResp = client.sendOffer(
                client = httpClient,
                peer = peer,
                selfId = selfId,
                selfName = settings.displayName,
                selfPort = selfPort,
                items = items,
                directSsid = directSsid,
                directPass = directPass
            )
            if (offerResp == null) {
                _peerOfferStatus.update { it + (peer.id to PeerOfferStatus.Declined) }
                return@launch
            }

            var currentResp: com.example.core.network.OfferResponseDto = offerResp
            val deadline = System.currentTimeMillis() + TransferProtocolServer.OFFER_EXPIRY_MS
            while (currentResp.status == "pending" && System.currentTimeMillis() < deadline && isActive) {
                delay(500L)
                val polled = client.pollOffer(httpClient, peer, offerResp.offerId)
                if (polled != null) {
                    currentResp = polled
                }
            }

            if (currentResp.status != "accepted" || currentResp.sessionId == null || currentResp.token == null) {
                _peerOfferStatus.update { it + (peer.id to PeerOfferStatus.Declined) }
                return@launch
            }

            _peerOfferStatus.update { it - peer.id }
            val sessionId = currentResp.sessionId!!
            val token = currentResp.token!!
            activeSendPeer = peer
            activeSendClient = httpClient
            activeSendToken = token

            val startedAt = System.currentTimeMillis()
            val totalBytes = items.sumOf { it.bytes }
            val fileStates = items.mapIndexed { idx, item ->
                FileProgressUi(
                    index = idx,
                    name = item.name,
                    kind = item.kind,
                    totalBytes = item.bytes,
                    doneBytes = 0L,
                    status = FileTransferStatus.Queued,
                    uri = item.uri
                )
            }

            _activeTransfer.value = ActiveTransferState(
                sessionId = sessionId,
                direction = TransferDirection.Send,
                peerName = peer.name,
                status = TransferStatus.InProgress,
                sentBytes = 0L,
                totalBytes = totalBytes,
                bytesPerSec = 0L,
                etaSeconds = null,
                startedAtMillis = startedAt,
                files = fileStates
            )

            historyRepository.saveSession(
                id = sessionId,
                direction = TransferDirection.Send,
                peerName = peer.name,
                status = TransferStatus.InProgress,
                totalBytes = totalBytes,
                startedAt = startedAt,
                endedAt = null,
                files = items.mapIndexed { idx, item ->
                    TransferFileEntity(
                        transferId = sessionId,
                        index = idx,
                        name = item.name,
                        uri = item.uri,
                        bytes = item.bytes,
                        doneBytes = 0L,
                        sha256 = null,
                        status = FileTransferStatus.Queued.name
                    )
                }
            )

            TransferService.start(context)
            startThroughputTicker()
            onSessionStarted(sessionId)

            executeSendLoop(sessionId, peer, httpClient, token, items)
        }
    }

    private suspend fun executeSendLoop(
        sessionId: String,
        peer: Peer,
        httpClient: OkHttpClient,
        token: String,
        items: List<SharedItem>
    ) {
        var anyFailed = false
        for ((index, item) in items.withIndex()) {
            if (sendCancelled) break
            updateFileStatus(index, FileTransferStatus.Active)

            var uploaded = false
            val retryDeadline = System.currentTimeMillis() + 30_000L
            while (!uploaded && !sendCancelled) {
                val offsets = client.fetchOffsets(httpClient, peer, sessionId, token)
                val resumeOffset = offsets[index] ?: 0L
                val sha = client.streamFile(
                    client = httpClient,
                    peer = peer,
                    sessionId = sessionId,
                    token = token,
                    fileIndex = index,
                    item = item,
                    startOffset = resumeOffset,
                    isPaused = { sendPaused },
                    isCancelled = { sendCancelled },
                    onBytesSent = { sentForFile ->
                        updateFileProgressInState(index, sentForFile)
                    }
                )
                if (sha != null) {
                    uploaded = true
                    markFileCompletedInState(sessionId, index, item.bytes, sha, item.uri)
                } else if (!sendCancelled) {
                    if (System.currentTimeMillis() >= retryDeadline) {
                        anyFailed = true
                        markFileFailed(sessionId, index)
                        break
                    }
                    _activeTransfer.update { it?.copy(status = TransferStatus.Reconnecting, bytesPerSec = 0L) }
                    delay(1_500L)
                    if (!sendCancelled && !sendPaused) {
                        _activeTransfer.update { it?.copy(status = TransferStatus.InProgress) }
                    }
                }
            }
        }

        stopThroughputTicker()
        val endedAt = System.currentTimeMillis()
        val finalStatus = when {
            sendCancelled -> TransferStatus.Failed
            anyFailed && (_activeTransfer.value?.completedFileCount ?: 0) == 0 -> TransferStatus.Failed
            else -> TransferStatus.Completed
        }
        historyRepository.updateStatus(sessionId, finalStatus, endedAt)
        val finished = _activeTransfer.value?.copy(
            status = finalStatus,
            endedAtMillis = endedAt,
            etaSeconds = 0L
        )
        if (finished != null && finalStatus == TransferStatus.Completed) {
            _completedSummary.value = finished
        }
        _activeTransfer.value = finished
    }

    fun togglePause() {
        val current = _activeTransfer.value ?: return
        val nextPaused = current.status != TransferStatus.Paused
        val nextStatus = if (nextPaused) TransferStatus.Paused else TransferStatus.InProgress

        if (current.direction == TransferDirection.Send) {
            sendPaused = nextPaused
            val peer = activeSendPeer
            val httpClient = activeSendClient
            val token = activeSendToken
            if (peer != null && httpClient != null && token != null) {
                scope.launch {
                    client.sendControl(
                        httpClient,
                        peer,
                        current.sessionId,
                        token,
                        if (nextPaused) "pause" else "resume"
                    )
                }
            }
        } else {
            server.setSessionPaused(current.sessionId, nextPaused)
            val senderPeer = activeReceiveSenderPeer
            if (senderPeer != null) {
                val httpClient = client.buildClientForPeer(senderPeer)
                scope.launch {
                    client.sendControl(
                        httpClient,
                        senderPeer,
                        current.sessionId,
                        "",
                        if (nextPaused) "pause" else "resume"
                    )
                }
            }
        }

        _activeTransfer.update { state ->
            state?.copy(
                status = nextStatus,
                bytesPerSec = if (nextPaused) 0L else state.bytesPerSec,
                files = state.files.map { f ->
                    when {
                        nextPaused && f.status == FileTransferStatus.Active -> f.copy(status = FileTransferStatus.Paused)
                        !nextPaused && f.status == FileTransferStatus.Paused -> f.copy(status = FileTransferStatus.Active)
                        else -> f
                    }
                }
            )
        }
    }

    fun cancelActiveTransfer() {
        val current = _activeTransfer.value ?: return
        stopThroughputTicker()
        val endedAt = System.currentTimeMillis()

        if (current.direction == TransferDirection.Send) {
            sendCancelled = true
            val peer = activeSendPeer
            val httpClient = activeSendClient
            val token = activeSendToken
            if (peer != null && httpClient != null && token != null) {
                scope.launch {
                    client.sendControl(httpClient, peer, current.sessionId, token, "cancel")
                }
            }
            activeSendJobs.values.forEach { it.cancel() }
            activeSendJobs.clear()
        } else {
            server.cancelSession(current.sessionId)
            val senderPeer = activeReceiveSenderPeer
            if (senderPeer != null) {
                val httpClient = client.buildClientForPeer(senderPeer)
                scope.launch {
                    client.sendControl(httpClient, senderPeer, current.sessionId, "", "cancel")
                }
            }
        }

        scope.launch {
            historyRepository.updateStatus(current.sessionId, TransferStatus.Failed, endedAt)
        }
        releaseDirectLinks()
        _activeTransfer.value = null
    }

    fun clearActiveAndSummary() {
        _activeTransfer.value = null
        _completedSummary.value = null
        releaseDirectLinks()
    }

    private fun startReceiveSessionState(sessionId: String, offer: IncomingOffer) {
        val startedAt = System.currentTimeMillis()
        val files = offer.files.mapIndexed { idx, item ->
            FileProgressUi(
                index = idx,
                name = item.name,
                kind = item.kind,
                totalBytes = item.bytes,
                doneBytes = 0L,
                status = if (idx == 0) FileTransferStatus.Active else FileTransferStatus.Queued
            )
        }
        _activeTransfer.value = ActiveTransferState(
            sessionId = sessionId,
            direction = TransferDirection.Receive,
            peerName = offer.senderName,
            status = TransferStatus.InProgress,
            sentBytes = 0L,
            totalBytes = offer.totalBytes,
            bytesPerSec = 0L,
            etaSeconds = null,
            startedAtMillis = startedAt,
            files = files
        )
        scope.launch {
            historyRepository.saveSession(
                id = sessionId,
                direction = TransferDirection.Receive,
                peerName = offer.senderName,
                status = TransferStatus.InProgress,
                totalBytes = offer.totalBytes,
                startedAt = startedAt,
                endedAt = null,
                files = offer.files.mapIndexed { idx, item ->
                    TransferFileEntity(
                        transferId = sessionId,
                        index = idx,
                        name = item.name,
                        uri = "",
                        bytes = item.bytes,
                        doneBytes = 0L,
                        sha256 = null,
                        status = FileTransferStatus.Queued.name
                    )
                }
            )
        }
        TransferService.start(context)
        startThroughputTicker()
    }

    private fun updateReceiveFileProgress(sessionId: String, fileIndex: Int, doneBytes: Long) {
        if (_activeTransfer.value?.sessionId != sessionId) return
        updateFileProgressInState(fileIndex, doneBytes)
    }

    private fun completeReceiveFile(sessionId: String, fileIndex: Int, sha256: String, savedUri: String) {
        val current = _activeTransfer.value ?: return
        if (current.sessionId != sessionId) return
        val fileBytes = current.files.getOrNull(fileIndex)?.totalBytes ?: 0L
        markFileCompletedInState(sessionId, fileIndex, fileBytes, sha256, savedUri)

        val updated = _activeTransfer.value ?: return
        val allDone = updated.files.all {
            it.status == FileTransferStatus.Completed || it.status == FileTransferStatus.Failed
        }
        if (allDone) {
            stopThroughputTicker()
            val endedAt = System.currentTimeMillis()
            val finalStatus = if (updated.completedFileCount > 0) {
                TransferStatus.Completed
            } else {
                TransferStatus.Failed
            }
            val finished = updated.copy(status = finalStatus, endedAtMillis = endedAt, etaSeconds = 0L)
            if (finalStatus == TransferStatus.Completed) {
                _completedSummary.value = finished
            }
            _activeTransfer.value = finished
            scope.launch { historyRepository.updateStatus(sessionId, finalStatus, endedAt) }
        }
    }

    private fun handleRemoteControl(sessionId: String, action: String) {
        if (_activeTransfer.value?.sessionId != sessionId) return
        when (action) {
            "pause" -> {
                sendPaused = true
                _activeTransfer.update { s ->
                    s?.copy(
                        status = TransferStatus.Paused,
                        bytesPerSec = 0L,
                        files = s.files.map { f ->
                            if (f.status == FileTransferStatus.Active) f.copy(status = FileTransferStatus.Paused) else f
                        }
                    )
                }
            }
            "resume" -> {
                sendPaused = false
                _activeTransfer.update { s ->
                    s?.copy(
                        status = TransferStatus.InProgress,
                        files = s.files.map { f ->
                            if (f.status == FileTransferStatus.Paused) f.copy(status = FileTransferStatus.Active) else f
                        }
                    )
                }
            }
            "cancel" -> {
                sendCancelled = true
                stopThroughputTicker()
                val endedAt = System.currentTimeMillis()
                scope.launch { historyRepository.updateStatus(sessionId, TransferStatus.Failed, endedAt) }
                releaseDirectLinks()
                _activeTransfer.value = null
            }
        }
    }

    private fun updateFileStatus(index: Int, status: FileTransferStatus) {
        _activeTransfer.update { state ->
            state?.copy(
                files = state.files.map { f ->
                    if (f.index == index) f.copy(status = status) else f
                }
            )
        }
    }

    private fun updateFileProgressInState(index: Int, doneBytes: Long) {
        _activeTransfer.update { state ->
            if (state == null) return@update null
            val updatedFiles = state.files.map { f ->
                if (f.index == index) {
                    f.copy(
                        doneBytes = maxOf(f.doneBytes, doneBytes.coerceAtMost(f.totalBytes)),
                        status = if (state.status == TransferStatus.Paused) {
                            FileTransferStatus.Paused
                        } else {
                            FileTransferStatus.Active
                        }
                    )
                } else {
                    f
                }
            }
            state.copy(
                sentBytes = maxOf(state.sentBytes, updatedFiles.sumOf { it.doneBytes }),
                files = updatedFiles
            )
        }
    }

    private fun markFileCompletedInState(
        sessionId: String,
        index: Int,
        totalBytes: Long,
        sha256: String,
        uri: String
    ) {
        _activeTransfer.update { state ->
            if (state == null) return@update null
            val updatedFiles = state.files.map { f ->
                if (f.index == index) {
                    f.copy(doneBytes = totalBytes, status = FileTransferStatus.Completed, uri = uri)
                } else {
                    f
                }
            }
            state.copy(
                sentBytes = maxOf(state.sentBytes, updatedFiles.sumOf { it.doneBytes }),
                files = updatedFiles
            )
        }
        scope.launch {
            historyRepository.updateFile(
                transferId = sessionId,
                index = index,
                doneBytes = totalBytes,
                status = FileTransferStatus.Completed,
                sha256 = sha256,
                uri = uri
            )
        }
    }

    private fun markFileFailed(sessionId: String, index: Int) {
        _activeTransfer.update { state ->
            if (state == null || state.sessionId != sessionId) return@update state
            state.copy(
                files = state.files.map { f ->
                    if (f.index == index) f.copy(status = FileTransferStatus.Failed) else f
                }
            )
        }
        scope.launch {
            val file = _activeTransfer.value?.files?.getOrNull(index)
            historyRepository.updateFile(
                transferId = sessionId,
                index = index,
                doneBytes = file?.doneBytes ?: 0L,
                status = FileTransferStatus.Failed,
                sha256 = null,
                uri = file?.uri.orEmpty()
            )
        }
    }

    private fun startThroughputTicker() {
        throughputTickerJob?.cancel()
        speedSamples.clear()
        throughputTickerJob = scope.launch {
            while (isActive) {
                delay(300L)
                val state = _activeTransfer.value ?: break
                if (state.status != TransferStatus.InProgress) {
                    speedSamples.clear()
                    continue
                }
                val now = System.currentTimeMillis()
                speedSamples.addLast(now to state.sentBytes)
                while (speedSamples.size > 2 && now - speedSamples.first().first > 2_000L) {
                    speedSamples.removeFirst()
                }
                val first = speedSamples.firstOrNull()
                val speed = if (first != null && now > first.first) {
                    val deltaBytes = (state.sentBytes - first.second).coerceAtLeast(0L)
                    val deltaMs = (now - first.first).coerceAtLeast(1L)
                    (deltaBytes * 1000L) / deltaMs
                } else {
                    0L
                }
                val remaining = (state.totalBytes - state.sentBytes).coerceAtLeast(0L)
                val eta = Formatters.computeEtaSeconds(remaining, speed)
                _activeTransfer.update { cur ->
                    cur?.copy(bytesPerSec = speed, etaSeconds = eta)
                }
            }
        }
    }

    private fun stopThroughputTicker() {
        throughputTickerJob?.cancel()
        throughputTickerJob = null
        speedSamples.clear()
    }
}
