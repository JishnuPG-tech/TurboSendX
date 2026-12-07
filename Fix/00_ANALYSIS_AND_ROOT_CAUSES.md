# TurboSendX — why scanning the sender's QR never joins the sender's group

Repo reviewed: `JishnuPG-tech/TurboSendX` @ commit `62f558f`.

## 0. What this is based on (read this first)

I read the code on GitHub. I could **not** run the app on a device, so every finding below comes from reading the code, not from a captured failure. Confidence is marked on each one. Section 4 gives you a 5-minute logcat triage so you can confirm which ones are actually firing on your phones before you change anything.

**Read in depth:** `DirectLinkManager.kt`, `TransferCoordinator.kt`, `TransferProtocol.kt`, `NetworkUtils.kt` (incl. `TlsIdentityManager`), `TurboSendViewModel.kt`, `MainActivity.kt`, `SendScreens.kt`, `ReceiveScreen.kt`, `OnboardingScreens.kt`, `QrScannerView.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`.

**Not read (so not covered):** `NsdDiscoveryManager.kt`, `WebShareServer.kt`, `RustTransferBridge.kt` + `uniffi/` + `jniLibs/`, `TransferService.kt`, `HomeScreen`, `LinkPreflight.kt`, `PreflightScreen.kt`, `QrScannerDialog.kt`, datastore/Room code, `Models.kt`.

---

## 1. How the app works (the parts that matter)

| Layer | Files | Job |
|---|---|---|
| UI | Compose screens in `feature/*`, nav graph in `MainActivity.kt` | Pick files, show QR (sender), scan QR (receiver) |
| State | `TurboSendViewModel` → `TransferCoordinator` | Orchestrates discovery, offers, sessions |
| Link | `DirectLinkManager` | Creates the Wi-Fi Direct group (sender) / joins it (receiver) |
| Protocol | `TransferProtocolServer` / `TransferProtocolClient` | Hand-rolled HTTPS-over-TLS server on port 53317+, OkHttp client, SHA-256 cert pinning, resumable PUT |
| Discovery | `NsdDiscoveryManager` | mDNS `_turbosend._tcp` (only works when both phones are already on the same network) |

### Intended QR flow

```
SENDER                                         RECEIVER
1. open Scan screen
2. create Wi-Fi Direct group (5 GHz)
3. QR = {ssid, pass, ip, port, fp}
                                               4. scan QR
                                               5. join group  (WifiNetworkSpecifier)
                                               6. POST /v1/hello  {receiver id, port, receiver fp}
7. hello arrives -> _directPeer set
8. POST /v1/offer  -> receiver (TLS pinned to receiver fp)
                                               9. accept -> PUT /v1/session/.../file/N
```

### What the code actually does (where it breaks)

| # | Step | Bug | Effect | Confidence |
|---|---|---|---|---|
| 1 | 2 | `WifiP2pConfig.Builder()` built without network name/passphrase | Group never created on Android 10+ → QR has empty SSID | High (verify in logcat) |
| 2 | 2 | No runtime permission requested for Wi-Fi Direct on Android ≤12 (`ACCESS_FINE_LOCATION`), and onboarding lets you finish without granting `NEARBY_WIFI_DEVICES` on 13+ | `createGroup`/`requestGroupInfo` throw or return nothing | High |
| 3 | 2 | **Receiver also creates a Wi-Fi Direct group** (`startDiscoverySession()` always calls `start5GhzWifiDirectGroup()`) | Receiver is a group owner while trying to join another network → join fails/times out on most chipsets | High |
| 4 | 3 | QR is shown/built before the group exists; fallback payload has `ssid=""`; after 5 retries a **fake** SSID/password (`DIRECT-TurboSend-5G` / `turbosend5g`) is used | Receiver gets credentials that can never work | High |
| 5 | 5 | `setWpa2Passphrase("")` throws `IllegalArgumentException` (not caught); no timeout; no UI feedback | Crash or silent hang | High |
| 6 | 4 | Scanner fires every 2 s while QR is visible; every callback calls `requestNetwork` again and overwrites the stored callback | Stacked/cancelled requests, repeated system dialogs, `onUnavailable` | High |
| 7 | 6 | `sendHello()` puts the **sender's** fingerprint into the hello body as the receiver's `fp` | Sender pins the receiver's cert to its own fingerprint → offer fails TLS pin → shows "Declined" | High (clear from code) |
| 8 | 8–9 | `ScanScreen` `onDispose` calls `stopWifiDirectGroup()`; navigating to `TransferRoute` (with `popUpTo(HomeRoute)`) disposes `ScanScreen` | Sender tears down the group the instant the transfer starts | High |
| 9 | UI | QR hidden unless `!isHotspotOn`; `isHotspotOn` is guessed from interface names (`ap*`, `swlan*`, `wlan1*`) and `isLocationOn` is required even on Android 13+ | QR/scanner can be hidden on devices that use `wlan1` for STA/P2P | Medium |
| 10 | 3 | Hotspot fallback uses `getLocalLanIpv4Address()` which prefers `wlan*` (home Wi-Fi IP) | QR points at wrong IP when fallback is used | Medium |
| 11 | – | `TransferCoordinator.wifiDirectQrPayload` is initialised **before** `server` is declared | Latent init-order race (NPE if the flow emits before constructor finishes) | Medium |
| 12 | – | `onDirectLinkOffered` creates a throw-away `DirectLinkManager(context)` | Second system "connect" prompt, leaked callbacks | Medium |
| 13 | – | `_directPeer` is never cleared; `LaunchedEffect(directPeer?.id)` won't re-fire for the same receiver | Second send to same receiver does nothing | Low–Med |
| 14 | – | TLS pin: empty expected fingerprint = accept anything; any prefix length accepted | Fail-open security issue (not the cause of your bug) | High |

---

## 2. Detail on the important ones

### 2.1 Group creation (bug 1)

```kotlin
val config = WifiP2pConfig.Builder()
    .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
    .enablePersistentMode(false)
    .build()          // <- no setNetworkName()/setPassphrase()
```

On the Android versions I'm aware of, `build()` throws `IllegalStateException` when no network name is set, and a name and passphrase are expected together. The outer `catch (t: Throwable)` in `start5GhzWifiDirectGroup()` swallows it into `DirectLinkState.Error(...)`, **and the Hotspot fallback is only wired to `onFailure`, not to this exception**. `createQrPayload()` returns `null` for `Error`, so `TransferCoordinator` substitutes a payload with `ssid = ""`.

On the receiver: `if (payload.ssid.isBlank()) afterWifi()` → it skips joining anything and says hello to an IP on whatever network it's already on. That is exactly "scan works, nothing connects".

Specifying the name and passphrase yourself also removes the race with `requestGroupInfo()` — the QR can be built from values you chose.

### 2.2 Receiver becomes a group owner (bug 3)

```kotlin
fun startDiscoverySession() {
    ...
    runCatching { directLinkManager.start5GhzWifiDirectGroup() }   // runs on EVERY screen that discovers
```

`ReceiveScreen` → `onStartListening` → `startDiscovery()` → this. So the receiver is also hosting a P2P group on 5 GHz at the moment it tries `WifiNetworkSpecifier`-joining the sender. Most phones can't be a group owner on one channel and a station on another at the same time, so the join times out.

### 2.3 Wrong fingerprint in hello (bug 7)

```kotlin
fun sendHello(targetIp, targetPort, selfId, selfName, selfPort, fingerprint, token) {
    val dummyPeer = Peer(..., fingerprint = fingerprint)            // pin = sender's fp  (correct)
    val reqDto = HelloRequestDto(..., fp = fingerprint, ...)        // receiver's fp = sender's fp (WRONG)
```

Sender stores `Peer(fingerprint = req.fp)` and later calls `buildClientForPeer(peer)` → pinned to its **own** certificate hash → the receiver's different certificate fails the pin → `sendOffer` returns `null` (exception swallowed by `runCatching`) → UI shows "Declined".

Even after you fix the Wi-Fi join, this will be the next wall.

### 2.4 Group removed when transfer starts (bug 8)

```kotlin
DisposableEffect(Unit) {
    onStartDiscovery()
    onDispose { onStopDiscovery() }   // -> viewModel.stopWifiDirectGroup()
}
...
navController.navigate(TransferRoute(sessionId)) { popUpTo(HomeRoute) }   // disposes ScanScreen
```

So even if everything else worked, the sender calls `removeGroup()` as the first file starts. The transfer then sits in "Reconnecting" for 30 s and fails.

---

## 3. Why "I tried lots of fixes" didn't help

Each of bugs 1, 3, 7, 8 independently makes the flow fail. Fixing only the Wi-Fi join (the visible symptom) uncovers the next one. They have to be fixed together — that's what files 01–03 do.

---

## 4. 5-minute logcat triage (before you change code)

Run on **both** phones (USB debugging):

```bash
adb logcat -c
adb logcat | grep -E "TurboSendQR|WifiP2p|WifiNetworkFactory|SupplicantP2p"
```

Then open Send → pick a file on phone A, Receive → scan on phone B.

**Existing build — what the current logs tell you**

| You see | Meaning |
|---|---|
| Phone A: no `createGroup(5GHz) onSuccess` and no `onFailure` | Exception thrown before/at `createGroup` (bug 1 or 2) |
| Phone A: `createGroup(5GHz) onFailure reason=2` (BUSY) | Stale group / tethering active; current code then starts a *second* AP (hotspot fallback) |
| Phone A: `onSuccess` printed | Group exists; remaining problems are 3–8 |
| Phone B (receiver): also prints `createGroup(5GHz)` | Bug 3 confirmed |
| Phone B: `Decoded QR: {"ssid":"",...` | Bug 1/4 confirmed — QR had no credentials |
| Phone B: `Decoded QR` repeating every ~2 s | Bug 6 confirmed |

**Checks on the sender while it shows the QR**

```bash
adb -s <senderSerial> shell ip -4 addr | grep -B1 -A2 p2p
#   expect: p2p-wlan0-0 ... inet 192.168.49.1/24
adb -s <senderSerial> shell dumpsys wifip2p | head -60
```

If `p2p-wlan0-0` is missing, the sender never had a group → bugs 1/2.

After applying the patches, new logs (tag `TurboSendQR`) show each stage — see file 04 for the full table.

---

## 5. Fix plan (apply in this order)

| File | What it fixes |
|---|---|
| `01_DirectLinkManager_REWRITE.md` | Bugs 1, 2 (code side), 4, 5, 6 (join side), 10 — drop-in replacement |
| `02_Coordinator_Protocol_ViewModel_PATCHES.md` | Bugs 3, 6, 7, 8, 11, 12, 13 |
| `03_UI_Permissions_Manifest_PATCHES.md` | Bugs 2 (permissions), 8 (UI side), 9, plus visible status/errors |
| `04_TEST_PLAN_AND_UPGRADES.md` | Verification table + speed/security upgrades |
| `05_AGENT_PROMPT.md` | One prompt to hand to a coding agent, with acceptance criteria |
