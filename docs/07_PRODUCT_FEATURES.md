# 07. Product upgrades and feature priorities

Only build features after Phases 1 through 3 of the remediation roadmap pass. Additional features cannot compensate for incorrect transfer states or unsafe local-network endpoints.

## P0. Required product behavior

- Reliable Send and Receive flows with explicit success/failure.
- Receiver consent by default.
- Verified integrity and an accurate file count/size summary.
- No fake QR code or guessed network IP.
- Clean cancellation and automatic resource cleanup.
- Transfer history that reflects partial, cancelled and failed outcomes correctly.
- Device-specific connection diagnostics that hide secrets.
- Clear distinction between 5 GHz confirmed, automatic band and hotspot/Wi-Fi fallback.

## P1. Most useful upgrades

### Robust connection options
- Offer Wi-Fi Direct 5 GHz when supported and confirmed.
- Offer automatic-band P2P when 5 GHz cannot be created.
- Offer same-Wi-Fi transfer when both devices share a LAN.
- Offer LocalOnlyHotspot only after verified P2P teardown.
- Offer an explicit fallback when P2P is not supported.
- Explain whether the current Wi-Fi network may disconnect during a direct transfer.

### Better transfer management
- Resume from validated offsets after a temporary disconnect.
- Retry failed files without retransferring completed files.
- Pause, resume and cancel independently per session.
- Queue multiple recipients safely. Begin with serialized recipients until true concurrency is proven.
- Show actual throughput, bytes done, remaining time, retry count and connection method.
- Verify checksums and show “Verified” after the destination commit succeeds.
- Allow a user to review duplicate filenames and destination behavior.

### Safer device pairing
- Short-lived QR token.
- One-time confirmation before pairing with a new device.
- Optional trusted-device list with explicit revoke controls.
- QR expiry countdown and regenerate action.
- No passwords or tokens in logs or screen-reader announcements.
- Avoid silent auto-accept. Show a clear persistent setting if the user opts in.

### File selection
- Use Android's Storage Access Framework and photo picker.
- Support large selections with lazy rendering.
- Show unknown file size honestly.
- Preserve folder structure when sending folders, or disclose that the current design flattens them.
- Detect content-provider permission loss before transfer starts.
- Show unsupported, unreadable and deleted files before the sender waits for acceptance.

### Diagnostics
- A simple “Connection details” screen: Android version, app version, transfer mode, negotiated band if known, server state, peer state and last sanitized error.
- Copy diagnostics without secrets.
- Show a short support ID matching logs.
- Add an export that excludes file names, passphrases and tokens by default.

## P2. Premium UX improvements

- Clean compact home screen with Send, Receive and recent transfers.
- Visible stage changes: preparing, finding device, waiting for consent, transferring, verifying, saved.
- Progress based on verified bytes and bounded UI refresh frequency.
- Proper empty states, skeleton loading for real wait states and useful retry actions.
- Light, dark and system themes with accessible contrast.
- Material 3 components that respect system font scale, display cutouts, navigation mode and landscape orientation.
- Malayalam and English localization if these are intended user markets.
- TalkBack labels, touch targets, keyboard navigation and reduced motion support.
- Haptic feedback only for meaningful actions.
- Battery and thermal messaging for long transfers, with no performance claims that cannot be verified.

## P3. Optional features

Prioritize after reliability and user research:
- QR pairing from desktop browsers.
- Share-sheet integration for SEND and SEND_MULTIPLE.
- Batch retries.
- Scheduled cleanup for old history and partial files.
- Transfer reports with checksums.
- Optional browser file upload, only after the security design in 02_SECURITY_PRIVACY.md is complete.
- PC companion or local browser receive mode.
- Wi-Fi 6/6E reporting, only when Android exposes accurate link information.
- QUIC/Rust transport as an experimental engine after parity and ABI tests.

## Features to defer

- Cloud accounts, cloud relay, public file links and analytics are not required for offline transfer. They expand privacy, operating-cost and security scope.
- Do not build “unlimited speed” claims.
- Do not offer automatic APK installation.
- Do not promise support for every mobile brand or every 5 GHz channel.
- Do not maintain two active transfer implementations unless each has a tested purpose and a supported migration plan.
