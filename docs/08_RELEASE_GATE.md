# 08. Production release gate

## Release decision

A release candidate must pass every P0 gate and every applicable P1 gate. “Works on my phone” is not a release decision. Record evidence in the release pull request.

## 1. Repository and build

- Clean checkout builds without undocumented local files.
- Debug and release variants have separate signing.
- Release signing uses CI secrets and a controlled keystore. Never commit the keystore or its passwords.
- VersionCode increases for every distributed build.
- Release applicationId is intentional and consistent with the published package.
- Run unit tests, instrumented tests, lint and static analysis.
- Run dependency vulnerability and license checks.
- Inspect final APK contents for secrets, debug-only tools, unused native libraries and supported ABI coverage.
- Enable R8 only after tests and keep rules pass.
- Publish reproducible build metadata: commit, SDK, JDK, Gradle, dependency lock/resolution, artifact hash and signing certificate fingerprint.

## 2. Security

- Fingerprint verification rejects missing, short and incorrect values.
- All session control endpoints authenticate tokens.
- QR pairing secrets expire and are never logged.
- HTTP parser and socket resource limits are tested.
- Web Drop is disabled or passes all controls in 02_SECURITY_PRIVACY.md.
- Cleartext is disabled by default and not globally allowed.
- File-size/range validation blocks oversized and truncated payloads.
- File checksum and final length are checked before final destination commit.
- Partial files are cleaned according to an age/session policy.
- Backups exclude identity keys and active session secrets.
- Received APKs are treated as untrusted files and are never installed automatically.

## 3. Compatibility

- Physical-device tests pass in both directions on OnePlus and POCO.
- One reference AOSP/Pixel and one other OEM device pass.
- API 24, 29, 33, 35 and 36 behavior is tested in the appropriate physical or emulator environment.
- Permission denial, permission revocation, Wi-Fi disabled, hotspot already active, P2P unsupported and 5 GHz unavailable are tested.
- Android 15+ foreground-service timeout behavior is implemented and tested.
- Target SDK 37 migration includes the Android 17 ACCESS_LOCAL_NETWORK path before raising target SDK.

## 4. Data integrity and reliability

- SHA-256 of every sent file equals the received file.
- Zero-byte files and unknown-size URIs are tested.
- Short body, corrupt body, malformed range, disk full and destination-provider failure never produce false success.
- Repeated sends to the same peer succeed.
- Cancelled sessions stop all associated network and wake resources.
- Process death behavior matches documented resume guarantees.
- Staging files, sessions, offers, sockets and callbacks are cleaned up after terminal states.
- Large multi-file selection does not trigger ANR or excessive memory growth.

## 5. Performance

Set and publish a baseline on the supported device set:
- 100 MB, 1 GB and 5 GB file transfers.
- One file and hundreds of small files.
- Median and worst successful goodput over repeated runs.
- Time to first byte and total time.
- CPU, memory and thermal behavior after 30 minutes.
- Battery usage as an observed value.
- Retry, disconnect, checksum and failed-file count.

Any performance target must be measured on a named device, named Android build and named transfer mode. Do not compare runs with different radio conditions.

## 6. Operations and support

- Production crash and ANR reporting is enabled with privacy-safe redaction.
- A diagnostics export can be shared without passwords, tokens or file names by default.
- Known limitations and unsupported device modes are documented.
- Support workflow asks for device model/build, app version, transfer mode and sanitized diagnostics.
- There is a release rollback path and a previous known-good APK.
- There is a tested procedure to revoke compromised pairing/trust state.

## 7. Required release evidence

Attach to the release record:
- CI run links and clean build output.
- Unit/instrumented test summary.
- Device matrix with both transfer directions.
- Security regression test results.
- Performance report with test conditions.
- APK hash, versionCode and signing certificate fingerprint.
- Known issues list and rollback instructions.
