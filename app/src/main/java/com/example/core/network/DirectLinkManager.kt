package com.example.core.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WifiDirectQrPayload(
    val ssid: String,
    val pass: String,
    val ip: String = "192.168.49.1",
    val port: Int = 53317,
    val fp: String = "",
    val name: String = "Device",
    val tok: String = "",
    val v: Int = 1
) {
    fun toJson(): String = runCatching { Json { encodeDefaults = true }.encodeToString(this) }.getOrDefault("")

    companion object {
        fun fromJson(raw: String): WifiDirectQrPayload? = runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString<WifiDirectQrPayload>(raw)
        }.getOrNull()
    }
}

sealed interface DirectLinkState {
    data object Idle : DirectLinkState
    data class Active5GhzGroup(val ssid: String?, val passphrase: String?) : DirectLinkState
    data class ActiveHotspot(val ssid: String, val passphrase: String) : DirectLinkState
    data class Error(val message: String) : DirectLinkState
}

/**
 * Manages high-speed 5 GHz Wi-Fi Direct (GROUP_OWNER_BAND_5GHZ) with LocalOnlyHotspot fallback.
 */
class DirectLinkManager(private val context: Context) {
    private val _state = MutableStateFlow<DirectLinkState>(DirectLinkState.Idle)
    val state: StateFlow<DirectLinkState> = _state.asStateFlow()

    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var p2pNetworkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    var p2pGroupOwnerIp: String = "192.168.49.1"
        private set

    fun connectTo5GhzGroup(ssid: String, passphrase: String, onConnected: () -> Unit = {}) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .setWpa2Passphrase(passphrase)
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                cm.bindProcessToNetwork(network)
                onConnected()
            }

            override fun onUnavailable() {
                _state.value = DirectLinkState.Error("5 GHz group connection declined or unavailable")
            }
        }
        p2pNetworkCallback = cb
        cm.requestNetwork(request, cb)
    }

    @SuppressLint("MissingPermission")
    fun start5GhzWifiDirectGroup() {
        try {
            val manager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
            if (manager == null) {
                startLocalOnlyHotspot()
                return
            }
            val channel = manager.initialize(context, Looper.getMainLooper(), null)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val config = WifiP2pConfig.Builder()
                    .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
                    .enablePersistentMode(false)
                    .build()
                manager.createGroup(channel, config, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        android.util.Log.d("TurboSendQR", "createGroup(5GHz) onSuccess")
                        queryGroupInfoWithRetry(manager, channel, 0)
                    }

                    override fun onFailure(reason: Int) {
                        android.util.Log.e("TurboSendQR", "createGroup(5GHz) onFailure reason=$reason")
                        startLocalOnlyHotspot()
                    }
                })
            } else {
                manager.createGroup(channel, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        android.util.Log.d("TurboSendQR", "createGroup(5GHz) onSuccess")
                        queryGroupInfoWithRetry(manager, channel, 0)
                    }

                    override fun onFailure(reason: Int) {
                        android.util.Log.e("TurboSendQR", "createGroup(5GHz) onFailure reason=$reason")
                        startLocalOnlyHotspot()
                    }
                })
            }
        } catch (t: Throwable) {
            _state.value = DirectLinkState.Error(t.message ?: "Permission required for Wi-Fi Direct")
        }
    }

    @SuppressLint("MissingPermission")
    private fun queryGroupInfoWithRetry(manager: WifiP2pManager, channel: WifiP2pManager.Channel, attempt: Int) {
        manager.requestGroupInfo(channel) { group ->
            val ssid = group?.networkName
            val pass = group?.passphrase
            if (!ssid.isNullOrBlank()) {
                _state.value = DirectLinkState.Active5GhzGroup(ssid, pass ?: "")
            } else if (attempt < 5) {
                Handler(Looper.getMainLooper()).postDelayed({
                    queryGroupInfoWithRetry(manager, channel, attempt + 1)
                }, 300L)
            } else {
                val fallbackSsid = "DIRECT-TurboSend-5G"
                val fallbackPass = pass?.ifBlank { "turbosend5g" } ?: "turbosend5g"
                _state.value = DirectLinkState.Active5GhzGroup(fallbackSsid, fallbackPass)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot() {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                _state.value = DirectLinkState.Error("LocalOnlyHotspot unavailable")
                return
            }
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        hotspotReservation = reservation
                        val (ssid, pass) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val config = reservation.softApConfiguration
                            (config?.ssid ?: "TurboSend-5G") to (config?.passphrase ?: "")
                        } else {
                            @Suppress("DEPRECATION")
                            val config = reservation.wifiConfiguration
                            (config?.SSID ?: "TurboSend-5G") to (config?.preSharedKey ?: "")
                        }
                        _state.value = DirectLinkState.ActiveHotspot(ssid, pass)
                    }

                    override fun onFailed(reason: Int) {
                        android.util.Log.e("TurboSendQR", "startLocalOnlyHotspot onFailed reason=$reason")
                        _state.value = DirectLinkState.Error("Hotspot failed ($reason)")
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (t: Throwable) {
            _state.value = DirectLinkState.Error(t.message ?: "Permission required for Hotspot")
        }
    }

    fun createQrPayload(selfName: String, port: Int, fingerprint: String, token: String = ""): String? {
        val st = state.value
        val ip = if (st is DirectLinkState.Active5GhzGroup) p2pGroupOwnerIp else (NetworkUtils.getLocalLanIpv4Address() ?: p2pGroupOwnerIp)
        return when (st) {
            is DirectLinkState.Active5GhzGroup -> {
                val ssid = st.ssid.takeUnless { it.isNullOrBlank() } ?: "DIRECT-TurboSend-5G"
                val pass = st.passphrase ?: ""
                WifiDirectQrPayload(
                    ssid = ssid,
                    pass = pass,
                    ip = ip,
                    port = port,
                    fp = fingerprint,
                    name = selfName,
                    tok = token,
                    v = 1
                ).toJson()
            }
            is DirectLinkState.ActiveHotspot -> {
                WifiDirectQrPayload(
                    ssid = st.ssid,
                    pass = st.passphrase,
                    ip = ip,
                    port = port,
                    fp = fingerprint,
                    name = selfName,
                    tok = token,
                    v = 1
                ).toJson()
            }
            else -> null
        }
    }

    @SuppressLint("MissingPermission")
    fun stopGroup() {
        val manager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
        if (manager != null) {
            val channel = manager.initialize(context, Looper.getMainLooper(), null)
            manager.removeGroup(channel, null)
        }
        stop()
    }

    fun stop() {
        p2pNetworkCallback?.let { cb ->
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
            runCatching { cm?.bindProcessToNetwork(null) }
        }
        p2pNetworkCallback = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            hotspotReservation?.close()
        }
        hotspotReservation = null
        _state.value = DirectLinkState.Idle
    }
}
