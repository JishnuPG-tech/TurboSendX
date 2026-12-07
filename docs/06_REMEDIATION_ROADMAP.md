# 06. Remediation roadmap

Do not begin with a UI redesign or a new transport engine. Make the current protocol safe and deterministic first.

## Phase 0. Freeze scope and establish evidence

Deliverables:
- Record the reviewed commit and exact affected OnePlus and POCO system builds.
- Reproduce each reported issue with a one-page test record and log file.
- Add CI clean build, unit test and lint jobs.
- Decide whether the release will support Wi-Fi Direct, local hotspot, same-network discovery or all three.
- Keep a known-good APK and a reversible test build.

Exit criteria:
- Repro steps exist for each reported failure.
- Every test has a unique run ID and device metadata.
- No unexplained whole-device reboot is reproduced repeatedly without a stop-and-investigate rule.

## Phase 1. Security blockers

Implement:
1. Fail-closed TLS fingerprint verification.
2. Session token validation on every control and state-changing endpoint.
3. Pairing token verification on QR-based hello.
4. Disable Web Drop upload until authentication, size caps, request limits and safe file commit are implemented.
5. Remove app-wide cleartext allowance.
6. Remove secrets and complete QR data from logs.
7. Bound raw HTTP parsing, socket count and request deadlines.
8. Add security regression tests.

Exit criteria:
- All tests in section 05.D pass.
- No endpoint accepts an unauthenticated state change.
- Wrong or missing fingerprint cannot fall back to an unpinned connection.

## Phase 2. Transfer correctness

Implement:
1. Strict request and Content-Range validation.
2. Exact byte-count checks on all receive paths.
3. Exact final file length and checksum verification.
4. Safe SAF and MediaStore commit with cleanup after failure.
5. Clear Completed, PartiallyCompleted, Failed and Cancelled states.
6. Correct pause/resume/cancel semantics for send and receive.
7. Bounded offer/session maps and stale staging cleanup.
8. Unknown-length URI handling.

Exit criteria:
- No truncated transfer is reported as completed.
- Every file hash matches.
- Cancelled files do not appear as successful in history.
- Retry cannot overwrite a valid completed file unexpectedly.

## Phase 3. Wi-Fi and lifecycle reliability

Implement:
1. Explicit connection state machine with generation/session guards.
2. No guessed IP/SSID/password.
3. Group cleanup before switching P2P/hotspot modes.
4. Actual band observation and honest labels.
5. Network-specific socket routing.
6. Cleanup on screen exit, activity stop, permission denial, network loss, cancellation and process termination.
7. Typed errors and recovery actions.
8. Runtime permission tests for API 24 through 36 and migration planning for Android 17 target SDK 37.

Exit criteria:
- No repeat system prompts on repeated QR frames.
- No stale callback can revive a stopped session.
- P2P group and local hotspot do not overlap accidentally.
- Actual transfer network and reported transfer mode agree.

## Phase 4. Session architecture and background transfer

Implement:
1. One transfer session model per session ID.
2. Per-session pause, cancel, progress, client and security token.
3. One queue/manager for active sessions.
4. Service behavior that remains active while any session needs it.
5. Foreground service timeout handling and resumable persistence.
6. Explicit semantics for process death, Doze, battery optimization and notification denial.

Exit criteria:
- Concurrent or deliberately serialized multi-recipient behavior is correct.
- One session cannot pause or cancel another.
- Service lifecycle is covered by tests.
- Long transfers stop or resume safely under Android 15+ constraints.

## Phase 5. Performance and polish

Implement:
- Hash streaming and measured buffer tuning.
- Lazy list rendering and cached file metadata/icons.
- Reduce UI update frequency during high-throughput transfers.
- Decide whether to remove or complete Rust QUIC support.
- Add real connection diagnostics.
- Improve accessibility, localized errors and progress feedback.

Exit criteria:
- Benchmarks document before and after results.
- No regression in SHA integrity, resume or memory use.
- The app remains responsive while selecting hundreds of files.

## Phase 6. Release verification

Run all release gates in 08_RELEASE_GATE.md. Ship only after security review, physical device matrix, release signing verification and rollback plan are complete.

## Suggested work-unit split

- Network engineer: Wi-Fi state machine, network routing, cleanup and OEM diagnostics.
- Protocol/security engineer: tokens, bounded HTTP parser, range semantics, upload security and TLS pinning.
- Transfer engine engineer: resumability, hashing, storage commit and session model.
- Android engineer: foreground service, permissions, CameraX lifecycle and UI performance.
- QA engineer: matrix, reproducibility, long-running thermal tests, regression suite.
- Release owner: build signing, dependency audit, versioning and release gate.

Do not allow parallel agents to rewrite the same protocol or session classes without a single agreed API and an integration owner.
