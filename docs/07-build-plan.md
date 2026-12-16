# 07 - Build Plan

## 1. Delivery strategy

Do not build the runtime for a year and then discover the UI or networking is wrong. Build a **vertical slice** first:

```text
SteamOS-style UI
  + installed Android game library and launch
  + Turnip driver pack manager (UI + install)
  + per-game tunnel profile (UI + WireGuard/SOCKS5)
  + one Windows game running through a prebuilt runtime spike
```

The runtime spike uses upstream prebuilt Wine/Box64/Turnip components to validate the experience. It is not the product build. In parallel, the runtime team starts the owned build pipeline (PRoot, rootfs, Wine, Box64, DXVK, Turnip).

This gives a demo in **8-12 weeks** and de-risks the product before the long runtime work.

## 2. Team assumptions

| Role | Count | Notes |
|---|---|---|
| Android engineer (Kotlin/Compose) | 1-2 | UI, library, services, tunnel integration |
| Runtime/native engineer | 2 | PRoot, Wine, Box64/FEX, graphics, audio, input |
| Desktop engineer | 1 | Tauri/Rust/React; can be part-time early |
| Product designer | 1 | UI system, flows, assets; part-time after v1 |
| QA / device lab | 0.5-1 | Physical devices, compatibility matrix |
| Build/release engineer | 0.5 | CI, signing, reproducible builds |

A team of **3-4 engineers plus a designer** is the minimum for the 12-18 month plan. With one engineer, build the frontend + networking + driver manager and integrate an existing runtime; do not attempt the full stack.

## 3. Phase overview

| Phase | Duration | Focus | Exit gate |
|---|---|---|---|
| 0 | 2-3 weeks | Foundations, decisions, spikes | Repo builds; risks validated |
| 1 | 6-8 weeks | UI shell + Android library + companion shell | Controller-only demo; Android game launches |
| 2 | 10-14 weeks | Runtime proof: PRoot + Box64 + Wine + DXVK + Turnip | 3D Windows game at 30+ fps on Adreno 740 |
| 3 | 8-12 weeks | Product runtime: display, audio, input, sessions, HUD | 20-game compatibility; 1-hour sessions |
| 4 | 4-6 weeks | Per-game VPN/proxy | UDP game through tunnel; no leaks |
| 5 | 6-8 weeks | Desktop companion v1 | Fresh device to playable in <15 min |
| 6 | 12-20 weeks | FEX + ARM64 Wine/Proton performance track | +30% fps or compatibility parity |
| 7 | 8-12 weeks | Beta, hardening, release | Public beta; GPL compliance; rollback |

Phases 1, 4, and 5 can overlap with 2/3. Phase 6 is parallel R&D and does not block v1.

## 4. Phase details

### Phase 0 - Foundations (2-3 weeks)

Deliverables:

- Repository, module skeleton, CI (Android lint/unit, Rust fmt/test, docs lint).
- Design tokens and component gallery spec.
- Device matrix and first target devices.
- License review; decide GPL-3.0 for Android/runtime.
- Signed manifest format and key generation.
- Spike results:
  - PRoot + Wine `cmd.exe` on one device.
  - Turnip container pack + `vulkaninfo`.
  - `VpnService` + SOCKS5 UDP echo.
  - Compose focus engine prototype.

Exit criteria:

- `assembleDebug` and desktop shell build in CI.
- A written go/no-go on the runtime approach.
- No unresolved licensing blocker.

### Phase 1 - UI shell + Android library (6-8 weeks)

Deliverables:

- Compose design system: colors, type, cards, buttons, focus ring, top bar, bottom nav.
- Home, Library, Game detail, Settings shell, Downloads shell, Network shell, Drivers shell.
- Focus engine with unit tests; controller/keyboard/touch navigation.
- Android app library via `LauncherApps`/`PackageManager`; launch and return.
- Room schema and repositories; mock data behind a debug flag.
- Onboarding flow with device check and permissions.
- Desktop companion shell with device discovery (read-only) and the same visual language.

Exit criteria:

- Controller-only demo on a phone/handheld: navigate home -> library -> game -> launch -> return.
- 60 fps on the target device; no lost focus; back stack correct.
- Screenshot tests for the main screens.
- Desktop discovers a device and shows its specs.

### Phase 2 - Runtime proof (10-14 weeks)

Deliverables:

- PRoot built for Android; rootfs built reproducibly; noexec loader.
- Box64 + Wine x86_64 running a Windows console app.
- DXVK + Turnip container pack + X11 (external Termux:X11 for the spike) rendering a D3D11 demo.
- VKD3D-Proton smoke test.
- One real game running with a controller and audio (audio can be a prototype).
- Runtime pack manifest, installation, and rollback.
- Per-game runtime profile: Wine version, Box64 preset, driver, env vars.
- Session logging and crash diagnostics.

Exit criteria:

- A 3D Windows game runs at 30+ fps on Adreno 740 (8 Gen 2) at 720p, low settings.
- The same game launches twice reproducibly with the same profile.
- Logs identify the runtime/driver versions.
- No root; no manual shell steps for the user.

**Gate:** if no playable 3D game after two attempts (about one quarter), stop and reassess. Options: integrate Winlator/DroidDeck runtime, narrow the product, or extend the spike with a smaller scope.

### Phase 3 - Product runtime (8-12 weeks)

Deliverables:

- Embedded display server (X11/kdrive or an integrated compositor) presenting to a Surface.
- PulseAudio sink module to AudioTrack; volume and device switching.
- Input bridge: touch, controller, keyboard; on-screen control mapper.
- Session foreground service; wakelock; suspend/resume; clean process-tree teardown.
- In-game Quick Access overlay and performance HUD.
- Per-game settings UI wired to the runtime.
- Compatibility database and recommended presets.
- 20-game compatibility pass across at least three devices.

Exit criteria:

- 20 games: at least 12 playable, 5 experimental, 3 unsupported with clear reasons.
- 1-hour session without a crash or orphan process.
- Suspend/resume works for at least half the test set.
- No manual Termux/X11 steps.

### Phase 4 - Per-game networking (4-6 weeks)

Deliverables:

- `TunnelService` with VpnService permission flow.
- WireGuard profiles and lifecycle.
- SOCKS5 profiles with hev-socks5-tunnel; UDP support.
- HTTP CONNECT profile with a clear TCP-only warning.
- Per-game allowlist; kill switch; DNS/IPv6 leak protection.
- Network UI: profiles, test, status, per-game assignment.
- Desktop SOCKS5 relay + QR.
- Test harness: UDP echo, DNS leak, MTU, reconnect.

Exit criteria:

- A UDP multiplayer game works through SOCKS5 and WireGuard.
- Only the target app is tunneled; other apps use the normal network.
- No leaks in the test matrix; kill switch blocks traffic on tunnel loss.
- Reconnect after Wi-Fi/cellular handoff.

### Phase 5 - Desktop companion v1 (6-8 weeks)

Deliverables:

- Tauri app: device dashboard, setup wizard, library, downloads, runtime/drivers, network, logs, settings.
- ADB USB and wireless pairing.
- APK/runtime/driver install with verification.
- Game push with progress; metadata and art import.
- Loopback sync API with token auth; export/import fallback.
- SOCKS5 relay; WireGuard config generation.
- Logs, diagnostics, bug-report ZIP, backups.
- Signed installers for Windows/Linux; macOS later.

Exit criteria:

- Fresh device to playable in <15 minutes (excluding game download).
- Install/update/rollback works without a terminal.
- A bug report ZIP contains everything needed to triage a crash.

### Phase 6 - FEX + ARM64 Wine/Proton (12-20 weeks, parallel R&D)

Deliverables:

- FEX-Emu built for Android/arm64 and integrated with the runtime.
- ARM64 Wine or Proton build with ARM64EC; DXVK/VKD3D ARM64EC builds.
- Benchmark comparison vs Box64 on the same games/settings.
- Compatibility report and a decision: switch, dual-runtime, or stay on Box64.

Exit criteria:

- +30% average fps or materially better compatibility on the benchmark set.
- No regression in stability or startup time.
- The runtime selector can expose both backends per game.

If the gate fails, keep Box64 and revisit in 6 months.

### Phase 7 - Beta and release (8-12 weeks)

Deliverables:

- Security review of PRoot/Wine integration, tunnel secrets, and update signing.
- Fuzzing of pack/manifest parsing; path traversal tests.
- Performance and thermal soak across the device matrix.
- Accessibility pass; localization framework.
- GPL/LGPL source offer and reproducible build documentation.
- F-Droid metadata; GitHub Releases; website.
- Compatibility DB contribution flow.
- Crash reporting (opt-in) and log redaction.
- Rollback and safe mode.

Exit criteria:

- Public beta with a known-issues list.
- No critical security findings.
- All license obligations met.
- Users can recover from a bad runtime/driver update without losing data.

### Later - Store integrations (not in v1)

DroidDeck's headline feature is running the actual Steam client in Big Picture mode. That is a large additional scope: Steam client updates, DRM, friends/cloud, Proton integration, and store authentication. Do not put it on the v1 critical path.

Options, in order of increasing effort:

1. **Import local game manifests** from Steam/Epic/GOG install folders; launch the executable directly. No account integration.
2. **Official APIs for metadata** (Steam Web API, GOG, Epic) with user-provided credentials; library display only.
3. **Run the official store client** inside the runtime, DroidDeck-style. Highest compatibility, highest maintenance and legal complexity.

Add store integration only after the runtime, UI, and networking are stable. Require legal review for DRM and store terms.

## 5. Milestones

| Milestone | Demo | Target |
|---|---|---|
| M0 | Repo builds; decisions signed | Week 3 |
| M1 | Controller-only UI with Android game launch | Week 10 |
| M2 | Windows 3D game running in the owned runtime | Week 26 |
| M3 | Embedded display/audio/input + Quick Access | Week 38 |
| M4 | Per-game VPN/proxy working | Week 42 |
| M5 | Desktop companion setup flow | Week 50 |
| M6 | FEX performance decision | Week 62 |
| M7 | Public beta | Week 70-76 |

These are aggressive but plausible for a 3-4 engineer team. Add 30-50% contingency for OEM/kernel surprises.

## 6. Critical path

```text
PRoot/rootfs -> Box64/Wine -> DXVK/Turnip -> embedded display/audio/input
      -> session UX -> compatibility -> beta
```

Parallel paths:

- UI/design system -> library -> game detail -> Quick Access.
- VpnService -> WireGuard/SOCKS5 -> per-game profiles.
- Desktop ADB -> install/sync -> relay.

The runtime path is the critical path. Staff it first. Do not let UI polish delay the first runtime spike.

## 7. What to cut for an MVP

If the schedule slips, ship this:

- SteamOS-style Home, Library, Game detail, Quick Access.
- Android app library and launch.
- One Windows runtime backend (Box64 + Wine + DXVK + Turnip).
- One Turnip container pack, global default only (no per-game override).
- WireGuard + SOCKS5 profiles, per-game allowlist, kill switch.
- Desktop companion: device check, APK/runtime/driver install, logs.
- No FEX, no gamescope, no FSR, no store integrations, no cloud saves, no emulator management, no WireGuard server.

This MVP is still roughly **6-9 months** with 3 engineers.

## 8. Definition of done for v1

- A new user can install, onboard, and launch a game without a terminal.
- A controller can perform every primary action.
- Windows games run with Vulkan through Turnip; driver packs install and roll back.
- Per-game tunnels work for UDP and TCP; kill switch prevents leaks.
- The desktop companion can set up a device and produce a useful bug report.
- No critical security issues; licenses and source offers are complete.
- The app can recover from a bad runtime/driver update.
- The UI feels like a console, not an Android app with a skin.

## 9. Immediate next tasks

1. Pick two physical targets (e.g., AYN Odin 2 / Snapdragon 8 Gen 2 and a Snapdragon 8 Gen 3 phone).
2. Run a prebuilt Turnip pack + `vulkaninfo` + DXVK demo to validate KGSL and Vulkan features.
3. Build PRoot + Box64 + Wine `cmd.exe` and document every Android restriction encountered.
4. Build a container-glibc Turnip pack and run a D3D11 demo under X11.
5. Prototype the Compose focus engine and Home screen with mock data.
6. Prototype `VpnService` + hev-socks5-tunnel with a UDP echo server.
7. Write the driver pack manifest/signing spec and implement verification.
8. Set up arm64 Docker CI for rootfs/Mesa builds.
9. Get a legal review of GPL/LGPL obligations and distribution.
10. Create the compatibility database schema and seed it with 20 games.

## 10. Budget and schedule reality

- 36-60 person-months for the core v1 (Android + runtime + networking + desktop) with 3-4 engineers over 12-18 months.
- 50-80 person-months if FEX/ARM64 Proton is included.
- A 2-engineer MVP with a narrower scope is roughly 18-24 person-months over 9-12 months.
- Hardware/CI/bandwidth costs are modest; device purchases and QA time dominate.
- The runtime is research-heavy; estimates have wide error bars. Keep the vertical slice and gates to avoid a sunk-cost trap.
