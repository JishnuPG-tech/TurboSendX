# 09. Implementation brief for a coding agent

You are the implementation agent for TurboSendX, a Kotlin and Jetpack Compose Android file-transfer app using Wi-Fi Direct, local hotspot fallback, mDNS discovery and a custom TLS transfer protocol.

Current baseline revision: bcf954571408980e58268f2c2a1a8a7961e3bb04.

The user has reported whole-device reboot on a OnePlus phone and app ANR/close behavior on a POCO phone. These failures are not explained by source inspection alone. Do not invent a root cause. Improve instrumentation and reproduce the failures safely.

## Rules

1. Read the current source before changing it. Do not trust old Fix documents without checking current implementation.
2. Do not rewrite the whole app or replace Jetpack Compose.
3. Do not change the package ID, keystore, signing setup, or unrelated visual design without a demonstrated requirement.
4. Do not add cloud services or online dependencies to the transfer path.
5. Do not weaken TLS checks or silently downgrade from a failed direct connection.
6. Do not claim the app is bug-free or supports every Android device.
7. Do not log QR contents, passwords, tokens, complete local paths or file content.
8. Make small commits with tests. Do not modify the same networking/session API from multiple agents without coordination.

## Implementation order

### Stage 1: Security blockers
- Make TLS fingerprint validation fail closed.
- Authenticate hello and every state-changing session endpoint.
- Enforce session token checks for pause/resume/cancel.
- Disable Web Drop uploads until they have authentication, strict limits, exact body-length checking and safe file commit.
- Remove global cleartext allowance.
- Bound HTTP headers, request lines, request sizes, concurrent connections and deadlines.
- Remove raw QR logging.
- Add unit and protocol regression tests.

### Stage 2: Transfer integrity
- Strictly validate Content-Range and manifest sizes with overflow-safe arithmetic.
- Return failure for early EOF and partial writes.
- Require exact staged file length and matching SHA-256 before commit.
- Fix SAF/MediaStore commit failure handling.
- Clean incomplete destinations and stale staging files.
- Model Completed, PartiallyCompleted, Failed and Cancelled correctly.

### Stage 3: Wi-Fi reliability
- Implement a typed connection state machine.
- Verify the actual network IP and negotiated band before displaying QR.
- Remove hardcoded SSID/password/IP fallbacks.
- Clean up P2P state before hotspot fallback.
- Close reservations and callbacks on every failure.
- Prefer explicit routing using the returned Network instead of process-global binding.
- Add structured, sanitized diagnostics for each transition.

### Stage 4: Concurrency and background work
- Introduce one transfer-session object per session ID.
- Eliminate global per-session pause/cancel/client/peer/token state.
- If independent concurrent recipients cannot be implemented safely, serialize them and make the UI match.
- Ensure the foreground service stays alive while any active transfer requires it.
- Implement Android 15+ dataSync onTimeout behavior and recovery.
- State the precise process-death/resume guarantee.

### Stage 5: Performance and UX
- Hash during streaming without weakening final verification.
- Use lazy Compose lists and cache file metadata/icons.
- Handle unknown-sized content URIs.
- Decide whether the Rust QUIC bridge is used; remove unused code or test and support it.
- Add a safe connection diagnostics screen, accessible errors and useful retry actions.

## Acceptance criteria

- Clean debug and release build through CI.
- Unit tests, protocol tests and Android lint pass.
- Missing/wrong fingerprint is rejected.
- Missing/wrong session token cannot change session state.
- Oversized headers, request bodies, ranges or uploads are rejected without ANR, crash or disk exhaustion.
- Truncated files are never reported complete.
- Received SHA-256 matches the source after transfer.
- Cancellation and failure have correct final states and history.
- One receiver cannot alter another receiver's progress or session.
- QR is never shown with guessed IP/SSID/password.
- 5 GHz is labelled confirmed only when observed.
- P2P and hotspot resources are closed after success, cancellation, failure or retry.
- No secrets appear in logs.
- Test evidence covers the OnePlus Nord CE 2 Lite 5G and the exact affected POCO device, plus a reference device.
- If a whole-device reboot persists, provide bugreport/log evidence and pause the affected mode until the Wi-Fi driver or OEM-specific trigger is understood.

## Final report format

For each changed file, report:
- Defect addressed.
- Root cause confirmed or suspected, and evidence.
- Fix summary.
- Tests added and commands executed.
- Tests not run and why.
- Remaining risks and device-specific results.
