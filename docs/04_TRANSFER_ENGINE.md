# 04. Transfer protocol and performance design

## Protocol invariants

A production transfer engine must preserve these invariants across phone disconnects, process death, low storage and user cancellation.

1. Every offer has a bounded manifest.
2. The receiver has to approve the offer unless the user explicitly enabled auto-accept.
3. Every session has a fresh ID and cryptographically random secret.
4. Every state-changing request authenticates the same session.
5. Each file has a declared name, MIME type, total length and digest or verifiable chunk structure.
6. The receiver acknowledges only bytes written and synchronized successfully.
7. A file is marked complete only after expected length and checksum match.
8. A session is completed only if every required file completed successfully.
9. Cancellation is distinct from network failure.
10. Cleanup removes expired offers, completed staging files and abandoned temporary files.

## Correct file-range semantics

The current implementation parses Content-Range but defaults malformed or missing range to zero. It also uses arithmetic that should be hardened for overflow, and can return success after receiving less data than Content-Length.

The corrected request validation should:
- Require start, end and total.
- Require 0 <= start <= end < total for non-empty chunks.
- Check all addition/subtraction with overflow-safe operations.
- Require the declared total to match the manifest's file size.
- Require the HTTP body byte count to equal end - start + 1.
- Reject chunks outside the current session or file index.
- Validate ranges against the already-committed offset and define whether overlapping ranges are allowed.
- Return a failure if a read ends early.
- Before final commit, require the staged file to have exactly the expected total bytes and pass checksum verification.

Handle a zero-byte file as a separate, tested case rather than generating a nonsensical byte range.

## Bounded parser and socket lifecycle

Both TransferProtocolServer and WebShareServer implement custom HTTP parsing. Add strict request/header limits and bounded concurrency or replace the parser. Never use an unbounded line read on an untrusted socket.

Every accepted socket should have:
- A connection deadline.
- A bounded header-read deadline.
- An idle body timeout.
- A maximum body size before allocation or writing.
- One well-defined owner and guaranteed close.
- A cancellation path that interrupts file IO or closes the socket.
- A bounded worker count and active connection count.

Avoid blocking Thread.sleep loops in network handlers for pause. Prefer cancellable flow/semaphore signaling so paused sessions do not occupy a worker indefinitely.

## Session and offer lifecycle

Offers, sessions, rate-limit entries and partial files are stored largely in memory. The server does not currently establish a robust cleanup policy for every completion, cancellation, expiration or process death.

Implement:
- Offer expiry and deletion after acceptance/decline/timeout.
- Session expiry, terminal state and cleanup.
- Max pending offers and active sessions per device.
- Periodic cleanup of stale in-memory entries.
- Age-limited staging-directory cleanup on startup.
- Resume metadata persisted only when needed, with integrity checks.
- Clear handling for process death and device reboot.
- A durable transfer journal if cross-process resume is a product promise.

Do not advertise full process-death resume until the on-disk staging file, manifest, offset and session identity survive and are revalidated after restart.

## Storage commit sequence

For MediaStore and SAF destinations:
1. Write to a temporary staging file.
2. Verify exact size and checksum.
3. Create/open the final destination.
4. Check that the output stream exists.
5. Copy all bytes and verify the copy count.
6. Flush and close.
7. Finalize MediaStore IS_PENDING only after successful copy.
8. Delete the final record/file if commit fails.
9. Report completion only after success is confirmed.

The current code can return a URI from the SAF path even when openOutputStream returns null. The MediaStore path can publish a pending record even if the output stream was unavailable or the copy failed. Make these paths fail closed.

## Speed work after correctness fixes

### Remove the extra full read

The sender's streamFile hashes the complete source before streaming, then reads it again to transfer. The receiver hashes the completed staging file. Large files pay for multiple whole-file reads.

Hash bytes as they stream. Preserve integrity checking. For resume, store chunk hashes or calculate a final hash after the completed file is assembled. Benchmark before and after on the same file and devices.

### Tune concurrency from measurements

Do not assume more parallel streams always improve speed. Wi-Fi radio, CPU, thermal limits and storage determine throughput. Start with one file stream, then test 2 and 4 streams for multiple files. Apply per-device limits based on errors, memory and thermal state.

### Use adaptive buffers and backpressure

Measure 256 KiB, 512 KiB and 1 MiB buffers. Avoid holding entire files or duplicated buffers in memory. Ensure progress notifications and Compose state update at a bounded rate. The network writer should not produce faster than the receiver can consume.

### Verify throughput honestly

Report bytes per second using the delta of successful payload bytes over a measured interval. Distinguish file-read speed from network send speed. Show actual link band and mode separately from theoretical maximum rate. Do not present synthetic rates or include pre-hashing time as active send speed without explanation.

### Clarify which transfer engine is used

The app contains a Rust QUIC bridge and an arm64-v8a native library, but the reviewed active coordinator path uses the Kotlin HTTPS protocol and no exercised QUIC transfer path was found. Choose one supported engine. Remove unused native code, or write a separate migration plan with ABI coverage, authentication, resume semantics and benchmark equivalence.
