# 04 — Test plan, logcat reference, and upgrades

## A. Logcat reference (after patches 01–03)

```bash
adb logcat -c
adb logcat | grep -E "TurboSendQR|WifiP2p|WifiNetworkFactory|SupplicantP2p"
```

### Sender (Phone A)

| Log line | Meaning | If missing / different |
|---|---|---|
| `createGroup(5GHz) onSuccess -> reading group info` | Group created | `failed: BUSY` → turn off tethering/hotspot, retry. `P2P_UNSUPPORTED` → device can't do P2P; it will use the hotspot fallback |
| `P2P group ready ssid=DIRECT-TS-xxxx ip=192.168.49.1 band=5GHz` | QR is now built | If you only ever see `band=auto`, the chipset/country refused a 5 GHz GO |
| `HOST ERROR: Missing permission …` | Permission not granted | Grant Nearby devices (13+) / Location (≤12) |
| `HOST ERROR: Wi-Fi is turned off` | Wi-Fi off | Turn on Wi-Fi |
| `LocalOnlyHotspot ready ssid=… ip=…` | Fell back to hotspot | Expected only if both P2P attempts failed |
| `offer to … failed: SSLHandshakeException … mismatch` | Pin mismatch | Receiver fp wrong → confirm patch P1 applied on **both** phones |

### Receiver (Phone B)

| Log line | Meaning | If missing / different |
|---|---|---|
| `Decoded QR: {"ssid":"DIRECT-TS-…` | Good QR | `"ssid":""` → sender had no group (see sender table) |
| `joinGroup ssid=DIRECT-TS-… (api=NN)` | Join started | — |
| `joinGroup onAvailable -> binding process to …` | Wi-Fi join OK | `JOIN ERROR: Could not join …` → prompt declined, out of range, wrong pass, or receiver is itself hosting a group (should not happen after C4) |
| `hello -> 192.168.49.1:53317 http=200` | Sender reachable | `hello … failed: … ConnectException` → sender server/IP/route problem; `… SSLHandshakeException` → QR `fp` ≠ sender cert |
| *(no `createGroup` lines at all)* | Bug 3 fixed | If present, C4 wasn't applied |

### Sanity checks from a PC

```bash
# sender: group exists and has an IP
adb -s <A> shell ip -4 addr | grep -B1 -A2 p2p
# receiver: joined interface got a 192.168.49.x address
adb -s <B> shell ip -4 addr show wlan0
# receiver -> sender reachability
adb -s <B> shell ping -c 3 192.168.49.1
```

---

## B. Test matrix

Run each row on at least one phone per Android bucket. Record the **raw logcat** for any failure.

| # | Case | Expected |
|---|---|---|
| 1 | Fresh install, skip onboarding permission, open Send → Scan | System permission dialog appears; QR shows after grant |
| 2 | Android 13+, deny Nearby devices | "Missing permission" message + Retry, no crash |
| 3 | Android ≤12, Location services OFF | "Location Off" card shown; after enabling, Retry works |
| 4 | Normal pair, both Wi-Fi on, neither on a network | Scan → join → hello 200 → offer → accept → transfer completes |
| 5 | Sender connected to home Wi-Fi, receiver not | Same as 4 (sender may drop home Wi-Fi on single-radio devices — note it) |
| 6 | Both phones on the same home Wi-Fi | QR flow still works; NSD list also works |
| 7 | Receiver taps **Don't allow** on the Android connect prompt | `JOIN ERROR`, red message on receiver, rescan retries |
| 8 | Hold camera on QR for 30 s | Exactly **one** `joinGroup` log line (guard works) |
| 9 | Scan a non-TurboSend QR | "That QR isn't a TurboSend code" |
| 10 | 1 GB file over the link | Completes; `ip -4 addr | grep p2p` still present while running |
| 11 | Cancel mid-transfer on sender | Group removed (`p2p` interface gone) |
| 12 | Same receiver connects twice in a row | Second send starts (`consumeDirectPeer` works) |
| 13 | Sender with hotspot ON | Either hosting works or error message + Retry shown (no blank QR) |

---

## C. Upgrades (not required to fix the bug)

### C1. Speed — this is your "high speed" claim

1. **Triple pass over every file.** `streamFile()` calls `computeItemSha256(item)` and reads the *entire* file before the first byte is sent; the receiver then hashes the *entire* part file again in `handleCompletePost`. For a 2 GB file that's three full reads plus the network time, and the receiver sees no progress during the sender's pre-hash. Compute the hash while streaming (`DigestInputStream` on the sender, digest on the fly on the receiver in `handleFilePut`) and send it in the `/complete` call. Resume still works because `/complete` already carries the hash.
2. **TLS on top of WPA2/WPA3.** On a private Wi-Fi Direct link already encrypted by the P2P group, per-byte TLS costs CPU on both phones. Measure with TLS on vs. an experimental plain-HTTP path for P2P groups only. (Trade-off: you lose cert pinning as the second factor. Keep TLS as the default.)
3. **One TCP stream per file is serial.** For many small files, run 2–4 files concurrently (`executeSendLoop` iterates sequentially).
4. **Buffers.** 1 MB buffers are fine; confirm `receiveBufferSize`/`sendBufferSize` actually take effect (`socket.getReceiveBufferSize()`), the OS clamps them.
5. Show the real link: on the receiver after joining, log `WifiInfo.frequency` and `linkSpeed` so you can prove it's on 5 GHz.

### C2. QR payload v2 (more reliable scanning)

Current JSON is ~200+ chars (including a 64-char fingerprint), rendered at 240 dp, so the QR is dense. Use a compact string and bump `v`:

```
TS2|<ssid>|<pass>|<ip>|<port>|<fp-first-32-hex>|<name>
```

Keep `fromJson` for `v=1` compatibility. Use 32 hex chars of the fingerprint (128 bits) — enough for pinning. Render the QR at ≥ 260 dp with error-correction level M.

### C3. Session token

`tok` is always `""`. Generate a random token when hosting starts, put it in the QR, and reject `/v1/hello` whose non-empty token doesn't match (empty still allowed for the NSD path). That stops another device that happened to join the group from injecting itself as a peer.

### C4. Make TLS pinning fail-closed

In `TlsIdentityManager.createPinnedClientSslContext`:

```kotlin
// now: empty expected fingerprint => accept anything; any prefix length accepted
// better:
require(normalizedExpected.length >= 16) { "Missing peer fingerprint" }
val matches = actual == normalizedExpected || actual.startsWith(normalizedExpected)
```

Test the NSD flow afterwards: NSD peers advertise a 16-char prefix, which still passes.

### C5. Route sockets explicitly

After `joinGroup` succeeds you receive a `Network`. Besides `bindProcessToNetwork`, use `network.socketFactory` in the OkHttp client used for hello. It's more robust on OEM builds where process binding is overridden by VPN or "smart network switch" features.

### C6. Surface errors, not just logs

`DirectLinkState.Error` and `QrConnectState.Failed` are now visible in the UI (file 03). Also log them to a small in-app "Connection diagnostics" screen — it will save you a lot of adb sessions with testers.

### C7. Things worth checking on your side

- targetSdk is 36. Android keeps tightening local-network and Nearby-device access; check the current Android developer docs for any new local-network permission requirements before you ship, and test on an Android 15/16 device.
- `NetworkUtils.isHotspotActive()` guesses from interface names. Fine as a hint (it no longer blocks the QR), but `wlan1` is used for STA/P2P on some phones.
- Wi-Fi Direct on the sender usually disconnects its normal Wi-Fi on single-radio phones; mention that in the UI before the first transfer.
- I did not review `NsdDiscoveryManager`, `WebShareServer`, the Rust/uniffi bridge, or `TransferService`, so none of the above covers them.
