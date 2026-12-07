# 01. Source audit and prioritized defects

Reviewed revision: bcf954571408980e58268f2c2a1a8a7961e3bb04  
Evidence: static source inspection. Runtime severity still requires logs and testing.

## P0. Fix before public or business release

### A1. TLS certificate pinning fails open

File: app/src/main/java/com/example/core/network/NetworkUtils.kt  
Class: TlsIdentityManager  
Function: createPinnedClientSslContext

The trust manager returns a match when the expected fingerprint is blank. It also permits any non-empty prefix length. A peer with missing metadata can therefore bypass the intended identity check. The normal NSD advertisement deliberately truncates its fingerprint to 16 hexadecimal characters, which is only a short prefix of the full SHA-256 value.

Correction:
- Require a canonical 64-character hexadecimal SHA-256 fingerprint on authenticated transfer paths.
- Reject empty, malformed and short fingerprints. Do not silently downgrade.
- Version the discovery payload and support migration without weakening the new protocol.
- Avoid logging fingerprints together with sensitive QR contents.
- Add tests for empty pin, malformed pin, short pin, correct pin and wrong pin.

### A2. Session control is not authenticated

File: app/src/main/java/com/example/core/network/TransferProtocol.kt  
Function: handleControlPost

Unlike offsets, file upload and completion handlers, this endpoint does not call validateSession. It accepts parsed pause, resume or cancel actions, changes state if a session ID exists, invokes the remote-control callback and returns success even when the action is invalid or the session does not exist.

Correction:
- Validate the session token before changing state.
- Require the session to exist and be active.
- Accept only pause, resume and cancel.
- Return 401 or 403 for unauthenticated requests, 404 for unknown sessions and 400 for invalid actions.
- Check that the requested action is valid for the session direction and current state.
- Test every action with correct token, missing token, wrong token and unknown session ID.

### A3. Web Share exposes unbounded cleartext upload

Files: AndroidManifest.xml and core/network/WebShareServer.kt

The app allows cleartext traffic globally. WebShare uses plain HTTP and supports POST uploads to public Downloads/TurboSend. The upload path accepts arbitrary Content-Length values, has no maximum file size, does not ensure that the entire body arrived, and still returns success after an early EOF. Browser approval is tied to a remote IP address and has no short-lived session secret. Any device able to reach the endpoint can consume storage after the IP has been approved.

Correction:
- Disable Web Drop uploads until the endpoint is fully secured.
- Bind the server only to the intended interface where Android supports that route, not indiscriminately to all interfaces.
- Require a random, single-session secret displayed or confirmed by the phone owner.
- Add maximum upload bytes, maximum concurrent clients, request deadlines, per-client rate limits and free-space checks.
- Stream to a temporary file, confirm exact byte count, validate checksum, then atomically commit.
- Delete partial files on failure. Never return success for a short body.
- Prefer HTTPS with an authenticated session. Do not treat a local subnet as a trust boundary.
- Replace global cleartext permission with a restrictive network security configuration. Raw sockets must still be secured in the server itself.

## P1. Correctness and crash risks

### A4. HTTP request parsing is unbounded

File: core/network/TransferProtocol.kt

readAsciiLine builds a StringBuilder until a line-ending or socket timeout. Header count, line length and aggregate header size are not capped. A client can hold a connection open or send a very large header line. The accept loop launches work for each socket without an explicit concurrency cap. WebShare has similar unbounded request-line/header parsing and concurrent connections.

Correction:
- Enforce request-line and header-line limits, for example 8 KiB per line, a 32 KiB total header budget and a fixed maximum header count.
- Add a total request deadline, maximum concurrent sockets and bounded worker pool.
- Close malformed or slow connections and return a bounded error response.
- Prefer a maintained HTTP server implementation if the protocol can support it.

### A5. Partial receive can be reported as successful

File: core/network/TransferProtocol.kt  
Function: handleFilePut

When input.read returns zero or EOF before contentLength bytes arrive, the loop breaks and the handler can still send HTTP 200 with the current offset. It does not require the resulting staged file to equal the declared manifest size before completion. Content-Range start defaults to zero when absent or malformed, and arithmetic checks can overflow.

Correction:
- Require a valid Content-Range for every chunk, including start, end and total.
- Reject missing or malformed range headers instead of silently treating them as offset zero.
- Use overflow-safe range validation.
- Count bytes read and return an error unless the complete declared body has arrived.
- Before commit, require exact file length, complete ranges and the expected checksum.
- Make retries idempotent. Never mark a partial write complete.

### A6. Multi-recipient transfer state is shared

File: core/data/TransferCoordinator.kt

sendFilesToPeers starts multiple send jobs, but the app uses one _activeTransfer flow and shared sendPaused, sendCancelled, activeSendPeer, activeSendClient and activeSendToken fields. Starting a second accepted transfer can overwrite the first recipient's state. Progress updates identify a file by index but do not always verify the session ID. The foreground service watches one active state, so one recipient finishing can stop service monitoring while another is active.

Correction:
- Use a TransferSession object per session ID. Keep progress, pause state, cancellation state, peer, client, token and job inside that object.
- Store active sessions in a map keyed by session ID and expose a combined UI state.
- Scope progress updates and controls to the owning session.
- If true concurrent multi-recipient delivery is not a release requirement, serialize transfers and remove misleading concurrent/full-speed claims until the per-session design passes tests.

### A7. Transfer status can be wrong

File: core/data/TransferCoordinator.kt  
Functions: executeSendLoop, cancelActiveTransfer

User cancellation can be persisted as Failed. If some files complete and another file fails, the final state can still become Completed. This misrepresents partial delivery and makes history unreliable.

Correction:
- Model Completed, PartiallyCompleted, Failed and Cancelled outcomes explicitly.
- Persist the per-file final state and a session summary derived from all files.
- Never display a full success state while any required file failed.
- Ensure service notifications and history use the same final state.

### A8. Temporary network binding can disrupt unrelated traffic

File: core/network/DirectLinkManager.kt  
Function: joinGroup and releaseJoin

Android 10+ joins with WifiNetworkSpecifier and uses ConnectivityManager.bindProcessToNetwork. This changes routing for all process traffic. Cleanup calls bindProcessToNetwork(null), but lifecycle changes, concurrent operations and network loss can still interfere with other requests.

Correction:
- Keep the Network returned by onAvailable and pass its socket factory to the client used for the P2P endpoint.
- Route the P2P connection explicitly instead of globally binding the entire process where possible.
- Cancel timeouts and unregister callbacks on every termination path.
- Distinguish user denial, unsupported band, network lost, wrong credentials and endpoint unreachable.

### A9. Network assumptions are not verified

Files: core/network/DirectLinkManager.kt and NetworkUtils.kt

The code can fall back to the first matching interface address or a hardcoded IP. It can label a group as 5 GHz because that band was requested, not because the live network frequency was verified. LocalOnlyHotspot fallback does not guarantee 5 GHz. Interface names differ by OEM and Android build.

Correction:
- Build QR content only after the actual server is listening and a usable IP is confirmed on the active transfer network.
- Read actual connection/link information where supported and display 5 GHz only when measured.
- Distinguish “5 GHz requested”, “5 GHz confirmed”, “automatic band” and “hotspot fallback”.
- If the link cannot be identified, do not show a QR with guessed values.
- Do not start LocalOnlyHotspot while a P2P group may still be active. Remove and confirm group cleanup before fallback.

### A10. LocalOnlyHotspot reservation can leak on an error

File: core/network/DirectLinkManager.kt  
Function: startLocalOnlyHotspot

If the hotspot starts but its credentials are unreadable, failHost updates state without closing the newly returned reservation. That can leave network resources active after the UI displays an error.

Correction:
- Close the reservation on every validation or startup failure.
- Make shutdown idempotent.
- Use one state-machine cleanup path for stale callbacks, screen exit, retry, service stop and errors.

### A11. The scanner logs live QR contents

File: core/ui/components/QrScannerView.kt

The scanner logs the full decoded QR string. The QR contains the network SSID, passphrase, IP, port, and certificate fingerprint. Debug logs may persist in logcat or diagnostic reports.

Correction:
- Never log QR payloads, passwords, session tokens or raw file paths.
- Log a generated correlation ID, state transition, sanitized error category and elapsed time instead.
- Disable verbose network logs in release builds.

### A12. Foreground service timeout handling is missing

File: service/TransferService.kt

The service uses foregroundServiceType=dataSync but does not implement Service.onTimeout. Android 15 and later limit dataSync foreground services to six hours in a rolling 24-hour period when the app runs in the background. A sustained transfer can hit this rule and lead to an exception if the service fails to stop promptly.

Correction:
- Implement onTimeout on supported SDK levels and promptly stop or safely transition the transfer.
- Persist resumable state before stopping.
- Show a clear interruption reason and a resume action.
- Test after the app spends a long period in the background.

Reference: https://developer.android.com/develop/background-work/services/fgs/timeout

## P2. Performance and maintenance

### A13. Hashing requires a full extra read

File: core/network/TransferProtocol.kt  
Function: streamFile and handleCompletePost

The sender hashes an entire source file before streaming. It then reads the file again to send it. The receiver hashes the completed staged file again. Large files therefore incur extra full-file IO and delay before progress starts.

Correction:
- Hash bytes while reading the sender stream.
- Hash bytes as they reach the receiver.
- Preserve end-to-end SHA-256 verification and resumable range semantics.
- For resumed transfers, persist and validate per-chunk hashes or recompute the final hash safely.

### A14. Unknown file sizes are represented as zero

File: core/data/LocalItemRepository.kt  
Function: resolveContentUri

When a content provider cannot return a file size, the item can retain size zero. The sender calculates Content-Length and stream boundaries from this value, which can make valid provider URIs fail or transfer incorrectly.

Correction:
- Represent size as known or unknown rather than silently substituting zero.
- Stage unknown-length provider content to app-private storage first, or implement a protocol that supports chunked length negotiation.
- Check that the source still exists and remains readable before beginning a transfer.

### A15. UI work can grow with selected-item count

Files: feature/send/SendScreens.kt and TurboSendViewModel.kt

Some selected-item views use a scrollable Column and create a row for every selected item. Large folders and bulk selections can create excessive Compose work. Repeated app icon rasterization also needs profiling.

Correction:
- Use LazyColumn or LazyVerticalGrid with stable keys.
- Load icons and metadata off the main thread and cache them.
- Put limits and clear feedback on enormous selections.
- Use macrobenchmarks and Android vitals to detect frame stalls.

### A16. Native library footprint and ABI support are unclear

Files: RustTransferBridge.kt and app/src/main/jniLibs/arm64-v8a/libtransfer_ffi.so

The application loads the Rust bridge during application startup, but the current transfer coordinator path uses the Kotlin transfer protocol and no exercised QUIC bridge path was found in the reviewed flow. The repository includes only an arm64-v8a shared library.

Correction:
- Decide which transfer engine is authoritative.
- Remove unused bridge startup and binaries if QUIC is not used.
- If retained, support each intended ABI, test library load failures, and expose a clear fallback.
- Measure APK size, cold-start time and crash-free sessions before and after.

## Build and release risks

- Release builds depend on external signing configuration. Confirm the upload keystore and credentials exist only in secure CI secrets.
- Minification is disabled for release. Enable R8 only after native/serialization keep rules and release tests pass.
- The declared dependency versions should be checked with Gradle dependency insight, vulnerability scanning and a clean build, not updated blindly.
- No CI workflow or end-to-end device transfer test was found in the reviewed repository tree.
- No claim of a successful build is made by this audit.
