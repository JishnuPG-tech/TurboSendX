# TurboSendX production readiness audit

Audit date: 7 December 2026  
Repository: JishnuPG-tech/TurboSendX  
Reviewed revision: bcf954571408980e58268f2c2a1a8a7961e3bb04

## Purpose

These documents define the work required to make TurboSendX a reliable local file-transfer app across Android vendors. The current app is not yet production-ready. Fix security and correctness before tuning throughput or adding more features.

This is a static source audit. The repository was inspected through GitHub. The APK was not built or run in this review, and no OnePlus or POCO bugreport or ANR trace was supplied. Findings are labelled by evidence level. Do not treat a suspected vendor Wi-Fi firmware crash as a proven code-level root cause.

## Start here

1. [Source audit](01_SOURCE_AUDIT.md) records the current code risks and recommended corrections.
2. [Security and privacy](02_SECURITY_PRIVACY.md) covers authentication, TLS pinning, local HTTP, data handling and resource exhaustion.
3. [Wi-Fi Direct compatibility](03_WIFI_DIRECT_COMPATIBILITY.md) defines connection lifecycle and device fallback requirements.
4. [Transfer engine](04_TRANSFER_ENGINE.md) defines protocol correctness, resumability, and performance changes.
5. [Test plan and device diagnostics](05_TEST_AND_DIAGNOSTICS.md) provides repeatable tests and commands for OnePlus and POCO.
6. [Remediation roadmap](06_REMEDIATION_ROADMAP.md) orders implementation work by risk.
7. [Product upgrades](07_PRODUCT_FEATURES.md) separates useful future features from stability work.
8. [Release gate](08_RELEASE_GATE.md) defines required build, security, performance and device gates.
9. [Implementation agent prompt](09_AGENT_IMPLEMENTATION_PROMPT.md) gives a coding agent one bounded implementation brief.

## Highest-priority findings

| Priority | Finding | Required action |
|---|---|---|
| P0 | TLS pinning accepts an empty expected fingerprint and accepts prefixes | Fail closed and validate the complete fingerprint |
| P0 | The control endpoint changes session state without checking its token | Authenticate every control request and validate its action and session |
| P0 | Browser Web Share uses cleartext HTTP and has an unauthenticated, unbounded upload path | Disable uploads until hardened, or add explicit session authorization, byte limits, safe storage and exact length checks |
| P1 | Raw HTTP parsing does not cap request/header lines and aggregate header bytes | Replace it with a bounded parser or a maintained server library |
| P1 | The receive path can report a successful write after an early input EOF | Enforce exact byte count, full-file size and Content-Range validation |
| P1 | Multi-receiver transfers share one active-transfer state and pause/cancel flags | Use independent per-session state or serialize recipients |
| P1 | The receiver uses a process-wide network bind for a temporary Wi-Fi network | Prefer explicit Network/socket routing and reliably restore network state |
| P1 | Wi-Fi Direct and hotspot fallback are based partly on guessed interface names and assumed IPs | Confirm the live network, owner IP and negotiated band before showing a QR |
| P1 | The app has only narrow unit tests and no automated device-transfer matrix | Add protocol, permission, lifecycle and vendor-device tests |
| P2 | Large files are hashed in a complete pre-pass before sending | Hash while streaming and preserve checksum verification |
| P2 | Selected items are rendered in scrollable Columns in some screens | Use lazy lists and bounded work for large selections |
| P2 | Native transfer library is packaged as arm64 only and is loaded on app startup | Remove it if unused or define supported ABIs and an exercised fallback |

## What this audit does not claim

- It does not claim the app was compiled, installed, benchmarked or penetrated.
- It does not claim a single proven reason for the OnePlus reboot or POCO ANR.
- It does not guarantee a bug-free app on every Android device. Wi-Fi Direct behavior depends on hardware, firmware, Android version, region and concurrent Wi-Fi use.
- It does not recommend shipping with security warnings dismissed. Every P0 and P1 item must be fixed and tested before production release.

## Android platform references

- [Wi-Fi Direct overview](https://developer.android.com/develop/connectivity/wifi/wifip2p)
- [Wi-Fi Direct connection guide](https://developer.android.com/develop/connectivity/wifi/wifi-direct)
- [Foreground-service timeout requirements](https://developer.android.com/develop/background-work/services/fgs/timeout)
- [Local network permission and Android 17](https://developer.android.com/privacy-and-security/local-network-permission)
- [Network security configuration](https://developer.android.com/privacy-and-security/security-config)
