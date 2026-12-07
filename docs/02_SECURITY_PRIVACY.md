# 02. Security and privacy requirements

## Threat model

TurboSendX is a local-network file-transfer app. A nearby device can potentially join the same Wi-Fi network or hotspot. Do not assume that local network access means a peer is trusted. Security must protect file contents, session control, destination paths, storage capacity, and user consent.

## P0. Required before release

### 1. Make TLS pinning fail closed

The current pinning code accepts an empty expected fingerprint and supports any prefix length. The NSD service advertises a 16-character prefix. Use a canonical full SHA-256 fingerprint for authenticated sessions and reject missing or malformed values. If older advertisements need a compatibility path, isolate it behind an explicit protocol version and never silently downgrade a QR transfer.

Test:
- Correct 64-hex fingerprint succeeds.
- Wrong fingerprint fails before sending an offer or file.
- Empty, 8-character, 16-character, non-hex and whitespace fingerprints fail.
- Certificate replacement requires an explicit, user-visible trust reset or new pairing.

### 2. Authenticate every state-changing protocol endpoint

Every endpoint that changes session state must verify a session token or pairing credential. In the current code, file chunks, offsets and completion validate a token, while the control endpoint does not. The hello endpoint also accepts a self-declared peer fingerprint and token without validating the token.

Use a protocol state machine:
1. Pairing request must be connected to a short-lived QR or approved discovery session.
2. Receiver sees an offer and explicitly accepts or declines.
3. Acceptance creates a cryptographically random session ID and token with bounded lifetime.
4. Every session read/write/control request requires that token.
5. Tokens are invalidated on completion, cancellation, expiration, or peer disconnect.
6. Unknown actions and invalid state transitions are rejected.

Use at least 128 bits of randomness for pairing/session secrets. Keep tokens out of URLs, notifications and logs. Store them only in memory unless resumable state needs protected persistence.

### 3. Lock down Web Share and Web Drop

WebShareServer uses plain HTTP, requests approval by IP and accepts browser uploads. This creates exposure to interception, upload abuse and disk exhaustion on a shared network.

Release-safe options:
- Remove the upload endpoint until the secure design is complete.
- Make upload opt-in for each Web Share session.
- Create a fresh, high-entropy session secret and require it for browser requests.
- Show the current session URL and a stop/revoke control on the phone.
- Enforce maximum upload size, clients, concurrency, request duration and daily/session bytes.
- Validate the complete request body and reject unexpected methods, query keys and content types.
- Write to an app-private temporary file, verify length/checksum and atomically commit.
- Remove temporary files after failure, cancellation, timeout or session expiry.
- Expire client approvals and do not use IP address alone as identity.
- Explain clearly that devices on the local network may see or access the service.

### 4. Remove global cleartext permission

Manifest currently declares usesCleartextTraffic=true. Remove this app-wide allowance. Configure any unavoidable cleartext exception narrowly, but prefer HTTPS for all transfer/control paths. A network security configuration controls Android-managed networking; raw ServerSocket code still needs its own protocol protections.

Reference: https://developer.android.com/privacy-and-security/security-config

### 5. Eliminate sensitive logging

QrScannerView logs the complete decoded QR. Remove it. Also avoid logging file names, local paths, full peer fingerprint, passphrases, token values or raw protocol bodies. Release logs should use sanitized event codes and opaque correlation IDs.

Create a release logging policy:
- Error category and state transition only.
- No secrets or user-selected file content.
- Debug-only verbose logs behind a compile-time build flag.
- A redaction test that inspects representative logs.

## Resource-exhaustion protection

The raw HTTP server needs hard limits before it is trusted on an open local network.

Recommended starting limits, adjustable after profiling:
- Request line: 8 KiB maximum.
- Each header: 8 KiB maximum.
- Aggregate headers: 32 KiB maximum.
- Header count: 64 maximum.
- JSON body for hello/control: 4 KiB maximum.
- Offer JSON body: 1 MiB maximum.
- File count per offer: 500 maximum initially.
- Concurrent protocol sockets: 4 to 8, configured centrally.
- Pending offers: 20 maximum per device.
- Active sessions: 2 per device until concurrent sessions are fully implemented.
- Header deadline: 10 seconds.
- Idle body timeout: 30 seconds, with an overall transfer deadline and cancellation.
- Web Drop maximum bytes: configurable and shown before starting.
- Rate limits: bounded maps with cleanup, not maps that grow forever.

Limits must return explicit 4xx status codes and must not crash the process.

## File and storage integrity

- Treat filenames, MIME types, file counts, lengths, range headers and peer metadata as untrusted input.
- Sanitize path components at the final storage boundary, not only when the manifest is parsed.
- Reject absolute paths, traversal, NUL characters, reserved names and oversized names.
- Validate Content-Range start, end and total with overflow-safe arithmetic.
- Require the exact declared body length and final file length.
- Check available space conservatively. Do not treat a storage-query error as unlimited space.
- Use a temporary destination and promote only after successful copy and checksum verification.
- If writing through SAF or MediaStore fails, remove incomplete records/files and return a failure.
- Prevent duplicate requests from overwriting an existing file without user consent.
- Clean orphaned partial files with an age and session-state policy.

## Secrets and key storage

TlsIdentityManager stores a PKCS12 file with a password embedded in source. The app sandbox limits access but the password is not a secret against someone who can inspect the APK. Consider generating/keeping the private key with Android Keystore if compatible with the certificate workflow. Do not back up identity keys or transfer tokens as ordinary settings.

The existing backup rules exclude tls_identity.p12. Keep that exclusion. Review any future export, device migration or backup feature before launch.

## Privacy and consent

- Keep Receive consent enabled by default.
- Make auto-accept visibly opt-in and explain its risk.
- Show sender name, file count, total size and the save destination before acceptance.
- Never silently install received APKs. Let Android's package installer and its user consent flow handle installation.
- Provide a one-tap way to stop discovery, revoke Web Share and close the direct link.
- Do not collect network identifiers or file history outside the device without an explicit product reason and clear consent.
