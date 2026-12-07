# 01 — Replace `DirectLinkManager.kt` (drop-in rewrite)

Path: `app/src/main/java/com/example/core/network/DirectLinkManager.kt`

## What changes

| Area | Before | After |
|---|---|---|
| Group config | No SSID/passphrase → `build()` fails | Explicit `DIRECT-TS-xxxx` name + 12-char random passphrase, so QR is built from values **you** chose |
| Band | 5 GHz only, then hotspot | 5 GHz → auto band → LocalOnlyHotspot, each step logged |
| Stale groups | `createGroup` → BUSY | `removeGroup` first, BUSY retry |
| Credentials fallback | Fake `DIRECT-TurboSend-5G` / `turbosend5g` | **Removed.** Never publish credentials that weren't read from / set on a real group |
| IP | Hard-coded `192.168.49.1` / wrong `wlan0` IP | `requestConnectionInfo().groupOwnerAddress`, then interface lookup |
| Channel | New `Channel` every call, never kept | One retained channel, re-initialised on loss |
| Join | No validation, no timeout, no feedback, repeated calls stack | Validates SSID/pass, 30 s timeout, single in-flight request, `joinState` flow, API <29 legacy path |
| Permissions | Assumed | `WifiDirectPermissions` helper (Android ≤12 needs location, 13+ needs `NEARBY_WIFI_DEVICES`) |
| Errors | Swallowed | `DirectLinkState.Error(message)` + logcat tag `TurboSendQR` |

## API changes (compile-break checklist)

- `DirectLinkState.Active5GhzGroup(ssid: String, passphrase: String, ip: String, band: String)` — was `(String?, String?)`.
- `DirectLinkState.ActiveHotspot(ssid, passphrase, ip)` — `ip` added.
- New: `DirectLinkState.Starting(step)`.
- Removed: `start5GhzWifiDirectGroup()`, `connectTo5GhzGroup()`, `p2pGroupOwnerIp`.
- Added: `startHosting()`, `stopHosting()`, `joinGroup(ssid, pass, timeoutMs, onResult)`, `leaveGroup()`, `joinState`.
- Kept: `state`, `createQrPayload(...)`, `stopGroup()`, `stop()`, `WifiDirectQrPayload`.
- New top-level: `WifiDirectPermissions`, `GroupJoinState`, `QrConnectState`.

## The file

```kotlin
package com.example.core.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "TurboSendQR"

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
    data class Starting(val step: String) : DirectLinkState
    data class Active5GhzGroup(
        val ssid: String,
        val passphrase: String,
        val ip: String,
        val band: String
    ) : DirectLinkState
    data class ActiveHotspot(val ssid: String, val passphrase: String, val ip: String) : DirectLinkState
    data class Error(val message: String) : DirectLinkState
}

sealed interface GroupJoinState {
    data object Idle : GroupJoinState
    data class Joining(val ssid: String) : GroupJoinState
    data class Joined(val ssid: String) : GroupJoinState
    data class Failed(val reason: String) : GroupJoinState
}

/** Receiver-side progress shown in the UI after a QR scan. */
sealed interface QrConnectState {
    data object Idle : QrConnectState
    data class JoiningWifi(val ssid: String) : QrConnectState
    data object SayingHello : QrConnectState
    data class WaitingForOffer(val senderName: String) : QrConnectState
    data class Failed(val reason: String) : QrConnectState
}

object WifiDirectPermissions {
    fun required(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasAll(context: Context): Boolean = required().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

/**
 * Sender side : startHosting() -> Wi-Fi Direct group (5 GHz -> auto band) -> LocalOnlyHotspot fallback.
 * Receiver side: joinGroup(ssid, pass) with WifiNetworkSpecifier (API 29+) or legacy WifiConfiguration.
 */
class DirectLinkManager(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val random = SecureRandom()

    private val _state = MutableStateFlow<DirectLinkState>(DirectLinkState.Idle)
    val state: StateFlow<DirectLinkState> = _state.asStateFlow()

    private val _joinState = MutableStateFlow<GroupJoinState>(GroupJoinState.Idle)
    val joinState: StateFlow<GroupJoinState> = _joinState.asStateFlow()

    private var p2pChannel: WifiP2pManager.Channel? = null
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var joinCallback: ConnectivityManager.NetworkCallback? = null
    private var legacyPoll: Runnable? = null

    // Bumped on every start/stop so stale async callbacks can tell they've been superseded.
    @Volatile private var hostGeneration = 0
    @Volatile private var joinGeneration = 0

    // ─────────────────────────── SENDER: host a group ───────────────────────────

    @SuppressLint("MissingPermission")
    fun startHosting() {
        val gen = ++hostGeneration

        if (!WifiDirectPermissions.hasAll(appContext)) {
            failHost(gen, "Missing permission: ${WifiDirectPermissions.required().joinToString()}")
            return
        }
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi == null || !wifi.isWifiEnabled) {
            failHost(gen, "Wi-Fi is turned off")
            return
        }

        _state.value = DirectLinkState.Starting("Creating Wi-Fi Direct group")
        val mgr = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
        val channel = mgr?.let { ensureChannel(it) }
        if (mgr == null || channel == null) {
            Log.w(TAG, "Wi-Fi P2P service unavailable, going to hotspot fallback")
            startLocalOnlyHotspot(gen)
            return
        }

        val firstBand = if (Build.VERSION.SDK_INT >= 29 && wifi.is5GHzBandSupported) {
            WifiP2pConfig.GROUP_OWNER_BAND_5GHZ
        } else if (Build.VERSION.SDK_INT >= 29) {
            WifiP2pConfig.GROUP_OWNER_BAND_AUTO
        } else 0

        // A leftover group makes createGroup() fail with BUSY, so always start clean.
        mgr.removeGroup(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = next()
            override fun onFailure(reason: Int) = next()
            private fun next() {
                main.postDelayed({ createGroup(mgr, channel, gen, firstBand, 0) }, 500L)
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun createGroup(
        mgr: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        gen: Int,
        band: Int,
        attempt: Int
    ) {
        if (gen != hostGeneration) return
        val ssid = "DIRECT-TS-" + randomAlnum(4)   // must match DIRECT-xy-...
        val pass = randomAlnum(12)                   // 8..63 chars
        val bandLabel = if (Build.VERSION.SDK_INT >= 29 && band == WifiP2pConfig.GROUP_OWNER_BAND_5GHZ) "5GHz" else "auto"

        val listener = object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                if (gen != hostGeneration) return
                Log.d(TAG, "createGroup($bandLabel) onSuccess -> reading group info")
                readGroup(mgr, channel, gen, pass, bandLabel, 0)
            }

            override fun onFailure(reason: Int) {
                Log.e(TAG, "createGroup($bandLabel) failed: ${reasonName(reason)} attempt=$attempt")
                if (gen != hostGeneration) return
                when {
                    reason == WifiP2pManager.BUSY && attempt < 2 ->
                        main.postDelayed({ createGroup(mgr, channel, gen, band, attempt + 1) }, 700L)
                    Build.VERSION.SDK_INT >= 29 && band == WifiP2pConfig.GROUP_OWNER_BAND_5GHZ ->
                        createGroup(mgr, channel, gen, WifiP2pConfig.GROUP_OWNER_BAND_AUTO, 0)
                    else -> startLocalOnlyHotspot(gen)
                }
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val cfg = WifiP2pConfig.Builder()
                    .setNetworkName(ssid)
                    .setPassphrase(pass)
                    .enablePersistentMode(false)
                    .setGroupOperatingBand(band)
                    .build()
                mgr.createGroup(channel, cfg, listener)
            } else {
                mgr.createGroup(channel, listener)   // credentials read back in readGroup()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "createGroup threw", t)
            startLocalOnlyHotspot(gen)
        }
    }

    @SuppressLint("MissingPermission")
    private fun readGroup(
        mgr: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        gen: Int,
        wantedPass: String,
        bandLabel: String,
        attempt: Int
    ) {
        if (gen != hostGeneration) return
        mgr.requestGroupInfo(channel) { group ->
            if (gen != hostGeneration) return@requestGroupInfo
            val ssid = group?.networkName?.takeIf { it.isNotBlank() }
            if (ssid == null) {
                if (attempt < 10) {
                    main.postDelayed({ readGroup(mgr, channel, gen, wantedPass, bandLabel, attempt + 1) }, 400L)
                } else {
                    Log.e(TAG, "group info never became available -> hotspot fallback")
                    startLocalOnlyHotspot(gen)
                }
                return@requestGroupInfo
            }
            val explicit = Build.VERSION.SDK_INT >= 29
            val pass = group?.passphrase?.takeIf { it.length in 8..63 }
                ?: (if (explicit) wantedPass else null)
            if (pass == null) {
                Log.e(TAG, "no usable passphrase on this device -> hotspot fallback")
                startLocalOnlyHotspot(gen)
                return@requestGroupInfo
            }
            mgr.requestConnectionInfo(channel) { info ->
                if (gen != hostGeneration) return@requestConnectionInfo
                val ip = info?.groupOwnerAddress?.hostAddress
                    ?: findIpv4(listOf("p2p"))
                    ?: "192.168.49.1"
                Log.d(TAG, "P2P group ready ssid=$ssid ip=$ip band=$bandLabel")
                _state.value = DirectLinkState.Active5GhzGroup(ssid, pass, ip, bandLabel)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocalOnlyHotspot(gen: Int) {
        if (gen != hostGeneration) return
        if (Build.VERSION.SDK_INT < 26) {
            failHost(gen, "Wi-Fi Direct is not available on this device")
            return
        }
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm == null) {
            failHost(gen, "WifiManager unavailable")
            return
        }
        _state.value = DirectLinkState.Starting("Starting local hotspot")
        try {
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    if (gen != hostGeneration) {
                        reservation.close()
                        return
                    }
                    hotspotReservation = reservation
                    val (ssid, pass) = if (Build.VERSION.SDK_INT >= 30) {
                        @Suppress("DEPRECATION")
                        val c = reservation.softApConfiguration
                        (c.ssid ?: "") to (c.passphrase ?: "")
                    } else {
                        @Suppress("DEPRECATION")
                        val c = reservation.wifiConfiguration
                        (c?.SSID ?: "") to (c?.preSharedKey ?: "")
                    }
                    val cleanSsid = ssid.removeSurrounding("\"")
                    val cleanPass = pass.removeSurrounding("\"")
                    if (cleanSsid.isBlank() || cleanPass.length !in 8..63) {
                        failHost(gen, "Hotspot started but credentials unreadable")
                        return
                    }
                    val ip = findIpv4(listOf("ap", "swlan", "softap", "wlan1", "wlan2")) ?: "192.168.43.1"
                    Log.d(TAG, "LocalOnlyHotspot ready ssid=$cleanSsid ip=$ip")
                    _state.value = DirectLinkState.ActiveHotspot(cleanSsid, cleanPass, ip)
                }

                override fun onStopped() {
                    if (gen == hostGeneration) _state.value = DirectLinkState.Idle
                }

                override fun onFailed(reason: Int) {
                    failHost(gen, "Hotspot failed (reason=$reason)")
                }
            }, main)
        } catch (t: Throwable) {
            Log.e(TAG, "startLocalOnlyHotspot threw", t)
            failHost(gen, t.message ?: "Hotspot permission/state problem")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopHosting() {
        hostGeneration++
        val mgr = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
        val ch = p2pChannel
        if (mgr != null && ch != null) runCatching { mgr.removeGroup(ch, null) }
        runCatching { hotspotReservation?.close() }
        hotspotReservation = null
        _state.value = DirectLinkState.Idle
    }

    private fun failHost(gen: Int, message: String) {
        if (gen != hostGeneration) return
        Log.e(TAG, "HOST ERROR: $message")
        _state.value = DirectLinkState.Error(message)
    }

    fun createQrPayload(selfName: String, port: Int, fingerprint: String, token: String = ""): String? =
        when (val st = state.value) {
            is DirectLinkState.Active5GhzGroup -> WifiDirectQrPayload(
                ssid = st.ssid, pass = st.passphrase, ip = st.ip, port = port,
                fp = fingerprint, name = selfName, tok = token, v = 1
            ).toJson()
            is DirectLinkState.ActiveHotspot -> WifiDirectQrPayload(
                ssid = st.ssid, pass = st.passphrase, ip = st.ip, port = port,
                fp = fingerprint, name = selfName, tok = token, v = 1
            ).toJson()
            else -> null   // never publish a QR without real credentials
        }

    // ─────────────────────────── RECEIVER: join a group ───────────────────────────

    /**
     * Joins the sender's group. [onResult] is invoked at most once, on the main thread.
     * Android shows a system "Connect to <network>?" prompt on API 29+ — the user must accept.
     */
    fun joinGroup(
        ssid: String,
        passphrase: String,
        timeoutMs: Long = 30_000L,
        onResult: (Result<Unit>) -> Unit
    ) {
        val gen = ++joinGeneration
        releaseJoin()

        val delivered = AtomicBoolean(false)
        val deliver: (Result<Unit>) -> Unit = { r ->
            if (delivered.compareAndSet(false, true) && gen == joinGeneration) onResult(r)
        }
        fun fail(reason: String) {
            Log.e(TAG, "JOIN ERROR: $reason")
            if (gen == joinGeneration) _joinState.value = GroupJoinState.Failed(reason)
            deliver(Result.failure(IllegalStateException(reason)))
        }

        if (ssid.isBlank() || passphrase.length !in 8..63) {
            fail("QR has invalid Wi-Fi credentials (ssid blank=${ssid.isBlank()}, passLen=${passphrase.length})")
            return
        }
        _joinState.value = GroupJoinState.Joining(ssid)
        Log.d(TAG, "joinGroup ssid=$ssid (api=${Build.VERSION.SDK_INT})")

        if (Build.VERSION.SDK_INT < 29) {
            joinLegacy(ssid, passphrase, gen, timeoutMs, deliver, ::fail)
            return
        }

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            fail("ConnectivityManager unavailable")
            return
        }
        try {
            val specifier = WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(passphrase)
                .build()
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .setNetworkSpecifier(specifier)
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (gen != joinGeneration) return
                    Log.d(TAG, "joinGroup onAvailable -> binding process to $network")
                    cm.bindProcessToNetwork(network)
                    _joinState.value = GroupJoinState.Joined(ssid)
                    deliver(Result.success(Unit))
                }

                override fun onUnavailable() {
                    fail("Could not join $ssid (declined, wrong password, out of range, or timed out)")
                }

                override fun onLost(network: Network) {
                    Log.w(TAG, "joinGroup onLost")
                    if (gen == joinGeneration) {
                        runCatching { cm.bindProcessToNetwork(null) }
                        _joinState.value = GroupJoinState.Idle
                    }
                }
            }
            joinCallback = cb
            cm.requestNetwork(request, cb, main, timeoutMs.toInt())
        } catch (t: Throwable) {
            fail("requestNetwork threw: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun joinLegacy(
        ssid: String,
        pass: String,
        gen: Int,
        timeoutMs: Long,
        deliver: (Result<Unit>) -> Unit,
        fail: (String) -> Unit
    ) {
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm == null) {
            fail("WifiManager unavailable")
            return
        }
        val conf = WifiConfiguration().apply {
            SSID = "\"$ssid\""
            preSharedKey = "\"$pass\""
            allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
        }
        val id = wm.addNetwork(conf)
        if (id < 0) {
            fail("addNetwork failed")
            return
        }
        wm.disconnect()
        wm.enableNetwork(id, true)
        wm.reconnect()

        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        val poll = object : Runnable {
            override fun run() {
                if (gen != joinGeneration) return
                val info = wm.connectionInfo
                if (info != null && info.ssid?.removeSurrounding("\"") == ssid && info.ipAddress != 0) {
                    _joinState.value = GroupJoinState.Joined(ssid)
                    deliver(Result.success(Unit))
                } else if (SystemClock.elapsedRealtime() > deadline) {
                    fail("Timed out joining $ssid")
                } else {
                    main.postDelayed(this, 500L)
                }
            }
        }
        legacyPoll = poll
        main.post(poll)
    }

    fun leaveGroup() {
        joinGeneration++
        releaseJoin()
        _joinState.value = GroupJoinState.Idle
    }

    private fun releaseJoin() {
        legacyPoll?.let { main.removeCallbacks(it) }
        legacyPoll = null
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        joinCallback?.let { cb -> runCatching { cm?.unregisterNetworkCallback(cb) } }
        joinCallback = null
        runCatching { cm?.bindProcessToNetwork(null) }
    }

    // ─────────────────────────── shared helpers ───────────────────────────

    /** Kept for call-site compatibility. */
    fun stopGroup() = stopHosting()

    fun stop() {
        stopHosting()
        leaveGroup()
    }

    private fun ensureChannel(mgr: WifiP2pManager): WifiP2pManager.Channel? {
        p2pChannel?.let { return it }
        return runCatching {
            mgr.initialize(appContext, Looper.getMainLooper()) {
                Log.w(TAG, "P2P channel disconnected")
                p2pChannel = null
            }
        }.getOrNull().also { p2pChannel = it }
    }

    private fun findIpv4(prefixes: List<String>): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { ni ->
                ni.isUp && !ni.isLoopback &&
                    prefixes.any { ni.name.lowercase(Locale.ROOT).startsWith(it) }
            }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }.getOrNull()

    private fun randomAlnum(n: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        return buildString { repeat(n) { append(chars[random.nextInt(chars.length)]) } }
    }

    private fun reasonName(r: Int) = when (r) {
        WifiP2pManager.ERROR -> "ERROR"
        WifiP2pManager.P2P_UNSUPPORTED -> "P2P_UNSUPPORTED"
        WifiP2pManager.BUSY -> "BUSY"
        WifiP2pManager.NO_SERVICE_REQUESTS -> "NO_SERVICE_REQUESTS"
        else -> "reason=$r"
    }
}
```

## Notes

- `WifiNetworkSpecifier` always shows an Android system dialog on the **receiver**. Tell the user to tap **Connect** (the UI patch in file 03 adds that hint).
- The 5 GHz group can be refused by the chipset/country code (non-DFS channels only). That's why the ladder falls back to auto band and then to a hotspot rather than failing outright.
- `Active5GhzGroup.band` is the band you *requested* (`"5GHz"` / `"auto"`), not a measured frequency. If you want to display the real link speed later, read it from the receiver's `WifiInfo.linkSpeed` / `frequency` after joining.
