# TurboSend

**TurboSend** is a high-speed, offline-first local network file sharing Android app built with **Jetpack Compose**, **Material 3**, **Ktor/OkHttp**, **NSD (mDNS)**, and **Wi-Fi Direct / 5GHz Hotspot** support.

## Features

- **Zero-Internet Local Transfers**: Share files, media, folders, and installed APKs over local Wi-Fi, 5GHz Hotspot, or Wi-Fi Direct.
- **Smart Discovery**:
  - Senders only see active receivers currently listening on the Receive screen.
  - Receivers see nearby active senders with file counts and one-tap connect.
- **Parallel Multi-Receiver Streaming**: Send the same files to multiple receivers concurrently at full network speed.
- **Receiver Consent**: Prompts receivers to accept or decline incoming transfers before streaming begins.
- **Foreground Transfer Notifications**: Live progress notifications in the Android notification bar for both sending and receiving.
- **Modern UI & Customization**:
  - Anthropic-inspired warm Ivory / Slate Dark theme with Light, Dark, and System modes.
  - Multi-language support, custom username/profile, and save-folder selection.
  - Full-screen APK selector with real app icons and multi-select support.

## Tech Stack

- **UI**: Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Networking & Discovery**: Android `NsdManager` (`_turbosend._tcp.`), OkHttp, TLS/HTTPS with certificate fingerprint verification, Wi-Fi Direct / LocalOnlyHotspot
- **Persistence**: Jetpack DataStore Preferences
- **Background Execution**: Android Foreground Service (`TransferService`)

## Developer

- **Name**: Jishnu P G
- **GitHub**: [@JishnuPG-tech](https://github.com/JishnuPG-tech)
- **Email**: jishnupg2005@gmail.com

## License

This project is licensed under the **Apache License 2.0** — see the [LICENSE](LICENSE) file for details.
