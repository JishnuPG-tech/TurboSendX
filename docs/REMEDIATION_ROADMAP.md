# TurboSendX remediation roadmap

This roadmap is based on the source audit at commit `bcf954571408980e58268f2c2a1a8a7961e3bb04`. It is a sequencing guide, not a promise that defects can be eliminated on every OEM device. See [PROJECT_AUDIT.md](./PROJECT_AUDIT.md) for evidence and validation limits.

## P0 — Make the baseline buildable and secure

1. **Commit to a supported Android floor.** The requested policy is Android 8 / API 26+, while the app currently declares API 24. Align `minSdk`, permission/preflight logic, and release notes. Do not claim API 24/25 support while the hotspot fallback is API 26+.
2. **Remove API-level lint errors.** Replace or isolate generated UniFFI `Cleaner` calls that require API 33; fix the API-26 hotspot reservation call for the declared minimum. Keep the optional native bridge out of startup until compatibility is proven.
3. **Restore clean-checkout APK builds.** Add the missing `gradlew.bat`; remove the dependency on a missing local `debug.keystore` for debug builds. Use a developer-local generated debug key or Android’s default debug signing. Provide a separate documented release-signing procedure using protected secrets.
4. **Complete a specialist security assessment before beta.** Validate and remediate:
   - missing/short TLS fingerprints and fail-open pin handling;
   - unauthenticated hello/control routes and token lifecycle;
   - Web Share’s plain HTTP, approval model, browser upload, and request-forgery risks;
   - unbounded request parsing, connections, offers, and uploads;
   - data backup, key storage, and privacy implications.
5. **Make lint a release gate.** Resolve all errors and triage the 100 baseline warnings; do not suppress warnings wholesale. Prioritize security, API compatibility, native ABI/16 KB support, package visibility, target SDK, and genuinely unused resources/dependencies.

**Exit criteria:** fresh clone can assemble a debug APK without private files; unit tests pass; lint has zero errors; security review signs off on protocol and Web Share; API 26, 29, and 33+ smoke tests pass.

## P1 — Correct transfer lifecycle and outcomes

1. **Session-scoped state:** replace the single active-transfer model and global send pause/cancel flags with per-session jobs, controls, progress, and terminal state. If multi-peer state is not ready, serialize sends and describe multi-peer sending as experimental.
2. **Honest completion states:** distinguish user cancellation, transport failure, full completion, and partial success. Persist per-file outcome and actionable failure reason.
3. **Safe destination writes:** fail when output streams are null; write to a temporary destination, flush/close, verify byte count and hash, then expose the completed file. Clean incomplete files on failure.
4. **Process/lifecycle recovery:** document what can and cannot resume. Add cleanup for stale history and staging files. Make foreground-service startup failures visible and ensure wake/Wi-Fi locks are held only while needed.
5. **Bounded protocol server:** cap request-line/header lengths, header count, body sizes, simultaneous sockets, queued offers, and upload volume. Add idle deadlines and deterministic shutdown for every socket/job.
6. **Protocol test seam:** isolate parsing, authentication, session state, and storage commits behind testable components. Add tests for malformed inputs, cancellation at every phase, interrupted reads, duplicate/replayed requests, and partial file writes.

**Exit criteria:** deterministic tests cover send, receive, cancel, pause/resume, reconnect, partial failure, process death, and storage errors; a failed transfer never appears successful.

## P2 — Improve cross-device connection reliability

1. **Capability negotiation:** discover available transport modes and capabilities per device. Prefer Wi-Fi Direct where supported; fall back to auto-band, LocalOnlyHotspot, or same-LAN transfer with explicit consent and useful error messages.
2. **Measure actual link properties:** report actual frequency/band only after association, when available. Distinguish “requested 5 GHz” from “confirmed 5 GHz.” Do not promise 5 GHz on API levels or hardware where Android cannot select or report it.
3. **One network owner and one cleanup path:** model host/join lifecycles as cancellable states; close reservations, callbacks, network bindings, sockets, and multicast locks exactly once. Make repeated start/stop and navigation transitions idempotent.
4. **OEM resilience:** test Wi-Fi enabled/disabled, mobile data, VPN, captive portal, hotspot/tethering conflict, location services, permission revocation, network switch, screen-off, battery saver, and app backgrounding.
5. **Connection diagnostics:** provide an opt-in, redacted diagnostic bundle with device/build/API, permission state, selected link mode, measured band, failure stage, timings, and app logs. Exclude file contents, names, credentials, QR payloads, and certificate/private-key material by default.

**Exit criteria:** every unsupported or denied path has a recoverable UI state; no blank QR or indefinite spinner; the receiver and sender can retry without restarting the app.

## P3 — Performance, native strategy, and product completeness

1. **Hash while streaming:** avoid a full pre-read of each source file; maintain integrity across resumable segments with a documented hash model. Benchmark checksum CPU and I/O cost against verified bytes.
2. **Benchmark before changing transport:** compare the active Kotlin/TLS path with Rust/QUIC only on identical devices and files. Measure throughput, first-byte delay, CPU, memory, battery, thermal throttling, and error rate. Keep only one supported engine unless a measured use case justifies both.
3. **Native packaging:** if Rust remains, support every declared ABI, API floor, Android 16 KB page-size requirements, and clean fallback when the native library is unavailable. Avoid initializing unused native code on app startup.
4. **Finish user settings:** wire Transfer Mode, Fast Link, Ask Before Accept, and language options to visible controls, or remove the settings and README claims. Make auto-accept disabled by default and explain its security trade-off.
5. **Accessibility/adaptive UX:** test large fonts, screen readers, keyboard navigation, landscape, compact/large screens, and dialogs under permission denial or network loss.
6. **Release engineering:** set release versioning, reproducible CI checks, dependency update policy, software-bill-of-materials/license review, privacy/data-safety declarations, and staged rollout monitoring.

**Exit criteria:** performance claims are backed by repeatable device benchmarks and the release checklist is complete.

## Feature candidates after stability

Prioritize by user evidence; these are not prerequisites for fixing current reliability:

- queue and resume transfers across app restarts with a visible recovery decision;
- pause/resume per file and clear partial-transfer reporting;
- optional encrypted, expiring browser share sessions with upload and download permission separated;
- actual link diagnostics (band/frequency, RSSI/link speed when available, fallback reason);
- verified multi-device send with per-recipient progress and cancellation;
- searchable history with privacy-conscious retention/export controls;
- localization and accessible, adaptive layouts.

Do not add parallelism, compression, or a new transport protocol before baselining CPU, thermal limits, battery use, and single-transfer throughput on representative phones.
