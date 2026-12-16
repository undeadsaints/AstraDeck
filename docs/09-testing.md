# 09 - Testing and Compatibility

## 1. Test strategy

The product spans Android UI, native runtimes, GPU drivers, and networking. A single "it launches" test is not enough. Use five layers:

1. **Unit tests** for pure logic (focus engine, profile validation, manifest parsing, tunnel state machine).
2. **Integration tests** for Room, repositories, AIDL, and service lifecycles.
3. **UI tests** for Compose screens, focus navigation, and screenshots.
4. **Runtime smoke tests** on physical devices (Wine, DXVK, VKD3D, Turnip, audio, input).
5. **Game compatibility and soak tests** on the device matrix.

## 2. Device matrix

### 2.1 Primary targets

| Device | SoC / GPU | Android | Role |
|---|---|---|---|
| AYN Odin 2 / Odin 2 Portal | Snapdragon 8 Gen 2 / Adreno 740 | 13 | Handheld reference; release install verified on Portal |
| Retroid Pocket 5/6 | Snapdragon 8 Gen 2/3 | 13/14 | Handheld reference |
| AYANEO Pocket | Snapdragon 8 Gen 2/3 | 13/14 | Handheld reference |
| Samsung Galaxy S23/S24 | Snapdragon 8 Gen 2/3 | 14/15 | Phone reference |
| OnePlus 12 | Snapdragon 8 Gen 3 / Adreno 750 | 14/15 | Phone reference |
| REDMAGIC 9/10 | Snapdragon 8 Gen 3/Elite | 14/15 | Performance/thermal |
| Snapdragon 8 Elite device | Adreno 830 | 15/16 | Newest GPU |
| Older Adreno 730 device | 8 Gen 1 | 12/13 | Minimum supported |

### 2.2 Secondary targets

- Adreno 6xx devices (experimental).
- Adreno 710/720 devices (experimental; known quirks).
- Android 12 and 13 devices (less restrictive process limits).
- 8 GB RAM devices (memory pressure).
- SD-card game storage.

### 2.3 Unsupported

- Mali, Xclipse, PowerVR.
- 32-bit-only Android devices.
- Devices with locked KGSL or no `/dev/kgsl-3d0`.
- Android Go / low-RAM devices.

## 3. Test levels

### 3.1 Unit

- Focus engine: direction scoring, wrapping, focus restoration.
- Profile validation: MTU, DNS, CIDR, package names, driver/GPU matching.
- Manifest parsing: signatures, hashes, path traversal, malformed JSON.
- Tunnel state machine: idle -> connecting -> connected -> degraded -> stopped.
- Download state machine: pause/resume/retry/verify.
- Compatibility rules: GPU family, Android version, Vulkan version.

### 3.2 Integration

- Room migrations and DAO queries.
- AIDL version compatibility between UI/session/runtime.
- Foreground service start/stop, notification actions, process death.
- WorkManager download scheduling and constraints.
- Keystore encryption/decryption for tunnel credentials.

### 3.3 UI

- Compose screenshot tests for Home, Library, Game detail, Quick Access, Network, Drivers, Settings.
- Focus traversal tests with D-pad/keyboard.
- Back stack and predictive back.
- Font scale 200%, high contrast, reduced motion.
- TalkBack semantics.
- Empty/loading/error states.

### 3.4 Runtime smoke

Run on every supported device/OS combination:

- PRoot starts and exits cleanly.
- Wine `cmd.exe /c echo ok`.
- DXVK D3D11 triangle.
- VKD3D D3D12 triangle (where supported).
- Zink `glmark2` (if GL path enabled).
- Turnip `vulkaninfo`: API version, device name, required extensions.
- Audio loopback: 10 seconds, no underrun.
- Controller: buttons, sticks, triggers, rumble.
- Suspend/resume: game pauses and resumes.
- Process cleanup: no orphan `wine`, `box64`, `X`, or `pulseaudio` processes.

### 3.5 Game compatibility

For each game record:

- Title, store, engine, graphics API.
- Runtime version, Wine/Proton, Box64/FEX, DXVK/VKD3D, Turnip.
- Device, Android, driver.
- Settings: resolution, preset, frame limit.
- Status: Verified / Playable / Experimental / Unsupported.
- Average FPS, 1% low, startup time, crashes.
- Known issues and workarounds.

Start with 20 games across D3D11, D3D12, and OpenGL. Expand to 100 before public beta.

### 3.6 0.2.0 build smoke test (historical)

Ran in this workspace on 2026-12-05.

Build checks:

- `.\gradlew.bat :app:assembleDebug` and `:app:assembleRelease` pass.
- Release APK reports `versionCode 2`, `versionName 0.2.0`, min SDK 31, target 36.
- Release APK verifies with `apksigner`; certificate DN is `CN=AstraDeck`.
- `npm.cmd run build` passes for the desktop bundle.
- All six desktop prototype pages were rewritten with sample-data notices and honest
  empty states, then loaded in the in-app browser with no console errors. Runtime,
  driver-mount, transfer, and tunnel claims are absent.
- `node --check bridge/server.mjs` passes.
- Bridge `/health` and `/devices` respond with adb installed and no device attached.
- Bridge rejects an unknown device action with HTTP 404 and a missing APK with HTTP 400.

Hardware smoke test on an AYN Odin 2 Portal (`f5f8c3e1`; QCS8550,
Android 13 / API 33, arm64-v8a), driven over USB ADB:

- Signed release APK installed fresh with `adb install -r`; installed package reports
  `versionCode 2` / `versionName 0.2.0`, `firstInstallTime` 2026-12-05 14:25:29.
- Cold launch returned `Status: ok`, and `com.astradeck/.MainActivity` became the
  top resumed activity.
- Onboarding reached step 8/8 with touch input and entered the app.
- The library scan found 14 launchable titles, including Aniimo, Eden Nightly,
  GameNative, and Joey64. Aniimo showed `v1.1.1` and "Installed on this device."
- All six tabs rendered: Home, Library, Emulators, Downloads, Network, and Settings.
  Home featured Aniimo; Library exposed search, sort, rescan, and source filters;
  Downloads showed an honest empty queue; Network displayed the "Routing engine not
  installed" boundary; Settings showed real device readings.
- Emulators reported 1 of 4 installed: RetroArch `1.22.2_GIT` was detected against
  latest `1.22.2` (175 MB). RetroArch was not launched.
- Quick Access opened from the top bar with real battery, thermal, RAM, GPU, and
  network values and the "No live game telemetry" notice.
- Tapping Continue on Aniimo launched the real game
  (`com.x.aniimos/com.funplus.sdk.fpx.bridge.FpxUnityPlayerActivity`). Returning to
  AstraDeck resumed the app without a crash.
- No `FATAL EXCEPTION` or `ANR in com.astradeck` appeared in logcat during
  onboarding, tab navigation, Quick Access, or the game launch.

Input for this pass was ADB touch taps; the physical controller was not exercised.

The desktop bridge was also exercised against the attached Portal:

- `/health` returned `ok: true` with three online transports.
- `/devices` listed USB `f5f8c3e1`, wireless `192.168.1.217:34641`, and the
  mDNS transport as `device`.
- `/props` returned the AYN Odin 2 Portal summary (`QCS8550`, Android 13, SDK 33,
  `arm64-v8a`).
- `/packages` returned 16 third-party packages, including `com.astradeck` and
  `com.retroarch.aarch64`.
- `/launch` with `com.astradeck` brought the app to the front.
- `/logcat` returned parsed entries with time, level, tag, and message.

Not yet run at the time of the 0.2.0 pass:

- Emulator APK install through AstraDeck and ROM handoff on hardware.
- Driver-pack or Hangover runtime download, plus verification of the staged files.
- Network profile import and reachability probes.
- Release upgrade over an existing install.
- Bridge install, push, and uninstall actions against hardware. Health, devices,
  props, packages, launch, and logcat were verified.
- Physical controller navigation on the 0.2.0 build.
- Tauri native build (no Rust/MSVC toolchain).

### 3.7 0.3.1 ROM smoke test (historical)

Ran on the same AYN Odin 2 Portal on 2026-12-05.

- `.\gradlew.bat :app:assembleDebug` and `:app:assembleRelease` pass; the installed
  package reports `versionCode 4` / `versionName 0.3.1`.
- `adb install -r` updated the installed 0.3.0 copy; app data and the persisted
  SD-card ROM tree grant survived.
- The granted tree `content://com.android.externalstorage.documents/tree/FBF5-C025%3AGames`
  scanned 1,004 files: 993 SNES, 8 N64, 2 NES, and 1 GBA.
- The Library ROM filter and Home ROM shelf listed the files. The detail screen
  showed the platform, file name, and "opens in RetroArch with Snes9x 2010".
- SNES `Dragon Ball Z-Super Butouden 1` launched from Home and from the detail
  screen into `RetroActivityFuture`. Logcat confirmed
  `LIBRETRO=/data/user/0/com.retroarch.aarch64/cores/snes9x2010_libretro_android.so`
  and the game booted.
- NES `Casino Kid (USA)` booted in Nestopia through the same direct-play extras.
- Returning to AstraDeck updated Home and the detail screen to `Just now`.
- Astra, NeoStation, and NeoSwitch switched in Settings > Appearance; palette,
  card, panel, and nav geometry updated. Home carousel arrows and dots moved
  through 6 featured items.
- GBA did not launch: neither mGBA nor Gambatte is installed, and RetroArch
  stayed black with the mapped core missing.
- No `FATAL EXCEPTION` or `ANR in com.astradeck` appeared during the ROM pass.
  Input was ADB touch taps; the physical controller was not exercised.

### 3.8 0.3.2 per-game RetroArch core test

Ran on the same AYN Odin 2 Portal on 2026-12-05.

- `.\gradlew.bat :app:assembleDebug` and `:app:assembleRelease` pass; the installed
  package reports `versionCode 5` / `versionName 0.3.2` and is v3-signed with the
  existing release certificate.
- `adb install -r` updated the installed 0.3.1 copy; app data and the persisted
  SD-card ROM tree grant survived. Release APK SHA-256:
  `4cd042a8703387b5b690ba9014e4c887f8b7a6c580d52b4aff17aa4e4ea000ad`.
- The Launch tab for SNES `Dragon Ball Z-Super Butouden 1` showed **Auto**,
  Snes9x 2010, Snes9x, Snes9x 2005, and bsnes. Auto displayed
  `Auto: Snes9x 2010 · matched from the SNES platform`.
- Selecting Snes9x stored a per-game override. The picker showed
  `Selected: Snes9x · Install in RetroArch's Core Downloader. Auto match: Snes9x 2010.`,
  the Info panel showed `Snes9x · per-game`, and Files showed
  `Snes9x · per-game override`.
- Launch logged `AstraDeckLaunch: RetroArch core hand-off: snes9x_libretro_android.so`.
  RetroArch exited because that core is not installed; this is the expected
  missing-core boundary, not a successful game boot.
- Force-stop and restart kept the Snes9x override. Selecting Auto cleared it,
  logged `snes9x2010_libretro_android.so`, and RetroArch booted the game with the
  automatic platform match.
- No `FATAL EXCEPTION` or `ANR in com.astradeck` appeared during the pass. Input
  was ADB touch taps; the physical controller was not exercised.

Not yet run after 0.3.2:

- Per-game core overrides for NES, N64, Genesis, Game Boy, GBA, and PlayStation.
- ROM hand-off for N64, Genesis, Game Boy, GBA, and PlayStation.
- Generic `ACTION_VIEW` hand-off for PPSSPP, Dolphin, and Azahar.
- Core-presence detection; scoped storage prevents AstraDeck from enumerating
  RetroArch's core directory.
- Emulator APK install through AstraDeck, driver/runtime downloads, network
  profile probes, bridge install/push/uninstall, and the Tauri native build.

### 3.9 0.7.0 App Drawer and embedded input test

Ran on the same AYN Odin 2 Portal on 2026-12-15 with the signed Full build.

- The Switch-style App Drawer rendered a centered carousel with dimmed
  neighbors, a hero title/metadata block, an A–Z jump strip, search, and
  All/Games/Apps filters. Search narrowed to Chrome, and activating it launched
  `com.android.chrome` directly.
- Library stayed at 1,164 titles and searching for the Android-only title
  `Aniimo` returned zero results.
- Quick Access > Input showed Genesis and PlayStation button names. Genesis `A`
  was bound to Button X, survived a force-stop and reinstall, and Reset defaults
  restored it. Back and Guide cancelled capture without closing the panel.
- Gunstar Heroes booted in bundled BlastEm with
  `blastem_io_1 = gamepad6.1` and `blastem_io_2 = gamepad6.2`; injected Start and
  A input reached the game.
- Vagrant Story booted in PCSX-ReARMed with port 0 set to DualShock `0x205` and
  auto-enabled analog mode; Start, Cross, and Triangle reached the game.
- No app `FATAL EXCEPTION` or ANR was recorded. Input was ADB touch taps and
  injected key events; the physical controller was not exercised.

Full evidence: [`verification/2026-12-15-device.md`](verification/2026-12-15-device.md).

## 4. Benchmarks

### 4.1 Synthetic

- `vkmark` (Vulkan).
- `glmark2` (OpenGL/Zink).
- DXVK demos.
- VKD3D samples.
- `iperf3` for tunnel throughput.
- UDP echo for latency/loss.

### 4.2 Real games

- Three games with built-in benchmarks (one D3D11, one D3D12, one OpenGL).
- Fixed scene, fixed settings, 3 runs, report median and 1% low.
- 30-minute soak for thermal throttling.
- Measure startup, shader compilation, and first-frame time.

### 4.3 Metrics

- Average FPS, 1% low, 0.1% low.
- Frame time jitter.
- CPU/GPU utilization and temperatures.
- Battery drain (%/hour).
- RAM/VRAM usage.
- Tunnel latency and packet loss.

## 5. CI

### 5.1 Android

```text
./gradlew lint
./gradlew testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease (signed, on tags)
Paparazzi/Roborazzi verify
Macrobenchmark (nightly on device farm)
```

### 5.2 Native/runtime

- Build rootfs in arm64 Docker.
- Build Wine, Box64, DXVK, VKD3D, Mesa Turnip.
- Verify hashes and signatures.
- Run smoke tests on at least one physical device or a device farm.
- Publish artifacts to a staging channel.

### 5.3 Desktop

```text
cargo fmt --check
cargo clippy -- -D warnings
cargo test
node --check bridge/server.mjs
npm ci && npm run build
npm run tauri build
```

### 5.4 Release

- Tag, sign, publish manifest, update compatibility DB.
- Generate release notes and known issues.
- Keep the previous release artifacts for rollback.
- Verify F-Droid build reproducibility if publishing there.

## 6. Compatibility database

### 6.1 Schema

```json
{
  "gameId": "elden-ring",
  "title": "Elden Ring",
  "source": "steam",
  "engine": "FromSoftware",
  "graphicsApi": "D3D12",
  "reports": [
    {
      "device": "ayn-odin-2",
      "soc": "sm8550",
      "gpu": "adreno-740",
      "android": 13,
      "runtime": "wine-box64-2026.11",
      "driver": "turnip-26.1-container",
      "settings": "720p, low, 30 fps",
      "status": "playable",
      "avgFps": 38,
      "onePercentLow": 27,
      "notes": "Use TU_DEBUG=sysmem; disable shadows",
      "reportedAt": "2026-11-27"
    }
  ]
}
```

### 6.2 Contribution

- Users can submit reports from the game page; opt-in.
- Reports include device/runtime/driver metadata but no personal data.
- Maintainers review and merge; no automatic trust.
- The app downloads a signed compatibility DB and caches it.

## 7. Security testing

- Fuzz manifest, driver pack, and rootfs archive parsing.
- Path traversal and zip-slip tests.
- Signature bypass attempts.
- Tunnel credential storage and log redaction.
- ADB sync API authentication and localhost binding.
- Update rollback/downgrade attacks.
- PRoot bind-mount escape tests (document that it is not a sandbox).
- Dependency and container image scanning.

## 8. Release checklist

- [ ] All primary devices pass the smoke suite.
- [ ] 20-game compatibility list published.
- [ ] Tunnel test matrix passes (WireGuard, SOCKS5, UDP, DNS, IPv6, kill switch).
- [ ] Driver rollback tested.
- [ ] Runtime rollback tested.
- [ ] Fresh install -> first game < 15 minutes.
- [ ] Controller-only onboarding works.
- [ ] Accessibility checks pass.
- [ ] No critical security findings.
- [ ] Licenses and source offers complete.
- [ ] Signed artifacts and manifests.
- [ ] Known issues documented.
