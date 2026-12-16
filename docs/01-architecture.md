# 01 - System Architecture

## 1. Goals and constraints

### Goals

1. One controller-first UI for Android apps, Windows games, and emulators.
2. A no-root Windows runtime with predictable per-game configuration.
3. Per-game network tunneling without routing the whole device by default.
4. First-class Turnip driver management for Adreno GPUs.
5. A desktop companion for setup, sync, logs, and optional relay.
6. Offline-first, no account, no telemetry.

### Hard constraints

| Constraint | Consequence |
|---|---|
| No root | PRoot/ptrace container; no kernel modules, no iptables, no native driver injection into other apps. |
| Android 10+ W^X | Executables cannot run from app data. Helpers must live in `nativeLibraryDir` or be mapped by a loader. |
| Android 14+ process limits | Wine/PRoot process trees can be killed unless the user disables child process restrictions. |
| Android `VpnService` | One active VPN per user; per-app filtering is by package/UID, not by process or destination alone. |
| Scoped storage | Large game folders require all-files access or a user-selected SAF tree; SAF paths are not POSIX-friendly for Wine. |
| Adreno + KGSL | Turnip only works on Qualcomm Adreno with a compatible kernel; no Mali/Xclipse path. |
| 16 KB page devices | Native libraries must be built with 16 KB alignment (NDK r27+, `-Wl,-z,max-page-size=16384`). |

## 2. System context

```mermaid
flowchart TB
    subgraph User
        PAD["Controller / touch / keyboard"]
    end

    subgraph Phone["Android device"]
        FRONT["Frontend APK<br/>Compose UI, library, profiles"]
        SESSION["Session service<br/>foreground service"]
        RUNTIME["Runtime<br/>PRoot + Wine + translation"]
        TUNNEL["Tunnel service<br/>VpnService"]
        GPU["Turnip driver pack"]
        GAMES["Game storage<br/>internal / SD card"]
    end

    subgraph PC["Desktop companion"]
        APP["Tauri UI"]
        ADB["ADB"]
        RELAY["Optional relay"]
    end

    subgraph Remote["Remote endpoints"]
        WG["WireGuard server"]
        SOCKS["SOCKS5 / HTTP proxy"]
        STORE["Game stores / downloads"]
    end

    PAD --> FRONT
    PAD --> RUNTIME
    FRONT --> SESSION
    SESSION --> RUNTIME
    RUNTIME --> GPU
    RUNTIME --> GAMES
    SESSION --> TUNNEL
    TUNNEL --> WG
    TUNNEL --> SOCKS
    APP --> ADB --> FRONT
    APP --> RELAY
    TUNNEL -. optional .-> RELAY
    FRONT --> STORE
```

## 3. Component map

### 3.1 Android frontend

| Module | Responsibility |
|---|---|
| `app` | Application shell, navigation graph, DI bootstrap, deep links, onboarding |
| `core:designsystem` | Tokens, typography, colors, shapes, motion, shared components (cards, focus ring, status bar, Quick Access panel) |
| `core:model` | Immutable domain models: `Game`, `GameSource`, `RuntimeProfile`, `DriverPack`, `TunnelProfile`, `Session`, `Download` |
| `core:database` | Room database, DAOs, migrations, FTS search |
| `core:datastore` | Preferences, onboarding state, feature flags, selected driver/tunnel defaults |
| `core:data` | Repositories: library, profiles, drivers, downloads, sessions, device info |
| `core:network` | Download client, signed manifest verification, resumable downloads, update feeds |
| `core:native` | JNI bridge: process launch, PRoot/Box64 control, performance counters, display surface, audio, input |
| `feature:home` | Hero, continue playing, source rows |
| `feature:library` | Grid/list, filters, search, sort, multi-select |
| `feature:gamedetail` | Game page, install/manage, per-game settings |
| `feature:downloads` | Queue, progress, storage |
| `feature:network` | Tunnel profiles, status, test, per-game assignment |
| `feature:drivers` | Turnip packs, install/remove, compatibility, rollback |
| `feature:settings` | Runtime, display, audio, controls, storage, about, developer |
| `feature:session` | In-game Quick Access, performance HUD, exit flow |
| `runtime:api` | AIDL contracts between UI, session, and runtime |
| `runtime:session` | Foreground service, lifecycle, wakelocks, crash handling |
| `tunnel` | `VpnService`, WireGuard backend, SOCKS5 tun2socks, profile state machine |
| `drivers` | Driver pack installation, verification, selection, environment injection |

### 3.2 Runtime

The runtime is a set of native components plus a downloaded rootfs:

```text
runtime/
  proot/            # ptrace-based rootfs isolation (GPL-2.0+)
  loader/           # noexec ELF loader / memfd exec shim
  box64/            # x86_64 -> ARM64 translation (MIT), v1
  fex/              # x86_64 -> ARM64 translation (MIT), v2
  wine/             # Wine build (LGPL-2.1+), v1 x86_64 under Box64
  proton/           # ARM64 Proton build (LGPL-2.1+), v2 under FEX
  dxvk/             # D3D9/10/11 -> Vulkan (zlib)
  vkd3d-proton/     # D3D12 -> Vulkan (LGPL-2.1)
  mesa-turnip/      # Vulkan driver for Adreno (MIT)
  display/          # X11 server / compositor integration
  audio/            # PulseAudio sink -> AudioTrack
  input/            # touch, controller, keyboard bridge
  rootfs/           # Debian arm64 userland, built reproducibly
```

The rootfs and runtime binaries are **asset packs**, not APK contents. They are downloaded on first run, verified, and updated independently. This keeps the APK small and lets users pin a known-good runtime.

### 3.3 Tunnel service

- Android `VpnService` creates a TUN interface.
- Per-app filtering uses `addAllowedApplication` for the target package.
- WireGuard uses `com.wireguard.android:tunnel` (Apache-2.0), with included/excluded application support.
- SOCKS5 uses `hev-socks5-tunnel` (MIT) as a native tun2socks library.
- HTTP CONNECT is handled by a small adapter or a `tun2socks` backend that supports it.
- The tunnel socket is always `protect()`-ed to avoid a routing loop.

### 3.4 Android app library

Native Android games are first-class library entries, not a separate launcher.

- Enumerate launcher activities with `LauncherApps` rather than requesting `QUERY_ALL_PACKAGES`. This returns apps with a launcher icon and avoids a restricted permission.
- Filter candidates with `ApplicationInfo.category == CATEGORY_GAME`, the `android.intent.category.GAME` intent, and user overrides. Allow the user to add or hide any app.
- Load icons through `LauncherApps`/`PackageManager` and cache them; do not keep drawables in the database.
- Launch with `LauncherApps.startMainActivity` or the package's launch intent. Handle `ActivityNotFoundException`, disabled apps, and work-profile apps.
- Per-app options: tunnel profile, touch-control overlay, performance mode, and "hide from library." Android games control their own resolution and graphics; do not promise per-game rendering settings.
- Detect uninstalls and hide stale entries without deleting user metadata, so reinstalling restores the entry.

### 3.5 Desktop companion

Tauri 2 + React + Rust. Responsibilities:

- Discover devices over USB/wireless ADB.
- Check SoC, GPU, kernel, Android version, RAM, storage, and Vulkan capability.
- Install/update APKs, runtime packs, and Turnip packs.
- Push games and ROMs with progress and checksums.
- Sync library metadata, profiles, saves, and logs over a loopback HTTP API forwarded by ADB.
- Optionally host a SOCKS5 relay and generate WireGuard configurations.
- Export bug-report bundles.

## 4. Process and UID model

### 4.1 v1: single APK

```text
com.astradeck
  :ui        Compose UI, repositories
  :session   Foreground service, session state machine
  :runtime   PRoot/Wine process tree (same UID)
  :vpn       VpnService (same UID)
```

Advantages: simple file access, one install, shared preferences/database.

Tradeoff: `VpnService` filtering is by UID. If the tunnel allowlist includes `com.astradeck`, **all** app traffic (library sync, update checks) goes through the tunnel while a game is running. This is acceptable for v1 but not ideal.

Mitigations:

- Protect control sockets with `VpnService.protect()`.
- Keep tunnel sessions scoped to gameplay and tear down on exit.
- Defer background sync while a tunnel is active.
- Move to a separate runtime package in v2.

### 4.2 v2: separate runtime package

```text
com.astradeck            # UI, library, profiles, tunnel service
com.astradeck.runtime    # PRoot/Wine/display/audio/input, separate UID
```

The tunnel allowlist can then include only `com.astradeck.runtime` for Windows games, or the native game package for Android games. Frontend traffic bypasses the tunnel. The cost is cross-app file access and IPC complexity:

- Runtime owns its rootfs and game working copies.
- Frontend pushes game files through a bound service with `ParcelFileDescriptor`, or both apps share a user-selected SAF tree.
- AIDL contract is versioned; runtime can update independently.

**Decision:** ship v1 as one APK; design the AIDL boundary and storage layout so the split is possible without rewriting the runtime.

### 4.3 Foreground services

- `SessionService`: `specialUse` foreground service with a persistent notification ("Playing <game>"), wakelock, and a stop action.
- `TunnelService`: VPN foreground service with status and disconnect action.
- `DownloadService`: `dataSync` foreground service for runtime/driver/game downloads.
- On Android 14+, declare `foregroundServiceType` and the corresponding permissions. `specialUse` requires a Play Console declaration, but we distribute outside Play.

## 5. Game launch sequence

```mermaid
sequenceDiagram
    actor User
    participant UI as Frontend UI
    participant DB as Room
    participant S as SessionService
    participant T as TunnelService
    participant R as Runtime
    participant D as Display
    participant A as Audio
    participant I as Input

    User->>UI: Press Play
    UI->>DB: Load game + profile
    UI->>S: startSession(gameId, profileId)
    S->>S: Acquire wakelock, show notification
    S->>T: prepare(profile)
    T-->>S: tunnel ready (or offline fallback)
    S->>R: verify rootfs, prefix, driver, game files
    S->>D: create display surface
    S->>A: start audio sink
    S->>I: start input bridge
    S->>R: launch PRoot/Wine command
    R-->>S: process started
    S-->>UI: session running
    UI->>UI: show in-game overlay / Quick Access
    User->>UI: Exit
    UI->>S: stopSession()
    S->>R: terminate process tree
    S->>T: stop tunnel
    S->>D: release surface
    S->>A: stop audio
    S->>S: release wakelock, update playtime
```

### 5.1 Launch preflight

Before spawning the runtime:

1. Verify rootfs hash and runtime pack signature.
2. Verify game files and available storage.
3. Verify selected Turnip pack exists and matches the GPU family.
4. Create or repair the Wine prefix.
5. Apply per-game registry and DLL overrides.
6. Start the display server and audio sink.
7. Start the input bridge.
8. Connect the tunnel if the profile requires it.
9. Launch with a timeout and capture stdout/stderr to a session log.
10. If the process exits within N seconds with a known error, surface a diagnostic card instead of a generic crash.

## 6. Data model

### 6.1 Core entities

```text
Game
  id, title, sortTitle, source, packageName?, executablePath?, romPath?,
  artUrl?, heroUrl?, iconUrl?, description?, developer?, releaseYear?,
  installed, installPath?, sizeBytes?, lastPlayedAt?, playtimeSeconds?,
  compatibilityStatus, createdAt, updatedAt

GameSource
  ANDROID | WINDOWS | EMULATOR | MANUAL

RuntimeProfile
  id, name, runtimeKind (WINE_BOX64 | WINE_FEX | PROTON_FEX),
  rootfsId, wineVersion, prefixPath, arch, envVars, box64Preset,
  dxvkVersion, vkd3dVersion, driverPackId?, displayMode, resolution,
  fpsLimit, esync/fsync/ntsync, extraArgs

DriverPack
  id, mesaVersion, commit, variant (CONTAINER_GLIBC | ANDROID_BIONIC),
  gpuFamilies, vulkanVersion, minAndroid, sha256, downloadUrl,
  installed, installedPath?, isDefault, releaseNotes

TunnelProfile
  id, name, protocol (WIREGUARD | SOCKS5 | HTTP),
  endpoint, port, credentialsRef, dns, mtu, allowedPackages,
  routes, killSwitch, autoConnect, ipv6, lastLatencyMs

Session
  id, gameId, runtimeProfileId, tunnelProfileId?, startedAt, endedAt?,
  exitCode, avgFps, peakMemory, logPath, crashSummary

Download
  id, kind (ROOTFS | RUNTIME | DRIVER | GAME | UPDATE), url, sha256,
  bytesTotal, bytesDone, status, error, createdAt

DeviceProfile
  manufacturer, model, soc, gpu, androidSdk, kernel, ramBytes,
  storageBytes, vulkanVersion, supportsKgsl, lastSeenAt
```

### 6.2 Relationships

- A `Game` has one default `RuntimeProfile` and may override it.
- A `RuntimeProfile` references a `DriverPack`; a game may override the profile's driver.
- A `TunnelProfile` can be assigned to many games; a game has at most one tunnel.
- A `Session` snapshots the runtime/driver/tunnel versions used, so logs remain meaningful after updates.

## 7. Storage layout

```text
/data/user/0/com.astradeck/
  files/
    rootfs/<version>/                 # Debian arm64 userland
    runtime/<version>/                # wine, box64, dxvk, vkd3d, display, audio
    drivers/turnip/<pack-id>/         # libvulkan_freedreno.so + ICD + license
    prefixes/<game-id>/               # Wine prefix
    logs/<session-id>/                # stdout, stderr, system info
    packs/                            # downloaded archives, staging
  cache/
    images/                           # Coil cache
    shaders/                          # DXVK/VKD3D shader caches

/storage/emulated/0/AstraDeck/
  Games/                              # user-visible game installs
  ROMs/                               # emulator content
  Backups/                            # exported profiles/saves
  imports/                            # staging for downloads
```

ROM folders on SD cards are accessed through a user-granted SAF tree with persisted read access. AstraDeck never requests all-files access and never copies, renames, or modifies ROMs; it hands the document URI to PPSSPP, Dolphin, and Azahar, and a `saf://` tree path plus the selected libretro core to RetroArch. RetroArch core selection defaults to the first curated core for the platform and can be overridden per ROM; the override is stored in `astradeck_data` and does not install anything. Wine needs POSIX paths, so Windows game folders are a separate future problem: the preferred path is a real filesystem path under `/storage/XXXX-XXXX/...`, with a FUSE bridge as a later option.

## 8. IPC and state

| Channel | Use |
|---|---|
| AIDL bound service | UI -> session: start/stop/pause, query state; session -> runtime: launch/terminate |
| `StateFlow` + Room | UI state; session writes progress/events |
| Local abstract socket | Runtime -> UI: performance counters, HUD data, log lines |
| Broadcasts | Tunnel state changes, download completion, media button events |
| `ParcelFileDescriptor` | Display surface, audio, game files for the future split runtime |

All AIDL interfaces are versioned with a `version` field. The UI must degrade gracefully if the runtime is older or newer.

## 9. Update and signing model

### 9.1 Artifacts

- APK (frontend; runtime APK later)
- Rootfs pack (`.tar.zst`)
- Runtime pack (Wine/Box64/DXVK/VKD3D/display/audio binaries)
- Turnip driver pack
- Compatibility database (JSON)
- Desktop companion installer

### 9.2 Manifest

```json
{
  "schema": 1,
  "channel": "stable",
  "generatedAt": "2026-11-27T00:00:00Z",
  "artifacts": [
    {
      "id": "turnip-26.1.0-container",
      "kind": "DRIVER",
      "version": "26.1.0",
      "url": "https://.../turnip-26.1.0-container.tar.zst",
      "sha256": "...",
      "size": 12345678,
      "minAndroid": 31,
      "gpuFamilies": ["adreno-730", "adreno-740", "adreno-750"],
      "signature": "..."
    }
  ]
}
```

- Manifest is signed with an offline Ed25519 key.
- Artifacts are verified by SHA-256 and signature before installation.
- Keep the previous known-good runtime/driver for rollback.
- Delta updates (zsync/casync) are a v1.1 optimization; full downloads are acceptable for v1.

## 10. Security model

### 10.1 What PRoot is not

PRoot is a **compatibility layer**, not a security sandbox. A Windows game running under Wine can access anything the Android app can access. Treat downloaded games as untrusted code.

Mitigations:

- Only install games from user-selected files; no auto-download from untrusted sources.
- Keep the runtime rootfs read-only where possible; game prefixes are writable.
- Do not expose the app's private keys or tunnel credentials to the runtime environment.
- Run the tunnel service in the frontend process/UID, not inside the Wine environment.
- Offer an optional "isolated game storage" mode that limits the bind mounts to the game folder and prefix.
- Log process launches and provide a clear warning for executables from unknown sources.

### 10.2 Secrets

- Tunnel private keys and proxy passwords use Android Keystore-backed encryption.
- Desktop companion pairing token is random, stored in Android Keystore, and rotated on request.
- No credentials in logs; redact URLs and headers.
- The local sync API binds to `127.0.0.1` only and requires a bearer token.

### 10.3 Network

- VPN permission is requested explicitly with an explanation.
- Kill switch prevents fallback leaks while a tunneled session is active.
- DNS is forced through the tunnel; IPv6 is either tunneled or blocked.
- No traffic logging by default; only byte counters.

### 10.4 Supply chain

- Reproducible builds for native components where feasible.
- Pinned upstream commits and hashes for Mesa, Wine, Box64/FEX, DXVK, VKD3D.
- Signed release artifacts; CI builds from tagged commits.
- Dependency scanning and license checks in CI.

## 11. Repository layout

```text
AstraDeck/
  README.md
  docs/
  android/
    settings.gradle.kts
    build.gradle.kts
    app/
    core/
      model/
      database/
      datastore/
      data/
      network/
      native/
      designsystem/
      ui/
    feature/
      home/
      library/
      gamedetail/
      downloads/
      network/
      drivers/
      settings/
      session/
    runtime/
      api/
      session/
    tunnel/
  runtime/
    build/
      rootfs/
      wine/
      box64/
      fex/
      dxvk/
      vkd3d/
      mesa-turnip/
      display/
      audio/
      input/
    patches/
    manifests/
  desktop/
    src-tauri/
    src/
  tools/
    device-matrix/
    compatibility/
    release/
  .github/workflows/
```

## 12. Architecture decisions

- [ADR-0001](adr/0001-platform-stack.md): native Android + Tauri desktop.
- [ADR-0002](adr/0002-runtime-strategy.md): PRoot + Box64/Wine first, FEX/ARM64 later.
- [ADR-0003](adr/0003-turnip-driver-packs.md): signed Turnip packs with container and native variants.
- [ADR-0004](adr/0004-per-game-vpn.md): `VpnService` per-game tunneling.
- [ADR-0005](adr/0005-steamos-inspired-ui.md): original SteamOS-inspired design.
- [ADR-0006](adr/0006-license-distribution.md): GPL-3.0, sideload/F-Droid.
