# 03. Wi-Fi Direct, 5 GHz and OEM compatibility

## Important design boundary

Wi-Fi Direct is not a guaranteed 5 GHz connection. The app can request a group operating band, but the negotiated band depends on hardware, Android implementation, regional channel rules and the available Wi-Fi radio state. The current UI must not claim 5 GHz unless the live connection information confirms it.

Android references:
- https://developer.android.com/develop/connectivity/wifi/wifip2p
- https://developer.android.com/develop/connectivity/wifi/wifi-direct

## Required connection state machine

Model a direct connection as explicit states. Do not infer connection success from a button click or API callback alone.

1. Idle
2. CheckingPermissions
3. CheckingWiFiAndCapabilities
4. RemovingStaleP2pGroup
5. StartingP2pGroup
6. WaitingForGroupInfo
7. VerifyingOwnerAddressAndFrequency
8. StartingTransferServer
9. PublishingQr
10. ReceiverRequestingNetwork
11. ReceiverNetworkAvailable
12. VerifyingEndpointAndFingerprint
13. AwaitingOffer
14. Transferring
15. CleaningUp
16. Failed with a typed reason

Every asynchronous callback must carry a generation/session ID. Ignore stale callbacks after retry or stop. Every state must have a timeout, a cancel path, and an explicit UI message.

## Do not publish guessed QR data

DirectLinkManager currently has fallback behavior that can choose the first IPv4 address from matching interfaces or use a hardcoded default. Those guesses can point at home Wi-Fi, the wrong hotspot interface, or an address that is not assigned yet.

Before the QR appears:
- Confirm the group is active.
- Confirm the transfer server has bound successfully.
- Determine the owner address for that exact network.
- Verify the endpoint is reachable on the interface/network that the QR will use.
- Include the actual bound port, not only a preferred port.
- Include the full certificate fingerprint and a fresh pairing token.
- Do not show a QR when any required value is missing.

Do not expose a fake SSID or default password as a fallback. Show an error and let the user retry or select another transfer method.

## Confirm actual radio band

Track three separate values:
- requested band
- negotiated frequency/band, when Android exposes it
- current transfer mode

Display “5 GHz confirmed” only after observing a live frequency in the 5 GHz range for the connection used by the transfer. Display “Automatic Wi-Fi band” when the app falls back to AUTO or cannot verify the negotiated band. LocalOnlyHotspot fallback must not be presented as a confirmed 5 GHz transfer.

Test the 5 GHz request and AUTO fallback separately. Android documents that a requested unsupported band can cause group creation to fail. Handle this as a normal capability path, not an uncaught exception.

## Clean fallback rules

The current host flow can fall back to LocalOnlyHotspot after group information cannot be read. Before starting a second network mode:
1. Invalidate the current attempt generation.
2. Remove any P2P group created by that attempt.
3. Wait for removeGroup completion or a bounded confirmation timeout.
4. Close previous hotspot reservations and callbacks.
5. Start the fallback only when the previous mode is cleanly stopped.
6. Verify the fallback SSID, passphrase, interface address and endpoint.
7. Report the mode to the receiver and the user.

On every LocalOnlyHotspot failure, close the reservation if it has already been created. Cleanup must be idempotent and safe when invoked twice.

## API and permission matrix

| Android level | Required behavior |
|---|---|
| Android 7 through Android 9, API 24 to 28 | Wi-Fi Direct/group APIs and legacy receiver behavior require dedicated physical-device tests. Legacy WifiConfiguration joining must be verified against supported versions. |
| Android 10 through Android 12, API 29 to 32 | Use the appropriate location permission and location-service handling for the APIs involved. Handle stale P2P groups and network changes. |
| Android 13 and 14, API 33 to 34 | Request NEARBY_WIFI_DEVICES at runtime. Request camera permission only when the user opens QR scan. Do not gate unrelated transfer modes on notification permission. |
| Android 15, API 35 | Test foreground service timeout behavior, Wi-Fi transitions, background transfer and notification denial. |
| Android 16, API 36 | Re-test all network and foreground service behavior on current platform images. |
| Android 17, API 37 and newer target SDK | Prepare for ACCESS_LOCAL_NETWORK runtime permission enforcement when targeting SDK 37+. Do not add or request this permission while targeting SDK 36 or lower unless Android documentation changes. |

The current target SDK is 36. Android's current local-network guidance says protections are enforced for apps targeting 37 or higher. Add this to the next target SDK migration, not as an immediate permission request for the current build.

Reference: https://developer.android.com/privacy-and-security/local-network-permission

## Network routing

For Android 10+, WifiNetworkSpecifier can give the app a temporary Network. Avoid binding the entire process to it if you can use the Network's socket factory or an explicitly routed transport client for the peer endpoint. Global binding can affect unrelated HTTP calls, future update checks and simultaneous sessions.

For every join:
- Store the exact Network and callback.
- Route requests to the sender through that Network.
- On loss, fail the current connection visibly.
- Cancel the connection timeout, retry job and callbacks.
- Restore the previous/default process network state only if the app itself changed it.
- Do not let one session unbind another session's network.

## OnePlus reboot and POCO ANR investigation

A full device reboot is different from an ordinary app process crash. The source does not contain an app API that intentionally reboots the device. A reboot while creating Wi-Fi Direct groups could indicate an OEM driver, kernel, or firmware issue, but source inspection cannot prove that.

Investigate in a controlled order:
1. Record the exact model, Android version, build number and app version on both devices.
2. Test receive, send, ordinary same-Wi-Fi transfer and 5 GHz P2P separately.
3. Disable the P2P 5 GHz request temporarily and test AUTO mode. Do not use this as the production fix without evidence.
4. Disable hotspot fallback temporarily to test whether overlapping P2P/hotspot transitions are involved.
5. Collect logcat and a bugreport before and after reproduction.
6. Check for system-server, WifiService, wificond, supplicant, kernel watchdog, fatal signal and watchdog reboot entries.
7. For POCO ANR, capture the ANR trace and identify whether the main thread is blocked on CameraX, filesystem work, network calls, locks or Compose layout.
8. Repeat each scenario at least five times and preserve the log with a unique run ID.

Useful PC commands, using the connected device serial:
- adb logcat -c
- adb logcat -b all -v threadtime > turbosend-logcat.txt
- adb bugreport turbosend-bugreport.zip
- adb shell dumpsys activity anr
- adb shell dumpsys wifi
- adb shell dumpsys wifip2p
- adb shell ip -4 addr

Do not run a long stress test that repeatedly reboots the OnePlus. Stop testing immediately if the whole phone restarts again. Save the bugreport and test an AUTO-band or non-P2P path first.

## User-facing reliability behavior

- Tell the sender that some phones temporarily disconnect from the existing Wi-Fi network when they host Wi-Fi Direct.
- Show the selected network method and whether its band is confirmed.
- Explain Android's system connection prompt, including how to cancel.
- Keep camera scanning independent from nearby-device permission state.
- Provide retry and a visible reason for every failure.
- Do not repeatedly trigger join prompts while the camera remains pointed at the same QR.
- Stop camera, network and group resources when the relevant flow actually ends, not when an unrelated composable is recomposed or navigated.
