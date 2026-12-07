# 03 — Patches: Manifest, permissions, `ScanScreen`, `ReceiveScreen`, `MainActivity`

Apply after files 01 and 02.

---

## M1 — `AndroidManifest.xml`

Add next to the other `uses-feature`:

```xml
<uses-feature android:name="android.hardware.wifi.direct" android:required="false" />
```

Everything else in the manifest is fine. Keep `NEARBY_WIFI_DEVICES` (with `neverForLocation`) and `ACCESS_FINE_LOCATION` — Android 12 and below need the location permission for Wi-Fi Direct and LocalOnlyHotspot, Android 13+ needs `NEARBY_WIFI_DEVICES`.

---

## U1 — `OnboardingScreens.kt` → `PermissionsScreen`: actually request the right permission (bug 2)

Add the import:

```kotlin
import com.example.core.network.WifiDirectPermissions
```

**REPLACE** `checkNearbyGranted()`:

```kotlin
    fun checkNearbyGranted(): Boolean = WifiDirectPermissions.hasAll(context)
```

**REPLACE** the `nearbyLauncher` and the switch handler:

```kotlin
    val nearbyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        nearbyGranted = checkNearbyGranted()
    }
```

```kotlin
                    trailing = {
                        TsSwitch(
                            checked = nearbyGranted,
                            onCheckedChange = {
                                if (nearbyGranted) {
                                    openAppSettings()
                                } else {
                                    nearbyLauncher.launch(WifiDirectPermissions.required())
                                }
                            },
                            contentDescription = stringResource(R.string.perm_nearby_title),
                            testTag = "perm_nearby_switch"
                        )
                    }
```

(The old code did `nearbyGranted = true` on Android ≤12 without ever asking for anything.)

The sender screen (U2) also asks at the moment it's needed, so a user who skipped this on onboarding is still covered.

---

## U2 — `SendScreens.kt` → `ScanScreen` (bugs 2, 8, 9)

### Imports to add

```kotlin
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import com.example.core.network.DirectLinkState
import com.example.core.network.WifiDirectPermissions
import com.example.core.ui.theme.TsFailedRed
```

### Signature: add two parameters

```kotlin
fun ScanScreen(
    ...
    qrPayload: String? = null,
    hostState: DirectLinkState = DirectLinkState.Idle,      // NEW
    onStartHosting: () -> Unit = {},                         // NEW
    onRefreshConnectivity: () -> Unit = {},
    ...
```

### Ask for the permission, then start hosting

**ADD** right after the existing `DisposableEffect(Unit) { ... }` block:

```kotlin
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (WifiDirectPermissions.hasAll(context)) onStartHosting()
    }
    LaunchedEffect(Unit) {
        if (WifiDirectPermissions.hasAll(context)) onStartHosting()
        else permLauncher.launch(WifiDirectPermissions.required())
    }
```

### Requirement cards

Location services only matter on Android ≤12. **REPLACE** the `if (!isLocationOn) { ... }` guard with:

```kotlin
            if (!isLocationOn && Build.VERSION.SDK_INT < 33) {
```

**REPLACE** the `if (isHotspotOn) { ... }` card text so it is a hint, not a blocker:

```kotlin
            if (isHotspotOn) {
                SystemRequirementCard(
                    title = "Hotspot may be on",
                    description = "If the QR doesn't appear, turn Hotspot off and retry",
                    actionLabel = "Open settings",
                    onAction = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                    },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
```

### QR block — replace the whole `if (isWifiOn && isLocationOn && !isHotspotOn) { ... }`

```kotlin
            if (isWifiOn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !qrPayload.isNullOrBlank() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TsCard {
                                QrCodeView(
                                    content = qrPayload,
                                    modifier = Modifier.size(240.dp)
                                )
                            }
                            Text(
                                text = "On the other phone: Receive → scan this code → tap Connect when Android asks.",
                                style = t.caption,
                                color = c.on2,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }

                        hostState is DirectLinkState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = hostState.message,
                                style = t.caption,
                                color = TsFailedRed,
                                textAlign = TextAlign.Center
                            )
                            TsButton(
                                text = "Retry",
                                kind = TsButtonKind.Outline,
                                onClick = onStartHosting,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        else -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = (hostState as? DirectLinkState.Starting)?.step ?: "Starting Wi-Fi Direct…",
                                style = t.caption,
                                color = c.on2
                            )
                        }
                    }
                }
            }
```

(The old block used `Modifier.weight(1f)` inside a `verticalScroll` column; that's removed here.)

---

## U3 — `ReceiveScreen.kt` (bugs 6, 9)

### Imports

```kotlin
import com.example.core.network.QrConnectState
```

### Signature: add

```kotlin
    qrState: QrConnectState = QrConnectState.Idle,
```

### Don't gate the scanner on guesses

A receiver using `WifiNetworkSpecifier` needs neither Location services nor "hotspot off".

**DELETE** the `if (!isLocationOn) { ... }` and `if (isHotspotOn) { ... }` cards from the **receiver** waiting state, and change the scanner condition:

**FIND**

```kotlin
                if (isWifiOn && isLocationOn && !isHotspotOn) {
```

**REPLACE WITH**

```kotlin
                if (isWifiOn) {
```

### Status line under the scanner

**ADD** directly after the scanner/camera-permission `if (...) { ... }` block (still inside the same `Column`):

```kotlin
                when (val s = qrState) {
                    is QrConnectState.JoiningWifi -> Text(
                        text = "Joining ${s.ssid}… tap Connect if Android asks.",
                        style = t.caption, color = c.on2, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    QrConnectState.SayingHello -> Text(
                        text = "Connected. Contacting sender…",
                        style = t.caption, color = c.on2, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    is QrConnectState.WaitingForOffer -> Text(
                        text = "Connected to ${s.senderName}. Waiting for files…",
                        style = t.caption, color = c.on2, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    is QrConnectState.Failed -> Text(
                        text = s.reason,
                        style = t.caption, color = TsFailedRed, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    QrConnectState.Idle -> Unit
                }
```

---

## U4 — `MainActivity.kt`

### Collect the new flows (top of `TurboSendNavGraph`)

```kotlin
    val hostState by viewModel.directLinkState.collectAsStateWithLifecycle()
    val qrState by viewModel.qrConnectState.collectAsStateWithLifecycle()
```

### `ScanRoute` — replace the whole `composable<ScanRoute> { ... }`

```kotlin
        composable<ScanRoute> {
            val directPeer by viewModel.directPeer.collectAsStateWithLifecycle()
            LaunchedEffect(directPeer?.id) {
                val peer = directPeer
                if (peer != null) {
                    viewModel.sendToPeer(peer) { sessionId ->
                        navController.navigate(TransferRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                    viewModel.consumeDirectPeer()   // so the same receiver can connect again later
                }
            }
            ScanScreen(
                selectedCount = pickState.selectedUris.size,
                peers = peers.filter { it.isReceiving },
                isWifiAvailable = isWifiAvailable,
                timedOutEmpty = discoveryTimedOut,
                offerStatuses = peerOfferStatus,
                transferMode = settings.transferMode,
                isWifiOn = isWifiOn,
                isLocationOn = isLocationOn,
                isHotspotOn = isHotspotOn,
                qrPayload = qrPayload,
                hostState = hostState,
                onStartHosting = viewModel::startSenderHosting,
                onRefreshConnectivity = viewModel::refreshSystemConnectivityState,
                onStartDiscovery = {
                    viewModel.updateSendingAdvertisement(true)
                    viewModel.startDiscovery()
                },
                onStopDiscovery = {
                    viewModel.updateSendingAdvertisement(false)
                    viewModel.stopDiscovery()
                    viewModel.onScanScreenLeft()   // keeps the group alive if a transfer just started
                },
                onPeerSelected = { peer ->
                    viewModel.sendToPeer(peer) { sessionId ->
                        navController.navigate(TransferRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
```

### `ReceiveRoute` — three changes inside `ReceiveScreen(...)`

```kotlin
                qrState = qrState,
```

```kotlin
                onStartListening = {
                    viewModel.resetQrConnect()
                    viewModel.setReceiveVisible(true)
                    viewModel.startDiscovery()
                },
```

`onStopListening` stays as it is — **do not** call `resetQrConnect()` there, because `ReceiveScreen` leaves composition when the transfer screen opens and the receiver must stay joined to the sender's network.

---

## Quick self-check after applying

- [ ] Sender: opening the Scan screen shows "Creating Wi-Fi Direct group" then a QR (never a QR before that).
- [ ] Sender logcat: `P2P group ready ssid=DIRECT-TS-xxxx ip=192.168.49.1`.
- [ ] Receiver: does **not** log any `createGroup` line.
- [ ] Receiver: scanning shows "Joining DIRECT-TS-xxxx…", Android shows one connect prompt, then "Connected to <sender>. Waiting for files…".
- [ ] Sender auto-navigates to the transfer screen after the receiver accepts, and `ip -4 addr | grep p2p` still shows the group while the transfer runs.
