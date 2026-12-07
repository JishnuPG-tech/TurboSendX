# 02 — Patches: `TransferProtocol.kt`, `TransferCoordinator.kt`, `TurboSendViewModel.kt`

Apply after file 01. Each patch says **FIND** (existing code) and **REPLACE WITH**.

---

## P1 — `TransferProtocol.kt`: send the receiver's *own* fingerprint in hello (bug 7)

**FIND** (`TransferProtocolClient.sendHello`)

```kotlin
    fun sendHello(
        targetIp: String,
        targetPort: Int,
        selfId: String,
        selfName: String,
        selfPort: Int,
        fingerprint: String,
        token: String
    ): Boolean {
        val dummyPeer = Peer(
            id = "group-owner",
            name = "Group Owner",
            type = DeviceType.Phone,
            addresses = listOf(targetIp),
            port = targetPort,
            fingerprint = fingerprint,
            fastLink = true
        )
        val httpClient = buildClientForPeer(dummyPeer)
        val reqDto = HelloRequestDto(
            id = selfId,
            name = selfName,
            type = "Phone",
            port = selfPort,
            fp = fingerprint,
            token = token
        )
        val req = Request.Builder()
            .url("https://$targetIp:$targetPort/v1/hello")
            .post(ProtocolJson.encodeToString(reqDto).toRequestBody(jsonMediaType))
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
```

**REPLACE WITH**

```kotlin
    /**
     * @param targetFingerprint  fingerprint of the SENDER's cert (from the QR) — used to pin the connection.
     * @param selfFingerprint    fingerprint of THIS device's cert — what the sender must pin when it
     *                           connects back with the offer. (Previously the sender's fp was sent here.)
     */
    fun sendHello(
        targetIp: String,
        targetPort: Int,
        targetFingerprint: String,
        selfId: String,
        selfName: String,
        selfPort: Int,
        selfFingerprint: String,
        token: String
    ): Boolean {
        val dummyPeer = Peer(
            id = "group-owner",
            name = "Group Owner",
            type = DeviceType.Phone,
            addresses = listOf(targetIp),
            port = targetPort,
            fingerprint = targetFingerprint,
            fastLink = true
        )
        val httpClient = buildClientForPeer(dummyPeer)
        val reqDto = HelloRequestDto(
            id = selfId,
            name = selfName,
            type = "Phone",
            port = selfPort,
            fp = selfFingerprint,
            token = token
        )
        val req = Request.Builder()
            .url("https://$targetIp:$targetPort/v1/hello")
            .post(ProtocolJson.encodeToString(reqDto).toRequestBody(jsonMediaType))
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                android.util.Log.d("TurboSendQR", "hello -> $targetIp:$targetPort http=${resp.code}")
                resp.isSuccessful
            }
        } catch (t: Throwable) {
            android.util.Log.w("TurboSendQR", "hello to $targetIp:$targetPort failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }
```

Also log failures in `sendOffer` so a pin/handshake error is no longer invisible:

**FIND** (end of `sendOffer`)

```kotlin
        }.getOrNull()
    }

    fun pollOffer(
```

**REPLACE WITH**

```kotlin
        }.onFailure {
            android.util.Log.w("TurboSendQR", "offer to $host:${peer.port} failed: ${it.javaClass.simpleName}: ${it.message}")
        }.getOrNull()
    }

    fun pollOffer(
```

(`pollOffer` is the next function, so `fun pollOffer(` is your anchor — if your formatter changed whitespace, just add `.onFailure { Log.w(...) }` before `.getOrNull()` in `sendOffer`.)

---

## C1 — `TransferCoordinator.kt`: imports

Add:

```kotlin
import com.example.core.domain.DeviceType
import com.example.core.network.QrConnectState
import com.example.core.network.WifiDirectQrPayload
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
```

---

## C2 — Move `server` above the QR flow (bug 11)

**CUT** the whole block `private val server = TransferProtocolServer( ... )` (from `private val server =` to its closing `)` just before `init {`) and **PASTE** it directly **above** `val directLinkState: StateFlow<DirectLinkState> = directLinkManager.state`.

Inside that block, change `onDirectLinkOffered` (bug 12):

**FIND**

```kotlin
            onDirectLinkOffered = { ssid, pass ->
                DirectLinkManager(context).connectTo5GhzGroup(ssid, pass)
            },
```

**REPLACE WITH**

```kotlin
            onDirectLinkOffered = { ssid, pass ->
                // Reuse the shared manager and skip if we're already on (or joining) that network.
                val js = directLinkManager.joinState.value
                val already = (js is com.example.core.network.GroupJoinState.Joined && js.ssid == ssid) ||
                    (js is com.example.core.network.GroupJoinState.Joining && js.ssid == ssid)
                if (!already) directLinkManager.joinGroup(ssid, pass) { }
            },
```

---

## C3 — New QR payload flow (never emit a QR without a real group)

**FIND**

```kotlin
    val wifiDirectQrPayload: StateFlow<String?> = combine(
        directLinkManager.state,
        settingsRepository.settingsFlow
    ) { directState, settings ->
        if (settings.transferMode == com.example.core.datastore.TransferMode.WIFI_DIRECT_5GHZ) {
            ...
        } else {
            null
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)
```

**REPLACE WITH**

```kotlin
    val wifiDirectQrPayload: StateFlow<String?> = combine(
        directLinkManager.state,
        settingsRepository.settingsFlow
    ) { directState, settings ->
        if (settings.transferMode != com.example.core.datastore.TransferMode.WIFI_DIRECT_5GHZ) {
            return@combine null
        }
        val live = directState is DirectLinkState.Active5GhzGroup || directState is DirectLinkState.ActiveHotspot
        if (!live) return@combine null                       // no blank-SSID fallback QR any more
        val port = server.boundPort.takeIf { it > 0 } ?: return@combine null
        directLinkManager.createQrPayload(settings.displayName, port, tlsManager.getFingerprint())
    }.stateIn(scope, SharingStarted.Eagerly, null)
```

> The server is started **before** hosting begins (see C5), so `boundPort > 0` by the time the group goes active and this flow recomputes.

Add next to the other flows:

```kotlin
    private val _qrConnectState = MutableStateFlow<QrConnectState>(QrConnectState.Idle)
    val qrConnectState: StateFlow<QrConnectState> = _qrConnectState.asStateFlow()
    private val qrBusy = AtomicBoolean(false)
```

---

## C4 — Stop creating a group on every discovery (bug 3)

**FIND** (in `startDiscoverySession`)

```kotlin
            val port = server.start(TransferProtocolServer.DEFAULT_PORT)
            runCatching { directLinkManager.start5GhzWifiDirectGroup() }
            val fp = tlsManager.getFingerprint()
```

**REPLACE WITH**

```kotlin
            val port = server.start(TransferProtocolServer.DEFAULT_PORT)
            val fp = tlsManager.getFingerprint()
```

---

## C5 — Replace the link-management functions

**FIND and DELETE** these four functions: `start5GhzWifiDirectGroup()`, `stopWifiDirectGroup()`, `connectToWifiDirectGroup(...)`, and `sendHelloToSender(...)`.

**ADD**

```kotlin
    // ───────── Sender side ─────────

    /** Called by the Send/QR screen once permissions are granted. */
    fun startSenderHosting() {
        scope.launch {
            server.start(TransferProtocolServer.DEFAULT_PORT)   // must be up before the QR is built
            directLinkManager.startHosting()
        }
    }

    fun stopSenderHosting() {
        directLinkManager.stopHosting()
        _directPeer.value = null
    }

    /**
     * ScanScreen leaves composition when we navigate to TransferRoute. Only tear the group
     * down if no transfer was started — otherwise the link dies as the first file begins (bug 8).
     */
    fun onSenderScanScreenLeft() {
        if (_activeTransfer.value == null) stopSenderHosting()
    }

    fun consumeDirectPeer() {
        _directPeer.value = null
    }

    /** Called when a transfer ends/cancels or the Done screen closes. */
    private fun releaseDirectLinks() {
        directLinkManager.stopHosting()
        directLinkManager.leaveGroup()
        qrBusy.set(false)
        _qrConnectState.value = QrConnectState.Idle
    }

    // ───────── Receiver side ─────────

    fun resetQrConnect() {
        qrBusy.set(false)
        _qrConnectState.value = QrConnectState.Idle
        directLinkManager.leaveGroup()
    }

    fun reportQrError(reason: String) {
        _qrConnectState.value = QrConnectState.Failed(reason)
    }

    /**
     * QR scanned -> join the sender's group -> hello (with retries) -> wait for the sender's offer.
     * The scanner re-fires every ~2 s while the QR is in view, so only one attempt runs at a time (bug 6).
     */
    fun connectViaQr(payload: WifiDirectQrPayload, onConnected: () -> Unit) {
        if (!qrBusy.compareAndSet(false, true)) return

        val sayHello: () -> Unit = {
            scope.launch {
                _qrConnectState.value = QrConnectState.SayingHello
                val settings = settingsRepository.settingsFlow.first()
                val deviceId = settingsRepository.ensureDeviceId()
                val selfPort = server.start(TransferProtocolServer.DEFAULT_PORT)
                val selfFp = tlsManager.getFingerprint()

                var ok = false
                var attempt = 0
                while (!ok && attempt < 6) {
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
                    if (!ok) delay(800L)       // DHCP / sender server may need a moment
                }
                if (ok) {
                    _qrConnectState.value = QrConnectState.WaitingForOffer(payload.name)
                    withContext(Dispatchers.Main) { onConnected() }
                } else {
                    _qrConnectState.value = QrConnectState.Failed(
                        "Joined Wi-Fi but couldn't reach ${payload.name} at ${payload.ip}:${payload.port}. " +
                            "Keep both phones close and try again."
                    )
                    qrBusy.set(false)           // allow the next scan to retry
                }
            }
        }

        if (payload.ssid.isBlank()) {
            // Same-network QR (no group): skip the Wi-Fi join step.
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

    /** NSD "tap a sender" path (both phones already on the same network). */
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
            if (ok) scope.launch(Dispatchers.Main) { onSuccess() }
        }
    }
```

---

## C6 — Release the link when the transfer is over (bug 8)

**FIND** `clearActiveAndSummary()`

```kotlin
    fun clearActiveAndSummary() {
        _activeTransfer.value = null
        _completedSummary.value = null
    }
```

**REPLACE WITH**

```kotlin
    fun clearActiveAndSummary() {
        _activeTransfer.value = null
        _completedSummary.value = null
        releaseDirectLinks()
    }
```

In `cancelActiveTransfer()`, add `releaseDirectLinks()` right before the final `_activeTransfer.value = null`.

In `handleRemoteControl(...)`, inside the `"cancel" ->` branch, add `releaseDirectLinks()` before `_activeTransfer.value = null`.

---

## V1 — `TurboSendViewModel.kt`

**Add** these properties near the other coordinator-backed flows:

```kotlin
    val directLinkState: StateFlow<com.example.core.network.DirectLinkState> = coordinator.directLinkState
    val qrConnectState: StateFlow<com.example.core.network.QrConnectState> = coordinator.qrConnectState
```

**REPLACE** `connectViaQrPayload`, `start5GhzWifiDirectGroup`, `stopWifiDirectGroup`:

```kotlin
    fun connectViaQrPayload(payloadJson: String, onConnected: (Peer) -> Unit) {
        val payload = com.example.core.network.WifiDirectQrPayload.fromJson(payloadJson)
        if (payload == null) {
            coordinator.reportQrError("That QR isn't a TurboSend code")
            return
        }
        coordinator.connectViaQr(payload) {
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

    fun startSenderHosting() = coordinator.startSenderHosting()
    fun stopSenderHosting() = coordinator.stopSenderHosting()
    fun onScanScreenLeft() = coordinator.onSenderScanScreenLeft()
    fun consumeDirectPeer() = coordinator.consumeDirectPeer()
    fun resetQrConnect() = coordinator.resetQrConnect()
```

(Delete the old `start5GhzWifiDirectGroup()` / `stopWifiDirectGroup()` wrappers; `MainActivity` is updated in file 03.)

---

## Compile-break checklist

- [ ] `grep -rn "start5GhzWifiDirectGroup\|connectTo5GhzGroup\|connectToWifiDirectGroup\|stopWifiDirectGroup\|p2pGroupOwnerIp" app/src` → no hits.
- [ ] `grep -rn "sendHello(" app/src` → every call uses the new named parameters.
- [ ] `grep -rn "Active5GhzGroup(" app/src` → 4 args at every construction site.
- [ ] `import kotlinx.coroutines.withContext` present in the coordinator.
