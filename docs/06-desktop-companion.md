# 06 - Desktop Companion

## 1. Role

The desktop companion is the setup and management console for AstraDeck. It is not required to play games, but it makes the first-run experience and ongoing maintenance dramatically better.

Primary jobs:

1. Check whether a connected Android device can run AstraDeck.
2. Install/update the APK, runtime packs, and Turnip driver packs.
3. Push games, ROMs, and cover art to the device.
4. Sync the library, profiles, saves, and logs over ADB.
5. Optionally host a SOCKS5 or WireGuard endpoint for per-game tunneling.
6. Export diagnostics when something goes wrong.

## 2. Stack

| Layer | Choice | Why |
|---|---|---|
| Shell | Tauri 2 | Small binaries, native webview, Rust backend for ADB/network |
| UI | React 19 + TypeScript + Vite | Fast iteration, shared design tokens with the Android spec |
| Styling | CSS variables + a small component library | Match the SteamOS-inspired design without a heavy UI framework |
| State | TanStack Query + Zustand | Server/device state vs local UI state |
| Database | SQLite via `rusqlite`/`sqlx` | Library cache, device history, downloads |
| Networking | `reqwest`, `tokio`, `boringtun`/`fast-socks5` | Downloads, relay, update checks |
| ADB | Bundled platform-tools or `adb_client` crate | Device discovery, install, push, logs |
| Packaging | Tauri bundler (NSIS/MSI, AppImage/deb, dmg) | Cross-platform installers |
| Updates | Tauri updater with signed manifests | No silent unsigned updates |

Do not use Electron unless the team strongly prefers it. Tauri's Rust backend is a better fit for ADB, WireGuard, and proxy servers, and the installer is much smaller.

### 2.1 Current implementation status

The UI shell is implemented in `desktop/`, wrapped by a minimal Tauri 2 backend in
`desktop/src-tauri/`. The current 0.3.2 build includes the loopback Node ADB bridge
in `desktop/bridge/server.mjs` added in 0.2.0. Settings and Logs use real device
data; the other six pages still render `desktop/src/data.ts` sample data, but each
one carries a prototype notice, disables runtime/tunnel actions, and shows honest
empty states.

- Eight sections: Dashboard, Library, Downloads, Runtime, Drivers, Network, Logs, Settings.
- Original SVG icon set and procedural cover art; no Valve assets, third-party artwork, or external UI framework.
- **Settings:** real bridge health, adb path/version, device list, target-device selection, device properties, third-party package list, APK install, package launch, uninstall, and local-file push. Mock pairing, cache, and auto-update actions were removed.
- **Logs:** real `adb logcat -d -v threadtime` polling with device/tag/level filters, live-tail toggle, local redaction, log export, diagnostics JSON, and a real device snapshot.
- Dashboard, Library, Downloads, Runtime, Drivers, and Network are labelled prototypes backed by fictional sample data. They state that the runtime engine, driver import, and routing engine are absent; Connect, Test, download, launch, and mount actions are disabled or absent.
- The bridge has no npm dependencies, binds only to `127.0.0.1:19444`, accepts only the Vite/Tauri origins, and exposes fixed adb routes rather than an arbitrary shell.
- Keyboard shortcuts `Alt+1`…`Alt+8`; responsive layout with a full sidebar above 1080 px and an icon rail below.
- Tauri window defaults to 1440×900 (minimum 1000×640), dark theme, `core:default` capability, and a generated cross-platform icon set.

Build and run:

```powershell
cd AstraDeck/desktop
npm.cmd install
node bridge/server.mjs   # terminal 1: ADB bridge on 127.0.0.1:19444
npm.cmd run dev          # terminal 2: http://localhost:1420
npm.cmd run build        # tsc --noEmit + vite build
npm.cmd run tauri dev    # requires Rust + MSVC build tools
```

Verified in this workspace: `npm.cmd run build` passes; `/health` reports adb
1.0.41 with zero attached devices; `/devices` returns an empty list; unknown
device actions return HTTP 404; missing APK paths return HTTP 400. Not verified:
the native Rust build (no Rust/MSVC toolchain installed), any operation against
an attached device, and a full-width 1440 px visual pass.

Icon source: `desktop/app-icon.png`, drawn by `desktop/scripts/generate-icon.ps1`. Regenerate platform icons with `npx.cmd tauri icon app-icon.png`.

## 3. Features

### 3.1 Device dashboard

- Device name, model, SoC, GPU, Android version, kernel, RAM, storage.
- Compatibility status: Supported / Experimental / Unsupported.
- Runtime and driver versions installed.
- Battery/thermal status (last seen).
- Quick actions: Install runtime, Update, Open library, View logs, Reboot to bootloader? No; keep destructive actions out.

### 3.2 Setup wizard

1. Connect over USB or wireless ADB.
2. Verify the device (model, SoC, GPU, Android).
3. Install the AstraDeck APK.
4. Push and install the runtime pack.
5. Install a recommended Turnip pack.
6. Grant permissions on-device (guided).
7. Import games or scan Android apps.
8. Create a tunnel profile (optional).
9. Finish with a "Ready to play" check.

Target: **under 15 minutes** from a fresh device to the first game, excluding game download time.

### 3.3 Library management

- Scan local folders for Windows game executables, ROMs, and installers.
- Import metadata: title, source, cover, hero, description.
- Cover art sources must be user-provided or from a provider whose terms allow it. Do not scrape SteamGridDB without an API key and terms review.
- Edit metadata; choose a runtime profile and tunnel profile per game.
- Push to device with progress, checksum, and resume.
- Detect games already on the device and reconcile by path/hash.

### 3.4 Runtime and driver packs

- List available stable/experimental runtime and Turnip packs.
- Show Mesa version, GPU families, known issues, size, and checksum.
- Download to a local cache, verify signature, push to device, install.
- Keep the previous known-good pack for rollback.
- Never install a pack that fails signature or hash verification.

### 3.5 Library and profile sync

Use ADB port forwarding to a loopback-only HTTP API exposed by the Android app while it is running:

```text
adb forward tcp:47654 tcp:47654
GET  http://127.0.0.1:47654/v1/device
GET  http://127.0.0.1:47654/v1/library
GET  http://127.0.0.1:47654/v1/profiles
GET  http://127.0.0.1:47654/v1/logs?session=...
POST http://127.0.0.1:47654/v1/library/import
POST http://127.0.0.1:47654/v1/launch
```

- Bind the Android server to `127.0.0.1` only.
- Require a bearer token stored in Android Keystore and displayed/pushed by the companion.
- Rotate the token on unpair.
- Do not expose the API on the LAN.
- If the app is not running, the companion can use `adb shell am start` to open it, or pull exported JSON files.

Alternative for v1: export/import JSON files via `adb pull`/`adb push` in `Download/AstraDeck/`. Simpler, less real-time.

### 3.6 Logs and diagnostics

- `adb logcat` filtered by app tags, runtime tags, and crash tags.
- Pull session logs from the app's private storage via the loopback API or `run-as` (debug builds only).
- Device info bundle: model, SoC, GPU, kernel, Android, Vulkan, driver, runtime, game, profile, last 500 log lines.
- Redact tunnel keys, tokens, usernames, and file paths if the user requests.
- One-click "Create bug report" ZIP.

### 3.7 Backups

- Export/import game profiles, tunnel profiles (without private keys by default), controller layouts, and saves.
- Save locations vary by game; provide a per-game "save folder" setting and a best-effort discoverer.
- Backups are local; no cloud.

### 3.8 Tunnel relay

**v1: SOCKS5 server**

- TCP + UDP ASSOCIATE.
- Bind to LAN or localhost; username/password; QR code with endpoint and credentials.
- No TUN/NAT required, so it works on all desktop platforms.
- Use case: device routes game traffic through the desktop's network.

**v1.1: WireGuard config generator**

- Generate a client config for an existing WireGuard server.
- Show a QR code; do not store the private key on disk in plaintext.
- Optional: import an existing `.conf`.

**v2: WireGuard server**

- `boringtun` or platform WireGuard.
- TUN + NAT/forwarding per platform; advanced setup and firewall prompts.
- Not required for the core product.

## 4. ADB architecture

### 4.1 Discovery

- USB: `adb devices -l`; request authorization on device.
- Wireless: Android 11+ pairing with `adb pair host:port code`; then `adb connect host:port`.
- mDNS: `adb mdns services` to find `_adb-tls-connect._tcp` and `_adb-tls-pairing._tcp`.
- Show a clear "Authorize this computer" step with a troubleshooting link.

### 4.2 Device checks

```text
getprop ro.product.manufacturer
getprop ro.product.model
getprop ro.soc.manufacturer
getprop ro.soc.model
getprop ro.board.platform
getprop ro.build.version.release
getprop ro.build.version.sdk
uname -r
cat /proc/meminfo
df -h /data /storage/emulated/0
cat /sys/class/kgsl/kgsl-3d0/gpu_model
cat /sys/class/kgsl/kgsl-3d0/gpu_available_frequencies
dumpsys SurfaceFlinger | grep -i gles
```

Vulkan capability is best checked by pushing a small `vulkaninfo` binary and running it, or by reading the runtime's diagnostic output. Do not guess from the SoC model alone.

### 4.3 Install and push

- `adb install -r -g app.apk` for the frontend.
- Split APKs: `adb install-multiple`.
- Runtime/driver packs: push to a staging directory, verify hash, then let the app install/activate.
- Games: `adb push` with progress; for large files, implement chunked push with resume. ADB's built-in push has no resume.
- Use `adb shell stat`/`sha256sum` to verify the pushed file.

### 4.4 Safety

- Never run arbitrary shell commands from the Android device.
- Never expose ADB over the network without user action.
- Warn before uninstalling the app or deleting game data.
- Keep a log of every destructive action.

## 5. UI structure

```text
┌──────────────────────────────────────────────────────────────┐
│ AstraDeck Companion                          [Device: Ready] │
│                                                              │
│ Devices      Dashboard                                       │
│ Library      ┌────────────────────────────────────────────┐  │
│ Downloads    │ AYN Odin 2 · Snapdragon 8 Gen 2 · Adreno 740│  │
│ Runtime      │ Android 14 · 12 GB RAM · 412 GB free       │  │
│ Drivers      │ Runtime 2026.11 · Turnip 26.1 · Ready      │  │
│ Network      │ [Update] [Open library] [Logs]             │  │
│ Logs         └────────────────────────────────────────────┘  │
│ Settings                                                     │
│                                                              │
│ Quick actions                                                │
│ [Install runtime] [Push game] [Create tunnel] [Bug report]   │
└──────────────────────────────────────────────────────────────┘
```

Visual language matches the Android app: dark background, cyan accent, large cards, clear focus states. Desktop uses mouse/keyboard but keeps controller-friendly large targets where practical.

## 6. Security

- Bind the local sync API to `127.0.0.1`.
- Bearer token, rotated on unpair.
- No telemetry.
- Signed update manifests; verify before applying.
- Encrypt stored tunnel credentials with the OS keychain (Windows Credential Manager, macOS Keychain, libsecret).
- Redact secrets in logs and bug reports.
- Warn if the user exposes the SOCKS5 relay to the public internet; default to LAN-only with auth.
- Do not bundle ADB keys; use the user's existing ADB authorization.

## 7. Build and release

### 7.1 CI

- Rust: `cargo fmt`, `cargo clippy -- -D warnings`, `cargo test`.
- Frontend: `npm ci`, `tsc --noEmit`, `eslint`, `vitest`, Playwright for critical flows.
- Tauri build for Windows, Linux, macOS.
- Sign installers; publish checksums.
- Smoke test on a real device: install APK, push a small runtime pack, read device info.

### 7.2 Packaging

- Windows: NSIS `.exe` and MSI.
- Linux: AppImage and `.deb`.
- macOS: `.dmg` (arm64 + x86_64), notarized if distributing broadly.
- Auto-update via Tauri updater with a signed manifest.

## 8. Effort

| Work | Estimate |
|---|---|
| Tauri shell, design system, navigation | 2-3 weeks |
| ADB discovery/pairing/device info | 2 weeks |
| APK/runtime/driver install and verification | 2-3 weeks |
| Library scan, metadata, push with resume | 3-4 weeks |
| Loopback sync API + auth | 2 weeks |
| Logs/diagnostics/backups | 2 weeks |
| SOCKS5 relay + QR | 2 weeks |
| Packaging/signing/auto-update | 1-2 weeks |

Total: ~14-18 engineer-weeks for a solid v1. The companion can ship after the Android core is usable; it is not on the critical path for the first playable build.
