package com.example.core.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.core.domain.DeviceType
import com.example.core.domain.Peer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Discovers and advertises TurboSend peers on the local network using Android NsdManager (_turbosend._tcp.).
 * Acquires WifiManager.MulticastLock only while actively discovering and debounces peer removal by 5 s.
 */
class NsdDiscoveryManager(private val context: Context) {
    companion object {
        const val SERVICE_TYPE = "_turbosend._tcp."
        const val REMOVAL_DEBOUNCE_MS = 5_000L
        const val EMPTY_HINT_TIMEOUT_MS = 15_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers.asStateFlow()

    private val _isWifiAvailable = MutableStateFlow(true)
    val isWifiAvailable: StateFlow<Boolean> = _isWifiAvailable.asStateFlow()

    private val _timedOutEmpty = MutableStateFlow(false)
    val timedOutEmpty: StateFlow<Boolean> = _timedOutEmpty.asStateFlow()

    private val peerMap = ConcurrentHashMap<String, Peer>()
    private val serviceNameToPeerId = ConcurrentHashMap<String, String>()
    private val pendingRemovals = ConcurrentHashMap<String, Job>()

    private var multicastLock: WifiManager.MulticastLock? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var emptyTimeoutJob: Job? = null
    private var localDeviceId: String = ""
    private var activeConsumers = 0

    @Synchronized
    fun startDiscovery(
        selfId: String,
        selfName: String,
        port: Int,
        fingerprint: String,
        fastLink: Boolean,
        isSending: Boolean = false,
        sendingFileCount: Int = 0,
        isReceiving: Boolean = false
    ) {
        localDeviceId = selfId
        activeConsumers++
        refreshWifiState()
        if (activeConsumers > 1) return

        _timedOutEmpty.value = false
        acquireMulticastLock()
        registerService(selfId, selfName, port, fingerprint, fastLink, isSending, sendingFileCount, isReceiving)
        beginNsdBrowse()
        scheduleEmptyTimeout()
    }

    @Synchronized
    fun stopDiscovery() {
        activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
        if (activeConsumers > 0) return

        emptyTimeoutJob?.cancel()
        emptyTimeoutJob = null
        pendingRemovals.values.forEach { it.cancel() }
        pendingRemovals.clear()

        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null

        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null

        releaseMulticastLock()
    }

    fun updateAdvertisement(
        selfId: String,
        selfName: String,
        port: Int,
        fingerprint: String,
        fastLink: Boolean,
        isSending: Boolean = false,
        sendingFileCount: Int = 0,
        isReceiving: Boolean = false
    ) {
        if (activeConsumers <= 0) return
        registrationListener?.let { runCatching { nsdManager?.unregisterService(it) } }
        registrationListener = null
        registerService(selfId, selfName, port, fingerprint, fastLink, isSending, sendingFileCount, isReceiving)
    }

    fun refreshWifiState(): Boolean {
        val ok = NetworkUtils.isWifiOrHotspotAvailable(context)
        _isWifiAvailable.value = ok
        return ok
    }

    fun clearDiscovered() {
        peerMap.clear()
        serviceNameToPeerId.clear()
        _peers.value = emptyList()
        _timedOutEmpty.value = false
        if (activeConsumers > 0) scheduleEmptyTimeout()
    }

    private fun scheduleEmptyTimeout() {
        emptyTimeoutJob?.cancel()
        emptyTimeoutJob = scope.launch {
            delay(EMPTY_HINT_TIMEOUT_MS)
            if (peerMap.isEmpty()) {
                _timedOutEmpty.value = true
            }
        }
    }

    private fun registerService(
        selfId: String,
        selfName: String,
        port: Int,
        fingerprint: String,
        fastLink: Boolean,
        isSending: Boolean = false,
        sendingFileCount: Int = 0,
        isReceiving: Boolean = false
    ) {
        val manager = nsdManager ?: return
        if (port <= 0) return
        val info = NsdServiceInfo().apply {
            serviceName = "TurboSend-${selfId.take(6)}"
            serviceType = SERVICE_TYPE
            this.port = port
            setAttribute("id", selfId)
            setAttribute("name", selfName.take(24))
            setAttribute("type", "phone")
            setAttribute("ver", "1")
            setAttribute("fp", fingerprint.take(16))
            setAttribute("fast", if (fastLink) "1" else "0")
            setAttribute("sending", if (isSending) "1" else "0")
            setAttribute("files", sendingFileCount.coerceAtLeast(0).toString())
            setAttribute("receiving", if (isReceiving) "1" else "0")
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun beginNsdBrowse() {
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String?) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_turbosend")) return
                resolveServiceInfo(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val peerId = serviceNameToPeerId[serviceInfo.serviceName] ?: return
                pendingRemovals[peerId]?.cancel()
                pendingRemovals[peerId] = scope.launch {
                    delay(REMOVAL_DEBOUNCE_MS)
                    peerMap.remove(peerId)
                    publishPeers()
                }
            }

            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveServiceInfo(serviceInfo: NsdServiceInfo) {
        val manager = nsdManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                manager.registerServiceInfoCallback(
                    serviceInfo,
                    callbackExecutor,
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                        override fun onServiceUpdated(resolved: NsdServiceInfo) {
                            handleResolved(resolved)
                            runCatching { manager.unregisterServiceInfoCallback(this) }
                        }
                        override fun onServiceLost() = Unit
                        override fun onServiceInfoCallbackUnregistered() = Unit
                    }
                )
            }
        } else {
            runCatching {
                manager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            handleResolved(resolved)
                        }
                    }
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun handleResolved(info: NsdServiceInfo) {
        val attrs = info.attributes
        val peerId = attrs["id"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
        if (peerId == localDeviceId) return

        val addresses = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                info.hostAddresses.forEach { addr ->
                    addr.hostAddress?.let { add(it) }
                }
            } else {
                info.host?.hostAddress?.let { add(it) }
            }
        }.distinct()
        if (addresses.isEmpty() || info.port <= 0) return

        val name = attrs["name"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
        val typeRaw = attrs["type"]?.decodeToString().orEmpty()
        val type = if (typeRaw.equals("pc", ignoreCase = true)) DeviceType.Pc else DeviceType.Phone
        val fp = attrs["fp"]?.decodeToString().orEmpty()
        val fast = attrs["fast"]?.decodeToString() == "1"
        val isSending = attrs["sending"]?.decodeToString() == "1"
        val sendingFileCount = attrs["files"]?.decodeToString()?.toIntOrNull() ?: 0
        val isReceiving = attrs["receiving"]?.decodeToString() == "1"

        val existing = peerMap[peerId]
        // PRD 7.6: changed fingerprint for a known id is treated as a new device
        val effectiveId = if (existing != null && existing.fingerprint.isNotEmpty() &&
            fp.isNotEmpty() && existing.fingerprint != fp
        ) {
            "$peerId-${fp.take(6)}"
        } else {
            peerId
        }

        pendingRemovals.remove(effectiveId)?.cancel()
        serviceNameToPeerId[info.serviceName] = effectiveId
        peerMap[effectiveId] = Peer(
            id = effectiveId,
            name = name,
            type = type,
            addresses = addresses,
            port = info.port,
            fingerprint = fp,
            fastLink = fast,
            isSending = isSending,
            sendingFileCount = sendingFileCount,
            isReceiving = isReceiving
        )
        _timedOutEmpty.value = false
        publishPeers()
    }

    private fun publishPeers() {
        _peers.value = peerMap.values.sortedBy { it.name.lowercase() }
    }

    private fun acquireMulticastLock() {
        runCatching {
            val lock = wifiManager?.createMulticastLock("TurboSendNsdLock")
            lock?.setReferenceCounted(false)
            lock?.acquire()
            multicastLock = lock
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            multicastLock?.let { if (it.isHeld) it.release() }
        }
        multicastLock = null
    }
}
