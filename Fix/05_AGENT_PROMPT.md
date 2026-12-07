# 05 — Prompt for your coding agent (Antigravity)

Paste everything below the line into the agent. Put files `00`–`04` in the repo root (or a `docs/` folder) first so it can read them.

---

You are fixing the Wi-Fi Direct QR connection in the Android app in this repository (TurboSendX).

**Symptom:** the receiver scans the sender's QR code, but never connects to the sender's Wi-Fi Direct group, so no transfer happens.

Read these files in this order before touching code: `00_ANALYSIS_AND_ROOT_CAUSES.md`, `01_DirectLinkManager_REWRITE.md`, `02_Coordinator_Protocol_ViewModel_PATCHES.md`, `03_UI_Permissions_Manifest_PATCHES.md`, `04_TEST_PLAN_AND_UPGRADES.md`.

## Rules

1. Apply the changes exactly as written in files 01–03. If an anchor (FIND block) doesn't match the current code, find the equivalent code and tell me what differed. Do **not** silently skip a patch.
2. Do not invent behaviour that isn't in the docs. If something in the docs looks wrong when you compare it to the real code, stop and report it with the file and line.
3. Do not touch `NsdDiscoveryManager`, `WebShareServer`, the Rust/uniffi bridge, or `TransferService` unless a compile error forces it.
4. Never mark a step done without evidence (see below).

## Steps

1. `DirectLinkManager.kt` → replace with the version in file 01.
2. `TransferProtocol.kt` → patch P1 (`sendHello` signature + logging).
3. `TransferCoordinator.kt` → patches C1–C6.
4. `TurboSendViewModel.kt` → patch V1.
5. UI/permissions/manifest → patches M1, U1–U4 in file 03.
6. Build: `./gradlew :app:assembleDebug`. Fix compile errors using the compile-break checklist in file 02.
7. Run the grep checks from the checklist in file 02.

## Evidence you must give me (raw, not summarised)

- The **full output** of `./gradlew :app:assembleDebug` (last 40 lines is fine if it succeeds).
- The output of each grep in the compile-break checklist.
- `git diff --stat`.
- If you can run on a device or emulator: the **raw logcat** (`adb logcat | grep -E "TurboSendQR|WifiP2p"`) from one sender + one receiver run, with the lines listed in file 04 §A highlighted. Wi-Fi Direct does not work on most emulators — if you can't test on real hardware, say so explicitly and do not claim the bug is fixed.
- A list of every place where you deviated from the docs and why.

## Done means

- [ ] Project builds.
- [ ] No references to removed APIs remain (`start5GhzWifiDirectGroup`, `connectTo5GhzGroup`, `connectToWifiDirectGroup`, `stopWifiDirectGroup`, `p2pGroupOwnerIp`).
- [ ] `startDiscoverySession()` no longer creates a Wi-Fi Direct group.
- [ ] No code path can show a QR with a blank SSID or the strings `DIRECT-TurboSend-5G` / `turbosend5g`.
- [ ] `sendHello` sends the receiver's own fingerprint in the body.
- [ ] `ScanScreen`'s dispose path calls `onScanScreenLeft()` (conditional teardown), not an unconditional `stopWifiDirectGroup()`.
- [ ] Scanner re-fires result in a single `joinGroup` call (guard via `qrBusy`).
- [ ] Anything not verified on a physical device is labelled **unverified**.
