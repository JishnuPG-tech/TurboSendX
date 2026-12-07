# Device QA and release plan

This plan is intended to identify real causes for device-specific failures. It does not infer a cause from manufacturer alone. Record exact model, OS build, patch level, and configuration for every result.

## Supported-device policy

- Product target requested for this audit: Android 8 / API 26 and newer.
- Current Gradle `minSdk` is 24; change the code/configuration or publish a different support policy before release.
- Wi-Fi Direct and 5 GHz availability depend on Android version, chipset, regulatory domain, OEM firmware, and current Wi-Fi state. Promise a fallback-capable local transfer, not universal 5 GHz.
- Maintain a published tested-device list and a known-limitations list. “Works on every Android device” is not a testable guarantee.

## Test matrix

Use physical devices where the OS or Wi-Fi behavior is material. Emulators do not validate Wi-Fi Direct, LocalOnlyHotspot, radio concurrency, thermal behavior, or OEM background policy.

| Dimension | Minimum coverage | Record/verify |
|---|---|---|
| Android versions | API 26, 28, 29, 30, 31/32, 33, 34, 35, and 36 where supported | Install/upgrade, permission prompts, service type, network request behavior, storage destination, notification, process restart |
| OEMs | OnePlus/OxygenOS, Poco/Xiaomi/HyperOS or MIUI, Pixel/AOSP, Samsung/One UI; add user-reported models | Exact model, vendor build, Wi-Fi driver/build, battery optimization defaults |
| Network modes | 5 GHz-capable Wi-Fi Direct, auto-band fallback, LocalOnlyHotspot fallback, both devices on same AP, different networks, mobile data on/off, VPN on/off | Actual frequency if available, selected route, IP, time to join, fallback/error reason |
| Radio conflicts | Existing hotspot/tethering, home Wi-Fi association, Wi-Fi toggle during transfer, network handover, single-radio devices | Whether the OS drops the existing network; reconnect and cleanup behavior |
| Permissions | Fresh install; grant, deny, permanently deny, revoke in Settings; notification denied; camera denied | No crash/ANR; clear explanation and retry path; no hidden permission assumptions |
| Transfer contents | One small file, many small files, mixed media, APK, folder, Unicode/long names, duplicate names, zero-byte file, large file (1/5/20 GB where storage permits) | Exact size/hash, elapsed time, speed, first-byte delay, battery/thermal, destination correctness |
| Lifecycle | Foreground/background, screen off/on, rotate, app switch, Doze/battery saver, low memory, process kill, reboot during transfer | State shown after return, cleanup, resumability claim, partial files, stale history |
| Failure injection | Reject offer, cancel/pause during each stage, disconnect Wi-Fi, fill storage, revoke SAF grant, corrupt/interrupt network stream | Correct terminal state, useful message, no success-shaped fallback, retry behavior |
| Web Share | Same trusted LAN, untrusted/shared LAN, two clients, browser refresh, large/zero-byte upload, interruption, expired approval | Access control, upload size limits, content integrity, exposure window, cleanup |

Run each key scenario in both directions. Repeat long transfers under cool and thermally stressed conditions. Test at least one low-memory/low-storage device and one device with aggressive background killing.

## OnePlus reboot / Poco ANR diagnostic capture

Before reproducing, note local time and synchronize phone/host clocks. Use an authorized USB debugging workstation and keep file contents private.

1. Record model, Android/OxygenOS or HyperOS build, security patch, app version/commit, available storage, battery level, temperature if available, Wi-Fi state, band, VPN, battery saver, and permission state.
2. Start a clean log capture immediately before the action:

   ```text
   adb logcat -c
   adb logcat -b all -v threadtime > turbosend-repro-logcat.txt
   ```

3. Reproduce once with a small file, then once with a large file. Record exact taps, timestamps, which device hosts/joins, observed band, transfer size, and whether the app process, Android UI, or entire phone restarted.
4. After an ANR, collect the Android bug report promptly and preserve the ANR traces. For authorized debugging, collect:

   ```text
   adb bugreport turbosend-bugreport.zip
   adb shell dumpsys activity anr
   adb shell dumpsys batterystats
   adb shell dumpsys wifi
   adb shell dumpsys connectivity
   ```

   Some commands are restricted or unavailable on retail builds. Record that limitation rather than substituting an empty result.
5. For a full device reboot, collect a bug report immediately after boot, note the last visible action and reboot time, and request OEM diagnostics if system/kernel logs are unavailable. A missing app stack trace does not prove that the app caused or did not cause a kernel/vendor restart.
6. For performance/ANR diagnosis, capture a Perfetto trace with app scheduling, CPU frequency, memory, binder, and Wi-Fi/network categories where supported. Compare main-thread stalls with background hashing, socket I/O, garbage collection, and thermal throttling.
7. Redact SSIDs, IPs, device identifiers, filenames, QR contents, certificate fingerprints, and personal notification content before sharing logs.

### Distinguish failure types

- **App crash:** process dies; obtain fatal exception and stack trace.
- **ANR:** process remains but main thread is unresponsive; obtain ANR trace and input-dispatch timing.
- **App force-stop/kill:** process disappears without a fatal exception; inspect low-memory killer, battery policy, and process state.
- **Whole-device reboot:** Android restarts; correlate system/firmware, thermal, power, and kernel/OEM evidence. Do not label it an app crash from a user report alone.

## Release gates

### Build and code quality

- [ ] Fresh clone builds from Windows and Unix without a pre-existing local keystore or private configuration.
- [ ] `testDebugUnitTest` and relevant instrumented tests pass in CI.
- [ ] `lintDebug` has zero errors; warnings are triaged and tracked.
- [ ] Release build, signing, version code/name, R8 rules, and 16 KB native-library alignment are verified.
- [ ] Supported ABIs match packaged native libraries; unsupported native code fails gracefully.
- [ ] Dependency versions and licenses are reviewed; generate an SBOM and retain provenance for release artifacts.

### Security and privacy

- [ ] Independent security assessment approves TLS pinning, authentication/token lifecycle, request limits, Web Share, and cleartext policy.
- [ ] Backup/restore policy for transfer history, settings, and device identity is explicit.
- [ ] Auto-accept is opt-in and its implications are clear.
- [ ] Permission requests are contextual and denied/revoked paths are tested.
- [ ] Privacy policy, data-safety declarations, and diagnostic-log redaction are accurate.

### Device and staged rollout

- [ ] Sender/receiver matrix passes on the supported API/OEM set, including fallback modes.
- [ ] Large-transfer integrity, cancellation, pause/resume, storage errors, and app/process death have recorded outcomes.
- [ ] Actual 5 GHz frequency is measured where possible; product text states limitations and fallbacks accurately.
- [ ] Crash/ANR monitoring is configured with privacy-safe telemetry and a rollback owner.
- [ ] Roll out gradually; stop on elevated crash, ANR, transfer-integrity, or failed-connection rates.

## Reproducible performance record

For each device/mode/file size, retain: app commit, model/build/API, selected transport, measured frequency if available, file count and total bytes, source/destination hashes, elapsed time, time-to-first-byte, median/peak throughput, CPU and memory peak, battery/thermal readings, retries, pause/cancel results, and raw redacted diagnostics. Do not compare throughput claims across devices without recording thermal state and radio conditions.
