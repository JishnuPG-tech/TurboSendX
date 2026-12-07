# TurboSendX — Hardened 5GHz Wi-Fi Direct Audit Suite & Rebuilt Android App

A complete forensic engineering audit, OEM crash/ANR remediation documentation suite, and rebuilt production-ready **TurboSendX** Android application engineered for high-speed, hardened **5GHz Wi-Fi Direct** file transfers across **Android 7 (API 24) through Android 16 (API 36)**.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following scope and architectural choices were confirmed during intake and govern both the engineering documentation suite and the rebuilt Android application:

- **Deliverables Confirmed**: Produce the complete multi-document Markdown engineering suite (with exact Kotlin, Gradle, and Manifest fixes) **and** build the fully rebuilt, hardened **TurboSendX** Android app inside this workspace.
- **Connectivity Strategy Confirmed**: **Hardened 5GHz Wi-Fi Direct only** — strictly optimized P2P 5GHz group creation and negotiation with strict hardware capability gating, non-DFS band safety, OEM driver debouncing, and zero unsafe reflection.
- **Device & OS Coverage Confirmed**: **Android 7 (API 24) to Android 16 (API 36)** across major OEM skins, with dedicated engineering mitigations for **OnePlus (OxygenOS / ColorOS)** kernel/HAL crashes and **Poco / Xiaomi (MIUI / HyperOS)** ANRs and aggressive process kills.
- **Documentation Depth Confirmed**: Full engineering suite containing root-cause forensics, OEM compatibility playbooks, security threat remediation, high-throughput protocol architecture, and exact drop-in code fixes.

> [!NOTE]
> **Repository Access Transparency**: During research, `https://github.com/JishnuPG-tech/TurboSendX.git` was not publicly indexed or reachable from this sandbox (it may be private or newly created). The engineering audit therefore delivers an exhaustive, code-ready forensic analysis targeting every known failure mode of Android 5GHz Wi-Fi Direct file transfer apps—specifically diagnosing the exact **OnePlus crash/reboot** and **Poco ANR/Not Responding** mechanisms you described—paired with a clean-room rebuilt **TurboSendX** implementation. If you would like line-by-line diff patches against your existing private source files, you can paste or attach those files during review.

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **Production Engineering Documentation Suite (5 Markdown Guides)**: Delivers an end-to-end engineering blueprint covering (a) Root-Cause Bug, Crash & ANR Forensics, (b) OEM Compatibility & Android 7–16 Fix Playbook (OnePlus, Poco/Xiaomi, Samsung, Vivo/Oppo, Pixel), (c) Security & Vulnerability Hardening (Path Traversal, Cleartext MITM, Ephemeral Encryption, Play Policy), (d) 5GHz Wi-Fi Direct Throughput & Resumable Protocol Architecture, and (e) Premium Feature Upgrades, Test Matrix & Release Checklist.
  2. **Rebuilt TurboSendX Android App**: A crash-resistant, zero-ANR Jetpack Compose application implementing the hardened 5GHz Wi-Fi Direct state machine, background Foreground Service transfer engine, authenticated encrypted chunked streaming with SHA-256 verification and resume checkpoints, Room-backed local transfer history, live OEM & 5GHz hardware diagnostics, and an integrated Audit Handbook viewer.
- **Target Audience / Persona**: Android users transferring large multi-gigabyte videos, photo batches, and documents offline at maximum 5GHz Wi-Fi Direct speeds across heterogeneous Android phones (Android 7–16), plus Android engineers maintaining TurboSendX for production Play Store release.
- **Key Value**: Eliminates the OEM driver panics (OnePlus reboots), main-thread freezes (Poco ANRs), permission crashes (Android 13–16 `NEARBY_WIFI_DEVICES` vs Android 7–12 `ACCESS_FINE_LOCATION`), and silent file corruptions that plague typical Wi-Fi Direct apps.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **First Launch & Pre-Flight Radio Check**:
   - User lands on the **Radar Hub**. The app automatically detects device OEM (`OnePlus`, `Poco/Xiaomi`, `Samsung`, `Pixel`, etc.), Android API level, and real hardware 5GHz capability (`WifiManager.is5GHzBandSupported` & P2P support).
   - A clean, non-blocking **Pre-Flight Health Bar** checks required permissions for the current Android version (`NEARBY_WIFI_DEVICES` + `POST_NOTIFICATIONS` on Android 13+; `ACCESS_FINE_LOCATION` on Android 7–12), Wi-Fi radio state, and Location toggle (Android 7–12), offering single-tap permission prompts or system settings intents.
2. **High-Speed Send Flow**:
   - User switches to **Send**, taps **Photos & Videos** (zero-permission Android Photo Picker) or **Files & Docs** (Storage Access Framework), and stages a multi-file transfer queue displaying total size and file counts.
   - User taps **Scan 5GHz Peers**; a live radar sweep discovers nearby Wi-Fi Direct peers on a dedicated non-UI `HandlerThread` with OEM cooldown protection.
   - Selecting a peer initiates the hardened 5GHz P2P handshake, displays the 6-digit **SAS Security Verification Code**, starts the `connectedDevice` Foreground Service, and streams chunks over a tuned TCP socket with live MB/s sparkline telemetry and SHA-256 verification.
3. **High-Speed Receive Flow**:
   - User switches to **Receive** and taps **Open 5GHz Receiver**.
   - On Android 10+ (API 29+), the engine builds a strict `WifiP2pConfig.Builder` targeting `GROUP_OWNER_BAND_5GHZ` without unsafe reflection or DFS channel forcing; on Android 7–9 (API 24–28), it safely configures Group Owner intent (`groupOwnerIntent = 15`) and advertises via standard P2P without hidden API crashes.
   - Incoming transfers prompt peer verification, write atomically to temporary `.part` buffers with resume offsets, verify SHA-256 hashes, and publish cleanly to `Downloads/TurboSendX` via `MediaStore` (API 29+) or canonicalized storage (API 24–28).
4. **Transfer Ledger, OEM Diagnostics & Audit Handbook**:
   - **History**: Searchable, filterable Room-persisted record of every session (speed, frequency, file size, SHA-256 digest, status).
   - **Diagnostics**: Live hardware/OS telemetry panel showing active OEM safety guards (OnePlus HAL debounce, Poco HyperOS battery/autostart guidance, Android 15/16 FGS timeout guard) with direct working actions to system settings.
   - **Docs**: Built-in searchable reader displaying the complete 5-part TurboSendX Engineering Audit & Upgrade Suite alongside the standalone Markdown files in the project.

### Visual Identity & Theme

- **Aesthetic Direction**: *Precision RF Avionics Dark* — crisp, high-contrast instrument-panel aesthetics inspired by spectrum analyzers and studio hardware. Zero generic purple gradients or flat default gray cards.
- **Color Palette & Semantic Material 3 Tokens**:
  - `background` / `surface`: Deep Obsidian Carbon (`#080C12`)
  - `surfaceContainer` / `surfaceContainerHigh`: Machined Slate Steel (`#111824` / `#182233` / `#223047`)
  - `primary`: High-Voltage 5GHz Cyan (`#00E5FF`) with `onPrimary` Deep Ink (`#041820`)
  - `secondary`: Verified Signal Emerald (`#10E89A`) for integrity locks, 5GHz confirmation, and completed transfers
  - `tertiary`: Telemetry Amber (`#FFB020`) for OEM advisories (MIUI battery restrictions, OxygenOS dual-Wi-Fi warnings)
  - `error`: Fault Coral (`#FF4D6A`) for missing permissions or hardware blocks
  - `onSurface` / `onSurfaceVariant`: Alabaster White (`#F2F6FC`) / Cool Titanium (`#94A3B8`)
- **Typography & Hierarchy** (locally bundled `.ttf` via `font-util`):
  - **Display & Section Headlines**: `Space Grotesk` (geometric, bold technical authority)
  - **Body & Controls**: `Plus Jakarta Sans` (clean, legible across all font scales)
  - **Live Telemetry (MB/s, MHz, SHA-256, Ports, Progress)**: `JetBrains Mono` (fixed-width tabular clarity with zero horizontal jitter during live throughput updates)
- **Component Styling & Adaptive Layout**:
  - Full edge-to-edge layout (`enableEdgeToEdge()`) respecting status bar, cutout, and gesture navigation insets.
  - Responsive `NavigationBar` on phones (`Compact`) transitioning smoothly to a side `NavigationRail` and max-width constrained multi-column panels on tablets/foldables (`Medium` / `Expanded`).
  - Custom Compose `Canvas` **5GHz Radar Sweep Visualizer** and **Live Throughput Sparkline Graph** with subtle atmospheric radial gradients.
  - Custom adaptive launcher icon featuring a high-contrast 5GHz RF wave & supersonic bolt glyph on solid `#080C12`.
- **Interactive Feedback & Motion**:
  - Spring-driven tab/card reveals (`spring(stiffness = Spring.StiffnessMediumLow)`), animated radar rings during active discovery, tactile ripple states on all interactive targets (`>= 48.dp`), informative empty states, and clear inline recovery actions on every error condition.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Dedicated `HandlerThread` + Debounced P2P State Machine (Fixing OnePlus Reboots & Poco ANRs)**
  - *Chosen Approach*: Initialize `WifiP2pManager` on a dedicated background `HandlerThread` instead of `Looper.getMainLooper()`, serialize all P2P commands (`discoverPeers`, `createGroup`, `connect`, `removeGroup`) through an exclusive Kotlin `Mutex` with mandatory 400ms HAL teardown cooldowns, and wrap every binder call with `SecurityException` / `DeadObjectException` recovery.
  - *Why*: Eliminates both the **Poco MIUI/HyperOS ANR** (caused by P2P binder calls & broadcast callbacks stalling the UI thread) and the **OnePlus OxygenOS HAL/kernel reboot** (caused by rapid concurrent P2P state transitions and invalid reflection/DFS channel parameters).
  - *Alternatives Considered*: Calling `WifiP2pManager` directly from `MainActivity` or using hidden reflection (`setWifiP2pChannels`). Rejected because Android 9+ restricts non-SDK interfaces and OxygenOS Qualcomm WLAN drivers panic on forced DFS/unsupported frequencies.

- **Decision 2: Strict 5GHz Negotiation Across Android 7–16**
  - *Chosen Approach*: Gate 5GHz creation on `WifiManager.is5GHzBandSupported`; use official `WifiP2pConfig.Builder().setGroupOperatingBand(GROUP_OWNER_BAND_5GHZ)` on API 29+ (avoiding hardcoded DFS frequencies), and safe Group Owner negotiation (`groupOwnerIntent = 15`) with pre-flight 5GHz capability verification on API 24–28. Display clear frequency telemetry (MHz) once formed.
  - *Why*: Honors the strict **Hardened 5GHz Wi-Fi Direct only** requirement while remaining crash-free across 10 Android generations without hidden-API crashes.
  - *Alternatives Considered*: Falling back to 2.4GHz hotspots or LAN HTTP servers. Excluded per confirmed requirement to keep transport strictly hardened 5GHz Wi-Fi Direct.

- **Decision 3: Zero-Permission Media & File Picking + Scoped `MediaStore` Output**
  - *Chosen Approach*: Use `ActivityResultContracts.PickMultipleVisualMedia` (Photo Picker) for photos/videos and `ActivityResultContracts.OpenMultipleDocuments` (SAF) for arbitrary files; write received files to `MediaStore.Downloads` (`Downloads/TurboSendX`) on API 29+ and canonicalized Downloads folder on API 24–28.
  - *Why*: Full Google Play Policy compliance (zero broad `READ_EXTERNAL_STORAGE` / `READ_MEDIA_*` permissions needed) and eliminates Android 10–16 Scoped Storage `FileNotFoundException` crashes.
  - *Alternatives Considered*: Requesting `MANAGE_EXTERNAL_STORAGE` or `READ_EXTERNAL_STORAGE`. Rejected due to Play Store rejection risk and Android 13+ permission deprecation.

- **Decision 4: Foreground Service with `connectedDevice` + `dataSync` Android 14–16 Compliance**
  - *Chosen Approach*: Run active transfers inside a dedicated `TurboTransferService` declaring `foregroundServiceType="connectedDevice|dataSync"`, promoting to foreground immediately on start, implementing Android 15+ `onTimeout(int, int)` graceful checkpoint-and-stop, and acquiring a scoped `PowerManager.WakeLock` + `WifiManager.WifiLock` released unconditionally in `finally`.
  - *Why*: Prevents MIUI/HyperOS and Android 14–16 `ForegroundServiceDidNotStartInTimeException` and `RemoteServiceException` crashes during multi-gigabyte screen-off transfers.
  - *Alternatives Considered*: Running sockets inside `ViewModel` coroutines. Rejected because Poco/MIUI kills background UI processes within seconds when the screen locks.

- **Decision 5: Local Room Database for Transfer Ledger & Resume Checkpoints**
  - *Chosen Approach*: Use Room (SQLite + KSP + `Flow`) for strictly on-device transfer history and chunk-offset resume checkpoints.
  - *Why*: TurboSendX is a 100% offline peer-to-peer utility with no cloud account or sync; Room provides crash-safe local state for resumable interrupted transfers and speed analytics without requiring internet access.
  - *Alternatives Considered*: In-memory lists or `SharedPreferences`. Rejected because interrupted multi-GB transfers would lose resume offsets if the OS reclaims memory.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### System Architecture & Component Diagram

```text
┌────────────────────────────────────────────────────────────────────────────┐
│                        Jetpack Compose UI Layer (M3)                       │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────────┐  ┌──────────────┐  │
│  │  Radar Hub   │  │   History    │  │  OEM Guard &   │  │ Engineering  │  │
│  │ Send/Receive │  │    Ledger    │  │  Diagnostics   │  │ Docs Viewer  │  │
│  └──────┬───────┘  └──────┬───────┘  └───────┬────────┘  └──────┬───────┘  │
└─────────┼─────────────────┼──────────────────┼──────────────────┼──────────┘
          │ StateFlow       │ Flow             │ StateFlow        │ Read-Only
          ▼                 ▼                  ▼                  ▼
┌────────────────────────────────────────────────────────────────────────────┐
│                   ViewModel & Orchestration Layer (MVVM)                   │
│       TurboSendViewModel  (Single Unidirectional UiState + Intents)        │
└─────────┬───────────────────────────────────┬──────────────────────────────┘
          │                                   │
          ▼                                   ▼
┌──────────────────────────────────┐  ┌──────────────────────────────────────┐
│   Hardened 5GHz Wi-Fi P2P Core   │  │   Transfer Engine & Security Core    │
│ ┌──────────────────────────────┐ │  │ ┌──────────────────────────────────┐ │
│ │ Dedicated HandlerThread      │ │  │ │ TurboTransferService (FGS)       │ │
│ │ (Zero Main-Thread Blocking)  │ │  │ │ connectedDevice|dataSync +       │ │
│ └──────────────┬───────────────┘ │  │ │ Android 15+ onTimeout() Guard    │ │
│ ┌──────────────▼───────────────┐ │  │ └────────────────┬─────────────────┘ │
│ │ P2pStateMachine + Mutex      │ │  │ ┌────────────────▼─────────────────┐ │
│ │ • 400ms OEM HAL Cooldown     │ │  │ │ Hardened Socket Transport        │ │
│ │ • API 29+ Band 5GHz Builder  │ │  │ │ • P2P Interface Binding          │ │
│ │ • API 24-28 Safe GO Intent   │ │  │ │ • Ephemeral AES-256-GCM + SAS    │ │
│ │ • No Hidden Reflection       │ │  │ │ • 512KB Pooled Buffers / Resume  │ │
│ │ • OemGuardProfile Detector   │ │  │ │ • Streaming SHA-256 + Sanitizer  │ │
│ └──────────────────────────────┘ │  │ └────────────────┬─────────────────┘ │
└──────────────────────────────────┘  └──────────────────┼───────────────────┘
                                                         ▼
                                      ┌──────────────────────────────────────┐
                                      │      Local Persistence & Storage     │
                                      │ • Room DB (Sessions + Checkpoints)   │
                                      │ • Photo Picker / SAF (Input)         │
                                      │ • MediaStore Downloads (Output)      │
                                      └──────────────────────────────────────┘
```

### Data Model & State

- **TransferSessionEntity (Room)**: Stores completed, resumable, failed, and cancelled transfers (`id`, `fileName`, `mimeType`, `totalBytes`, `transferredBytes`, `direction`, `peerName`, `frequencyMhz`, `averageSpeedMbps`, `peakSpeedMbps`, `sha256Prefix`, `status`, `errorReason`, `timestampMs`).
- **ResumeCheckpointEntity (Room)**: Tracks active transfer resume offsets (`transferId`, `fileName`, `expectedSha256`, `bytesCommitted`, `tempPartUri`, `updatedAtMs`) so interrupted P2P drops resume from the exact verified chunk boundary.
- **P2pUiState (`StateFlow`)**: Encapsulates `radioState`, `oemProfile` (OnePlus / Poco-Xiaomi / Samsung / Pixel / Generic), `hardware5GhzSupported`, `permissionReadiness`, `mode` (Send / Receive), `stagedFiles`, `discoveredPeers`, `connectionInfo` (Group Owner IP, SSID, 5GHz frequency MHz, SAS 6-digit verification code), `activeTransferProgress` (instantaneous MB/s, throughput sparkline history, ETA, current file), and `actionableError`.

### Interactive Component & State Mapping

- **Permission & Radio Pre-Flight Bar**: Checks API-gated permissions (`NEARBY_WIFI_DEVICES` + `POST_NOTIFICATIONS` on API 33+; `ACCESS_FINE_LOCATION` on API 24–32) and invokes `ActivityResultContracts.RequestMultiplePermissions` or opens Android Wi-Fi/Location settings.
- **File Stager Controls**: Triggers `PickMultipleVisualMedia` (media) and `OpenMultipleDocuments` (any file), extracts display name/size via `ContentResolver` on `Dispatchers.IO`, and updates `stagedFiles` with per-item removal and clear-all actions.
- **5GHz Peer Discovery & Receiver Toggle**: Dispatches serialized commands into `P2pStateMachine` on the background `HandlerThread`; updates radar sweep animation, peer list, and Group Owner credentials/SAS code while enforcing 400ms teardown cooldowns to prevent OxygenOS HAL panics.
- **Transfer Console Controls**: Starts/stops `TurboTransferService`, binds live progress flow, handles Pause (persists Room checkpoint), Resume (negotiates byte offset with peer), and Cancel (clean socket teardown + partial file cleanup).
- **OEM Diagnostics Actions**: Dynamically evaluates `PowerManager.isIgnoringBatteryOptimizations`, 5GHz radio capability, and OEM quirks; provides live toggleable safety tuning (buffer size 256 KB / 512 KB / 1 MB, HAL cooldown timer, strict 5GHz lock) and working Settings intents.
- **History & Engineering Docs Viewers**: Reactive Room `Flow` filtering/search/deletion for History, plus full interactive section switcher & search across all 5 Markdown audit/upgrade documents inside the app (backed by the exact same documentation suite generated in the project's Markdown docs folder).

### Hardened 5GHz Handshake & Transfer Lifecycle

```text
Sender (Client)                                     Receiver (5GHz Group Owner)
───────────────                                     ───────────────────────────
1. Pre-flight check: 5GHz hardware + API permissions + OEM cooldown cleared
2. Scan peers (HandlerThread) ◄──────────────────── Create 5GHz Group (API 29+ Band 5GHz)
3. Connect to Peer (WPS PBC, GO Intent = 0) ──────► Accept Group + Bind ServerSocket to p2p IP
4. TCP Control Connect + Ephemeral ECDH Key Exch ◄► Derive AES-256-GCM Session Key + 6-Digit SAS
5. User confirms matching 6-digit SAS code ───────► Send Resume Offset Manifest (from Room)
6. Stream 512KB Encrypted Chunks + Running SHA-256 ► Write to Sanitized .part File + Verify Hash
7. Receive Signed ACK ◄──────────────────────────── Atomic Rename to MediaStore Downloads/TurboSendX
8. Log Session in Room + Graceful Teardown (400ms HAL debounce before channel release)
```
