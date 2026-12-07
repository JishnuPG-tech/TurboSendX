# 05. Test plan and device diagnostics

## Exit rule

No release is approved until the P0 security issues are closed, protocol integrity tests pass, and two-way real-device transfers pass on the supported Android matrix. Unit tests alone do not prove Wi-Fi Direct compatibility.

Current repository tests mainly cover formatters and QR payload parsing. This audit did not execute Gradle or install the APK on hardware.

## A. Build and static checks

Run from a clean checkout with the documented JDK and Android SDK:

- Clean debug build.
- Release build using CI-provided signing secrets.
- Unit tests.
- Instrumented tests on API 29, 33, 35 and 36 emulators where networking permits.
- Kotlin compiler warnings check.
- Android lint and dependency vulnerability scan.
- R8/minified release test after keep rules are added.
- APK Analyzer review for included native ABIs, secrets, debuggable flags and unused assets.

Store build logs and version metadata as CI artifacts. Do not commit release keystores, passwords, tokens or local device data.

## B. Device matrix

Minimum physical-device matrix before production:
- OnePlus Nord CE 2 Lite 5G, Android 14 / OxygenOS 14.
- The affected POCO model with exact Android and HyperOS/MIUI build.
- One current Pixel or AOSP reference device.
- One Samsung device.
- One lower-memory Android device.
- One device that does not support the requested 5 GHz direct mode, to verify graceful fallback.

For every pair, test sender A to receiver B and reverse direction. Record the app revision, device build, transfer method, band, file set, duration and outcome.

## C. Functional matrix

| Test | Expected outcome |
|---|---|
| Fresh install, nearby permission allowed | User can start a send or receive flow |
| Nearby permission denied | Clear reason and recovery action; no crash |
| Camera permission denied | Receive screen remains usable and explains how to grant camera access |
| Wi-Fi disabled | No hidden loop; clear enable/retry state |
| Hotspot already enabled | Cleanly explain conflict or choose a safe fallback |
| P2P group creation fails | Cleanup runs, then a verified fallback is offered |
| 5 GHz requested but unsupported | AUTO or another supported method is chosen and labelled accurately |
| Receiver declines system network prompt | Join fails once with a clear cancellation state |
| Receiver scans the same QR continuously | Only one connection attempt is active |
| Wrong password, stale QR or wrong fingerprint | Connection fails safely with a useful message |
| Sender leaves app or screen changes | Active transfer remains alive only by design; group is not torn down prematurely |
| Network drops mid-file | Transfer pauses/retries safely without false completion |
| User cancels on either side | Session ends as Cancelled and resources are released |
| Same peer sends again | A fresh session starts correctly |
| Transfer of an empty file | File integrity and completion state are correct |
| Content URI with unknown size | Supported staging path or a clear unsupported-file error |
| 10, 100 and 500 files | No ANR, UI freeze or inaccurate completion status |
| One 1 GB and one 5 GB file | Exact file hash matches after receive |
| Low storage during transfer | Partial file is removed or retained as a resumable partial state; no false success |
| App process killed during transfer | Recovery behavior matches documented resume guarantees |
| Web Share stopped while browser is downloading | Socket closes and access is revoked |
| Malformed HTTP request or invalid range | Bounded 4xx error; no crash or unbounded memory growth |

## D. Security tests

- Missing, short, malformed and incorrect TLS fingerprints.
- Forged hello request with wrong or missing pairing token.
- Pause/resume/cancel with absent token, invalid token and unknown session.
- Invalid actions and state transitions.
- Negative, huge and overflowed file lengths.
- Missing or malformed Content-Range.
- Early body EOF and mismatched Content-Length.
- Header line over limit, oversized header list and slowloris request.
- Excess concurrent sockets and repeated offers.
- Huge file count, oversized metadata and invalid MIME/name values.
- Browser upload without approval, after expiry and after session revocation.
- Browser upload over configured maximum bytes and with a truncated body.
- Storage failure during SAF/MediaStore commit.
- Verify no password, token or full QR payload appears in logcat.
- Verify staging data is not backed up and stale files are cleaned.

## E. Performance and thermal tests

Use the same files and conditions:
- 10 MB, 100 MB, 1 GB and 5 GB.
- Single large video, hundreds of small files, mixed media and APK.
- Cold start and warmed-up transfer.
- Phone plugged in and unplugged.
- Screen on and screen off.
- Home Wi-Fi active, P2P, AUTO band and hotspot fallback.
- Transfer for at least 30 minutes for sustained thermal tests.

Capture:
- Goodput in MiB/s and total elapsed time.
- Time from tapping Send to receiver approval.
- Time to first byte.
- Sender and receiver CPU, memory and thermal status.
- Battery drain per transferred GB as an observation, not an absolute promise.
- Retry count, disconnect count and checksum failures.
- Peak Java/native memory and ANR/crash statistics.

Do not test only the fastest run. Report median and slowest successful run across repeated trials.

## F. Capture OnePlus reboot evidence

Before a controlled reproduction:
- Connect with USB debugging.
- Clear logcat.
- Save the full log to a PC.
- Record uptime and exact system build.
- Run one transfer-mode test at a time.

Commands:
- adb logcat -c
- adb logcat -b all -v threadtime > turbosend-oneplus-log.txt
- adb bugreport turbosend-oneplus-bugreport.zip
- adb shell dumpsys wifi
- adb shell dumpsys wifip2p
- adb shell dumpsys activity exit-info

If the phone reboots, preserve the log and bugreport immediately. Look for watchdog, kernel panic, Wi-Fi driver, system_server, wificond, supplicant and reboot-reason entries. Do not conclude that the Kotlin app alone caused a whole-device reboot without this evidence.

## G. Capture POCO ANR evidence

Record the exact timestamp when the app says “not responding”. Capture:
- ANR trace from bugreport.
- main-thread stack.
- CameraX startup or bind state.
- whether the UI was scanning, waiting for a network, selecting files or transferring.
- memory, CPU and the active network state.

Use Android Studio profiler or Perfetto only when available. The key result is identifying which thread was blocked, not collecting logs without a hypothesis.
