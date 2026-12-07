# TurboSend

**TurboSend** is a high-speed, offline-first local network file sharing Android app built with **Jetpack Compose**, **Material 3**, **Ktor/OkHttp**, **NSD (mDNS)**, and **Wi-Fi Direct / 5GHz Hotspot** support.

## Features

- **Zero-Internet Local Transfers**: Share files, media, folders, and installed APKs over local Wi-Fi, Wi-Fi Direct, or a LocalOnlyHotspot fallback; 5 GHz is attempted only when supported.
- **Smart Discovery**:
  - Senders only see active receivers currently listening on the Receive screen.
  - Receivers see nearby active senders with file counts and one-tap connect.
- **Experimental Multi-Receiver Send**: A parallel send path is present but is not yet production-validated; see the audit and remediation roadmap.
- **Receiver Consent**: Prompts receivers to accept or decline incoming transfers before streaming begins.
- **Foreground Transfer Notifications**: Live progress notifications in the Android notification bar for both sending and receiving.
- **Modern UI & Customization**:
  - Anthropic-inspired warm Ivory / Slate Dark theme with Light, Dark, and System modes.
  - Custom username/profile and save-folder selection.
  - Full-screen APK selector with real app icons and multi-select support.

## Tech Stack

- **UI**: Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Networking & Discovery**: Android `NsdManager` (`_turbosend._tcp.`), OkHttp, TLS/HTTPS with certificate fingerprint verification, Wi-Fi Direct / LocalOnlyHotspot (5 GHz when supported; not guaranteed)
- **Persistence**: Jetpack DataStore Preferences
- **Background Execution**: Android Foreground Service (`TransferService`)

## Engineering audit

The current Android/OEM compatibility, security, remediation, device-QA, and release-readiness findings are documented in:

- [Project audit](docs/PROJECT_AUDIT.md)
- [Remediation roadmap](docs/REMEDIATION_ROADMAP.md)
- [Device QA and release plan](docs/DEVICE_QA_AND_RELEASE_PLAN.md)

## Developer

- **Name**: Jishnu P G
- **GitHub**: [@JishnuPG-tech](https://github.com/JishnuPG-tech)
- **Email**: jishnupg2005@gmail.com

## License

This project is licensed under the **Apache License 2.0** — see the [LICENSE](LICENSE) file for details.
