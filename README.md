# Astra

A controller-first Android gaming frontend with a SteamOS-inspired interface, an embedded libretro player, and an owned Wine/Proton runtime roadmap.

> Status: **0.8.1 — physical-controller pass and Xbox-style hat-axis D-pad fix on top of 0.8.0 (Instant Resume and Save State Timeline, Controller Lab, Ambient Artwork, Smart Collections, programmatic star-A mark and 14-second boot sequence).**
> The Android app scans launchable packages and user-granted ROM folders, keeps
> Android apps in a dedicated App Drawer, and forms the game library from ROMs,
> emulators, and future Windows entries. It downloads and verifies emulator
> APKs, Turnip packs, Hangover runtime payloads, and libretro core packs, stores
> network profiles, and runs endpoint reachability tests. ROMs with a matching
> bundled or downloaded core play in-process in Astra's embedded libretro player:
> Mesen, Mesen-S, mGBA, Mupen64Plus-Next GLES3, and the rest of the bundled
> catalog ship in the Full APK, and the Libre APK downloads signed core packs
> from the libretro buildbot. Embedded sessions write an automatic resume point
> (slot 0) in app-private storage and show a **RESUME** badge on cards and game
> pages; Back during play opens a menu with **Resume**, **Save states** (the
> automatic resume point plus four manual checkpoint slots), **Controller
> mapping**, **Restart from beginning**, and **Exit session**. Quick Access adds
> a **Lab** tab with a live Controller Lab readout, per-core remapping, and a
> persisted stick deadzone. The cold-start sequence is a 14-second observatory
> gate that assembles Astra's programmatic star-A vector mark and can be skipped
> by tap or key. Home offers two layouts: the original cover wheel/shelves and
> an ES-DE-inspired console carousel with a dark-tinted crossfading backdrop.
> Library adds built-in **Smart Collections** (Recently played, Resume ready,
> Unplayed, By platform) with live counts, and **Ambient Artwork** (Off / Subtle
> / Vivid in Settings > Appearance) reuses cached covers as a blurred wash on
> Home, the Library wheel, and Game Detail without fetching extra art. Game
> cards show playtime and live RetroAchievements progress without leaving the
> app. The AYN Odin 2 Portal's built-in pad is detected through its AYN USB
> vendor ID so LB/RB work even when no Compose control holds focus. Cartridge
> labels use only cached scraped box art or the game's own title, never invented
> cover art. Dual-screen support is documented in `docs/12-dual-screen.md` and
> ADR-0007 only; no companion UI ships yet. The application ID remains
> `com.astradeck` for update continuity; the visible name and icon are **Astra**.
> The desktop companion has a working loopback ADB bridge for device inspection,
> installs, launches, pushes, and logcat. Packet routing and the Wine execution
> engine are **not implemented**: selecting a network profile never tunnels
> traffic, and Windows games cannot launch.

Signed Full and Libre APKs are attached to
[GitHub Releases](https://github.com/undeadsaints/AstraDeck/releases). See
[RELEASE_NOTES-0.8.1.md](RELEASE_NOTES-0.8.1.md) for highlights, checksums, and
known limitations.

On 2026-12-05 the signed 0.3.2 APK updated an installed 0.3.1 copy on an AYN Odin
2 Portal without losing app data or the SD-card ROM grant. It scanned 1,004 ROMs.
SNES and NES ROMs launched in RetroArch 1.22.2 with Snes9x 2010 and Nestopia. The
SNES detail screen also stored a per-game Snes9x override, passed that core file
to RetroArch, kept the override across a force-stop, and cleared it back to Auto;
Auto then passed Snes9x 2010 again and the game booted. GBA launch is still
unverified because no GBA core is installed on that device, and AstraDeck cannot
inspect RetroArch's private core folder. Only touch input was exercised in the
ROM pass.

On 2026-12-06 the signed 0.4.0 build (`versionCode 6`) installed over the 0.3.2
lineage. The seven-tab navigation, console-style Emulation hub with real platform
counts, and the Apps tab render on the same device. Box art fetching, the new
hand-off close protocol, and the reworked compact shelves still need a full
device pass; they are documented here by implementation, not claimed as verified.

On 2026-12-07 the signed 0.6.0 build (`versionCode 8`) installed over 0.5.0 on
the same device, and Settings reported `v0.6.0`. The library showed 1,022 titles.
NES, SNES, N64, and GBA cartridges rendered with their corrected media
proportions, and SNES ROMs without a cached cover showed only the game title on
the label. A NES launch reached RetroArch with Nestopia and returning reported
the session duration. Both the Settings close action and Quick Access **Exit
game** reported `may still be running`, and RetroArch's process (pid 21769) was
still alive afterward, which matches the documented `killBackgroundProcesses`
boundary rather than claiming a successful close.

On 2026-12-12 the signed 0.7.0 build (`versionCode 10`) installed over the 0.6.0
lineage. The 30-second rocket boot sequence was observed at 3, 10, 16, 22, and 28
seconds and ended on the console carousel; a single tap skipped it immediately.
NES play in Mesen showed the pause menu on Back, a per-core mapping change
(`A` → Button X), persistence across a force-stop, Reset defaults, and an Exit
session confirmation that returned to the detail page with the playtime counter
updated to **Just now**. Paper Mario booted through Mupen64Plus-Next GLES3 with
the same pause and exit flow. The Libre APK installed over Full and downloaded,
built, signed, and installed the Mesen-S and Mesen core packs; Mesen-S then
booted Mystic Quest Legend in-process. The Full APK was then reinstalled over
Libre; with those downloaded packs uninstalled, bundled Mesen and
Mupen64Plus-Next still loaded and N64 pause, mapping, and exit remained intact.
Live RetroAchievements progress still needs a user account and web API key, so
its upload path is implemented but not yet confirmed against the service.

On 2026-12-15 the Full build was rebuilt with the Switch-style App Drawer, the
metallic rocket-A launcher icon and in-app mark, and expanded embedded input.
The drawer's centered console carousel, dimmed neighbors, hero title/metadata,
A–Z jump strip, search, All/Games/Apps filters, and direct package launch were
exercised on-device. Quick Access > Input showed console-specific labels
(Genesis A/B/C/X/Y/Z/Mode and PlayStation Cross/Circle/Square/Triangle/L1/R1/L2/R2/L3/R3),
bound Genesis `A` to Button X, kept that binding across a force-stop and
reinstall, restored defaults, and cancelled capture with Back or Guide without
closing the panel. Gunstar Heroes then ran in bundled BlastEm with
`blastem_io_1 = gamepad6.1` and `blastem_io_2 = gamepad6.2` in logcat, and
Vagrant Story ran in PCSX-ReARMed with `controller port 0 device set to 0x205`
and `Pad1: Auto-enabling dualshock analog mode`. Library showed 1,164 titles and
`Aniimo` still returned zero results. This pass used injected key events, so
the connected Xbox controller's sticks and every physical button still need a
hands-on pass.

On 2026-12-20 the signed 0.8.0 Full release (`versionCode 11`, non-debuggable)
installed over the prior signed 0.7.0 release lineage with app data, the
1,164-title library, and save states intact. Cold start showed the new
programmatic star-A badge and observatory boot sequence, and a key press skipped
to Home. Library showed the Smart Collections row, Game Detail showed the RESUME
badge and ambient wash, and Resume loaded the 35,840-byte automatic slot-0 state
into Mesen. The new pause menu opened Save states, Controller mapping, Restart
from beginning, and Exit session; the automatic resume point survived a device
reboot, Exit session returned to Game Detail with **15 min played · Last played
Just now**, Quick Access > Lab rendered the live Controller Lab, and no app
`FATAL EXCEPTION` or ANR was recorded. The 0.8 development pass also exercised
Save State Timeline slots, Controller Lab binding/deadzone, Ambient Artwork
levels, and Smart Collections filters and empty states on-device. These checks
used injected key events and touch taps, so the physical controller still needs
a hands-on pass. Details:
[docs/verification/2026-12-20-device.md](docs/verification/2026-12-20-device.md).

On 2026-12-20 the signed 0.8.1 Full release (`versionCode 12`, non-debuggable)
installed over 0.8.0 with app data, the 1,164-title library, and save states
preserved, and completed the physical-controller pass. Kernel capture showed the
Xbox Wireless Controller sends its D-pad only as hat axes (`ABS_HAT0X/Y`), never
`KEYCODE_DPAD_*`; 0.8.1's `DpadHatBridge` turns those hat changes into synthetic
D-pad key events for Controller Lab readout, shell/Quick Access navigation,
remap capture, and pause-menu focus while leaving in-game stick behavior intact.
The physical Xbox pad responded for all four D-pad directions in the Lab and
pause menu, A/B responded, Quick Access navigation worked, and movement worked
across Casino Kid II, Gunstar Heroes, Vagrant Story, and Paper Mario; no app
`FATAL EXCEPTION` or ANR was recorded. No resting stick drift was reported, so
no calibration UI was added in 0.8.1. Details:
[docs/verification/2026-12-20-device.md](docs/verification/2026-12-20-device.md).

---

## 1. What we are building

Astra turns a Snapdragon Android handheld or phone into a console-like gaming device:

- **SteamOS-style UI.** A dark, art-first, focus-driven 10-foot interface built around a 3D cover wheel, with library, game pages, downloads, and an in-game Quick Access overlay. Controller-first, touch-friendly, keyboard/mouse aware.
- **One game library.** ROMs and standalone emulators share the game library, Home shelves, and console carousel; installed Android games and utility apps live in their own Switch-style A–Z App Drawer shelf, so the two never mix. Windows game entries arrive when the runtime engine exists.
- **Own runtime.** A no-root PRoot container with Wine, Box64 (v1) and an FEX + ARM64 Wine/Proton track (v2), DXVK, VKD3D-Proton, Zink, and Mesa Turnip.
- **Graphics control.** Signed Turnip driver packs for Adreno 6xx/7xx/8xx, with rollback. This build downloads and stages packs in app-private storage; it does not inject them.
- **Network control.** Per-game WireGuard or SOCKS5/HTTP profiles, with DNS leak protection and a kill switch planned for the routing engine. This build stores profiles and tests reachability only.
- **Desktop companion.** A Tauri 2 + React app with a local Node ADB bridge for device setup, installs, pushes, and diagnostics.

### Current state

| Area | State |
|---|---|
| Android library | Real `PackageManager` scan of launchable activities plus recursive SAF scans of user-granted ROM folders. Android packages stay in the searchable App Drawer; ROMs and emulators form the Library and Home shelves. Entries show real icons, versions, APK/ROM sizes, install dates, and persisted launch history. Native apps and emulators launch through Android intents. ROMs stay in place; ZIP and 7z sets are staged into app cache under their real archive filename only for an embedded session and deleted when that session closes. |
| ROM hand-off | A ROM whose platform matches a bundled or downloaded core opens in Astra's in-process libretro player, with no external emulator. RetroArch keeps its exported `RetroActivityFuture` activity with `ROM` (a `saf://` tree path), `LIBRETRO` (the selected core path), and `CONFIGFILE` extras for ROMs handed to RetroArch; PPSSPP, Dolphin, and Azahar use the generic `ACTION_VIEW` content-URI path. No ROM is copied, renamed, or modified outside the temporary archive staging used by the embedded player. |
| Embedded cores | The Full APK bundles Mesen (NES), Mesen-S (SNES), mGBA (GB/GBC/GBA), Mupen64Plus-Next GLES3 (N64), and the other GPL-compatible catalog cores. The blob-free Libre APK offers the whole catalog from the official libretro Android buildbot: MAME 2010, MAME 2003-Plus, MAME (current), Mesen, Mesen-S, mGBA, BlastEm, GearSystem, Mupen64Plus-Next, PCSX-ReARMed, PPSSPP, Gambatte, and Genesis Plus GX. Each downloaded `.so` is verified by ZIP entry CRC, wrapped in a tiny core-pack APK, signed on device with the Astra core-pack key, and installed through Android's package installer so the library lives in a read-only native library directory. N64 renders through Astra's EGL/GLES3 host and never starts RetroArch. The Launch tab can store a different core per ROM; **Auto** clears it. |
| Box art | Opt-in per-ROM fetch from the keyless public `libretro-thumbnails` GitHub catalog. Matching runs on-device against the ROM filename, selected covers are downscaled to a 900 px WebP in app-private `files/boxart`, and nothing is uploaded. Each platform uses its own public catalog; `rvz` merges the GameCube and Wii indexes. **Find another cover** ranks real catalog entries with token-aware matching and also supports a manual title search, showing region, source, and on-device relevance before download. Covers can be refreshed or removed per game, and Settings > Storage can fetch all missing covers or clear the cache. Leading shelf indices are stripped before matching, with 1900–2099 years protected, and a cartridge without a cached cover shows only the game title instead of invented art. No artwork ships with the app. |
| Emulation and App Drawer | **Emulation** is a console-style shelf with platform chips, recent-first tiles, a focused-game panel, and Play/Details actions; the emulator manager moves behind **Systems**. **App Drawer** is the home for installed `GameSource.ANDROID` packages: a centered Switch-style carousel with 168 dp cells, a raised focused plate, dimmed neighbors, a hero title/metadata block, an A–Z jump strip, search, All/Games/Apps filters, and direct package launch. Android packages are filtered out of Library, Home shelves, and the console carousel; emulators stay under Emulation. |
| Cartridge shelf | Library grid and carousel draw original cartridge shells at real-media aspects: NES 0.90 (120×133 mm, stepped lower corners, portrait label, ribbed grip), SNES 1.55 (136×88 mm, wide low shell, raised center deck, shoulder screws, landscape label), N64 0.77, Genesis 0.79, Game Boy 0.88, GBA 1.72, and DS 1.06. Labels show cached scraped box art or a typographic title only. No manufacturer wordmark, logo, or label artwork is reproduced. |
| Play sessions and emulator close | Astra records the exact package it hands a game to. When the frontend returns, the hand-off is treated as ended and the duration is reported. With release enabled (default), `ActivityManager.killBackgroundProcesses` is called for that one emulator package; this is a background reclaim hint, not a force-stop, and the UI says `may still be running` when Android keeps the process. Embedded sessions count elapsed wall time and persist it to the library when the player closes. During embedded play, Back pauses the core and opens **Resume / Save states / Controller mapping / Restart from beginning / Exit session**; mapping is stored per core in `astradeck_controls`, uses console-specific labels, and Exit writes SRAM and the automatic resume point before finishing. Quick Access > **Lab** edits the same profiles without starting a game: it cycles installed cores, captures a key, resets that core's defaults, adjusts the stick deadzone, and persists immediately. PSX sessions switch the PCSX port to DualShock (`0x205`) so both sticks, L2/R2 and L3/R3 reach the game; BlastEm sessions publish `blastem_io_1 = gamepad6.1` and `blastem_io_2 = gamepad6.2` before `retro_load_game` so Genesis C and Z stay on the shoulders. Settings > Playback keeps the hand-off toggle, a manual close, and a **Force stop in Android settings** row that opens the emulator's App Info page. No root, Shizuku, or accessibility service. |
| Save states and Instant Resume | Embedded save states live in app-private `files/savestates/<sha256(gameId)>.slot<N>.state` with metadata in `astradeck_savestates`; nothing is written to shared storage. Slot 0 is the automatic resume point written when an embedded session pauses, backgrounds, or exits; slots 1–4 are manual checkpoints. The pause menu's **Save states** timeline supports load, save/overwrite, update resume point, and delete confirmation. **RESUME** badges appear on game cards, the console carousel, Library wheel, and Game Detail when slot 0 matches the game's embedded core; Game Detail adds a **Saves** tab listing all five slots with READY / DIFFERENT CORE / EMPTY status and inline delete. States from another core stay visible but are marked **DIFFERENT CORE** and cannot be loaded. Deleting a state never touches SRAM or in-game saves. |
| Controller Lab | Quick Access > **Lab** exposes **Controller Lab**: live input chips and stick/axis readouts fed only by real Android key/joystick events through `ControllerInputMonitor`, the reported pad name, mapped actions, and unmapped held keys, with **Clear live readout** and no simulated FPS, battery, or connection figures. Hat-axis-only D-pads (such as the Xbox Wireless Controller) are bridged by `DpadHatBridge` into real `KEYCODE_DPAD_*` events so they appear in the readout and drive shell/overlay navigation. The same tab keeps per-core button remapping (direct bind on focused rows, Back/Guide cancels capture, Reset defaults) and a persisted **Stick deadzone** (`stick_deadzone` in `astradeck_controls`, default 45%, steps 25/35/45/55/65%) that governs when the left stick counts as a D-pad direction in Astra's embedded player; the right stick stays analog. |
| Ambient Artwork | Settings > Appearance > **Ambient Artwork** selects **Off / Subtle** (default) **/ Vivid** (`ambient_artwork` in `astradeck_ui`). The selected game's cached cover is decoded at 320 px, blurred, and composited under a palette scrim with a 560 ms crossfade on Home (console spotlight or shelves selection), Library wheel, and Game Detail; other tabs keep the pure theme backdrop. It only reuses covers already in app-private `files/boxart` — it never fetches from the backdrop — and games without a cached cover keep the theme backdrop; **Off** restores the pure theme backdrop. |
| Smart Collections | Library's built-in collections row offers **Recently played**, **Resume ready** (matching auto slot-0 state), **Unplayed**, and **By platform** with live counts. Selecting a collection filters both wheel and grid and replaces the source chips; **By platform** adds platform chips that narrow the selected collection. Sort: Recent keeps a natural order, each collection has a tailored empty state and message, and **Reset filters** clears the query and collection together. |
| Android device data | Real manufacturer, model, SoC, ABI, Android/API, RAM, storage, battery, charging, thermal status, network transport, and EGL/Vulkan readings. |
| Downloads | Real HTTPS queue in app-private storage with HTTP Range resume, SHA-256 verification when an upstream digest exists, pause/resume/cancel, and a `dataSync` foreground service. Downloads > Emulators installs APKs, Drivers stages Turnip packs, Runtime stages Hangover payloads, and Cores builds signed core packs. |
| Emulators | RetroArch, PPSSPP, Dolphin, and Azahar registry. Resolves official releases, downloads APKs, hands them to Android's package installer, opens the emulator, or hands a ROM to it. RetroArch core filenames come from a curated per-platform catalog and can be overridden per game; the core itself must already be installed in RetroArch. |
| Themes and presentation | Six original shell themes (`astra`, `neostation`, `neoswitch`, `arcade`, `hanami`, `toon`) with palette and geometry tokens, persisted in `astradeck_ui`. Settings > Appearance also selects a global **Line** or **Cartoon** rendering of the original Astra icon set; cartoon keeps the same glyphs with thicker strokes and a soft shadow, along with the **Shelves** or **Console carousel** Home layout, a 24-hour / 12-hour clock, and **Ambient Artwork**. Interface scale persists as `ui_scale` from 75% to 120% (default 80%). The visible brand is **Astra** with a programmatic star-A vector mark: two faceted blades, an angular crossbar, and a four-point star apex drawn live in Compose (theme palette aware) in the header badge and theme previews; the adaptive launcher icon keeps the metallic rocket-A artwork over solid `#111A29`, and the monochrome A remains available for themed icons. The brand picker previews each mark live and keeps the package ID `com.astradeck`. A 14-second original Compose boot sequence draws an observatory gate around the star-A emblem — rotating ticks and counter-rotating arcs, blades rising, the crossbar sweeping across, the star igniting with a shockwave, a light sheen, then the wordmark and **READY**; it is skippable by tap or any key. No video, raster logo, or third-party artwork is bundled. Display filters are shell-only and never filter another app's emulator video. Home opens on the selected layout; LB/RB cycle destinations, Home returns to Home, and Back unwinds. The destination order is Home, Downloads, Theme Store, Settings, Library, Emulators, App Drawer, Network. There is no bottom navigation. |
| Drivers | Live Turnip catalog from `K11MCH1/AdrenoToolsDrivers`. Packs are verified, extracted, and kept in private staging. They are **not importable by other apps yet** and are never injected globally. |
| Runtime | Live Hangover ARM64 payload metadata and downloads from `AndreRH/hangover`. Files are verified and kept in staging. There is no extraction, PRoot, or Wine execution. |
| Network | WireGuard/SOCKS5/HTTP profile import and storage, per-game assignment, kill-switch preference, and DNS/TCP reachability tests. WireGuard private and preshared keys are discarded at import. No `VpnService`, no routing, no kill switch enforcement. |
| Onboarding and Quick Access | Real hardware, library, emulator, runtime, and profile values. Runtime and routing limitations are stated explicitly; no fake FPS or tunnel status, and Controller Lab shows only live input events. |
| Desktop companion | Settings and Logs pages use a real loopback ADB bridge. Dashboard, Library, Downloads, Runtime, Drivers, and Network are labelled UI prototypes backed by sample data; they show explicit empty states and disabled runtime/tunnel actions. The Tauri native window is unbuilt because Rust/MSVC is unavailable here. |
| Progress and achievements | Per-game playtime accumulates for embedded sessions and observed external launches, and is shown on cards as `N min played · Last played …`. RetroAchievements uses the official web API with the user's username and web API key stored in app-private preferences. Astra caches the console game list (`API_GetGameList.php?i=<consoleId>&f=1`), matches cartridge ROMs locally by MD5 (stripping 512-byte copier headers; byte-swapping `.v64` and word-reversing `.n64` first), and batches progress through `API_GetUserProgress.php`. Cards show progress, mastery badges, and achievement counts without opening a browser. Disc and arcade hashing are not attempted yet. |
| Build | Debug and signed release APKs build. 0.8.1 is `versionCode 12`, min SDK 31, target SDK 36; release builds are non-debuggable. Two flavors share `com.astradeck`: **full** bundles the GPL-compatible cores, **libre** ships no core binaries and provisions them as signed core packs. |
| Device verification | The signed 0.8.0 Full release (`versionCode 11`, non-debuggable) installed over the signed 0.7.0 lineage on an AYN Odin 2 Portal with app data, the 1,164-title library, and save states intact. Cold start rendered the 14-second observatory-gate star-A boot sequence (skipped by a key press) and the new vector badge; Library showed the Smart Collections row; Game Detail showed the RESUME badge and ambient wash; Resume loaded the 35,840-byte automatic slot-0 state into Mesen; the pause menu opened Save states / Controller mapping / Restart from beginning / Exit session; the auto resume point survived a device reboot; Exit session returned to Game Detail with **15 min played · Last played Just now**; Quick Access > Lab rendered the live Controller Lab; and no app `FATAL EXCEPTION` or ANR was recorded. The development pass additionally exercised the Save State Timeline and Saves tab, Controller Lab direct bind/reset/deadzone persistence, Ambient Artwork levels and crossfade, and Smart Collections filters, counts, empty states, Reset filters, and D-pad focus. The 0.8.0 pass used injected key events and touch taps rather than the physical pad; the follow-up 0.8.1 Full release (`versionCode 12`) installed over 0.8.0 and completed the physical Xbox Wireless Controller pass, confirming the hat-axis D-pad bridge in Controller Lab, Quick Access, the Casino Kid II pause menu, and gameplay movement across all four embedded games. |

See [docs/11-implementation-status.md](docs/11-implementation-status.md) for the exact sources, boundaries, and bridge API, and [docs/verification/2026-12-20-device.md](docs/verification/2026-12-20-device.md) for the latest hardware log.

### Trying the Android app

```powershell
cd AstraDeck/android
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The app requests notification permission when downloads start and sends the user to Android's "install unknown apps" screen before the first emulator install. Every APK install still goes through Android's own confirmation sheet.

| Input | Action |
|---|---|
| D-pad / left stick | Move focus; in the console carousel, Left/Right snaps between systems |
| A / Cross / Enter | Activate |
| B / Circle / Back | Back, close overlay, or leave a screen; during embedded play it opens the pause menu |
| LB / RB | Previous / next destination |
| Guide / Mode | Open or close Quick Access |
| Start | Open the current destination's menu |
| Touch | Tap any target; scroll shelves and lists by dragging |

First launch runs an 8-step onboarding overlay; **Skip setup** is always available, and **Settings > Developer > Replay onboarding** runs it again. Destinations are Home, Downloads, Theme Store, Settings, Library, Emulators, App Drawer, and Network, reached with LB/RB or Quick Access > Nav; there is no bottom navigation. The 14-second boot sequence is skippable by tap or key. Box art is opt-in: fetch one cover from a ROM's detail page, or all missing covers from **Settings > Storage**. Emulator hand-off release is in **Settings > Playback**; Ambient Artwork is in **Settings > Appearance**.

### Trying the desktop companion

Requires Node 20+ and Android platform-tools on `PATH` or in a standard SDK location.

```powershell
cd AstraDeck/desktop
npm.cmd install
node bridge/server.mjs   # terminal 1: loopback ADB bridge on 127.0.0.1:19444
npm.cmd run dev          # terminal 2: http://localhost:1420
npm.cmd run build        # type-check + production bundle
```

The bridge resolves adb from `ADB_PATH`, `ANDROID_SDK_ROOT`, `ANDROID_HOME`, `%LOCALAPPDATA%\Programs\android-sdk`, or `%LOCALAPPDATA%\Android\Sdk`, then `PATH`. It binds only to `127.0.0.1`, accepts only the Vite and Tauri origins, and exposes fixed routes rather than an arbitrary shell:

```text
GET  /health
GET  /devices
GET  /devices/:serial/props
GET  /devices/:serial/packages
POST /devices/:serial/install      { "apkPath": "C:\\path\\app.apk" }
POST /devices/:serial/launch       { "packageName": "com.example.app" }
POST /devices/:serial/uninstall    { "packageName": "com.example.app" }
POST /devices/:serial/push         { "localPath": "...", "remotePath": "/sdcard/..." }
GET  /devices/:serial/logcat?lines=250&tag=...
```

`npm.cmd run tauri dev` builds the native window but requires Rust and the Visual Studio C++ build tools. It has not been run in this workspace.

### Release build

The Android release variant is signed from `android/keystore.properties` and `android/keystore/astradeck-release.jks`. Both files are gitignored.

```powershell
cd AstraDeck/android
.\gradlew.bat :app:assembleFullRelease :app:assembleLibreRelease
```

Outputs: `app/build/outputs/apk/full/release/app-full-release.apk` (bundled cores) and `app/build/outputs/apk/libre/release/app-libre-release.apk` (blob-free for F-Droid) — both v3-signed, non-debuggable, min SDK 31, target SDK 36. The current artifacts are version `0.8.1` (`versionCode 12`); sizes and checksums are recorded in [docs/11-implementation-status.md](docs/11-implementation-status.md).

**Back up the keystore and `keystore.properties` securely and never commit them.** Every future update must be signed with the same key; losing it prevents upgrading installed copies.

The release key differs from the debug key, so uninstall any debug build before installing the release APK. Uninstalling clears local app state:

```powershell
adb uninstall com.astradeck
adb install "AstraDeck\android\app\build\outputs\apk\full\release\app-full-release.apk"
```

## 2. Product pillars

| Pillar | What it means |
|---|---|
| Console-first | Every primary action works with a D-pad and two buttons. Touch is a first-class secondary input, not the design target. |
| One game library | ROMs and emulators share one collection with source badges. Android packages live in the App Drawer so game shelves stay console-focused. |
| Own the stack | We own the build pipeline, rootfs, patches, driver packs, and update channel. We use upstream Wine/Proton/Mesa/Box64/FEX rather than reimplementing them. |
| Reversible risk | Every risky subsystem has a fallback: Box64 before FEX, external display server before embedded, SOCKS5 before WireGuard server, native apps before Windows games. |
| Privacy by default | No account, no telemetry, no cloud dependency. Tunnel keys stay on-device or on the user's desktop. |
| Open source | GPL-3.0 for the Android app/runtime integration; permissive components where possible. Sideload/F-Droid distribution, not Play Store. |

## 3. Non-goals for v1

- Rooting or modifying the device.
- Running games with kernel-level anti-cheat.
- Mali, Xclipse, or PowerVR GPUs (Turnip is Adreno-only).
- Bundling games, ROMs, BIOS files, or store credentials.
- A store, cloud gaming, or game streaming.
- Steam/Epic/GOG/Xbox account integration in v1. Windows games are imported from local files; store integration is a later phase (see the build plan).
- Replacing the Android launcher.
- HDR, ray tracing, or 120 fps guarantees.
- Native Android game driver injection (impossible without root; Turnip applies to our runtime and cooperating emulators).

## 4. Target hardware

| Tier | SoC / GPU | Status |
|---|---|---|
| Recommended | Snapdragon 8 Gen 2/3/Elite, Adreno 740/750/830 | Primary development and QA targets |
| Supported | Snapdragon 8 Gen 1, Adreno 730 | Supported, lower settings |
| Experimental | Adreno 6xx, Adreno 710/720 | Driver quirks; community testing |
| Unsupported | Mali, Xclipse, PowerVR | No Turnip path |

Minimum software: **Android 12 (API 31)**, arm64 only, 8 GB RAM, 20 GB free storage for the runtime plus games. Android 14+ requires the developer option **Disable child process restrictions** for PRoot/Wine process trees once that engine ships; the onboarding documents the setting but cannot read or change it.

## 5. Architecture at a glance

```mermaid
flowchart LR
    subgraph Android["Android device"]
        UI["AstraDeck UI<br/>Kotlin + Compose"]
        SESSION["Session service<br/>planned"]
        RUNTIME["Runtime process tree<br/>PRoot + Wine + Box64/FEX<br/>planned"]
        DISPLAY["Display server<br/>X11 / Surface<br/>planned"]
        AUDIO["Audio bridge<br/>planned"]
        INPUT["Input bridge<br/>touch / controller / keyboard<br/>partially: shell focus"]
        VPN["Tunnel service<br/>VpnService + WireGuard / SOCKS5<br/>planned"]
        DRIVERS["Driver manager<br/>Turnip staging<br/>implemented"]
        STORE["Library + profiles<br/>SharedPreferences<br/>implemented"]
    end

    subgraph Desktop["Desktop companion"]
        TAURI["Tauri 2 + React"]
        ADB["Node ADB bridge<br/>loopback only"]
        RELAY["Optional SOCKS5 / WireGuard relay<br/>planned"]
        PACKS["Runtime + driver pack cache<br/>planned"]
    end

    UI --> SESSION
    SESSION --> RUNTIME
    SESSION --> DISPLAY
    SESSION --> AUDIO
    SESSION --> INPUT
    SESSION --> VPN
    UI --> DRIVERS
    UI --> STORE
    DRIVERS --> RUNTIME
    STORE --> SESSION

    TAURI --> ADB
    ADB -->|USB / wireless ADB| Android
    TAURI --> PACKS
    TAURI --> RELAY
    RELAY -.->|tunnel endpoint| VPN
```

## 6. Documentation map

| Document | Contents |
|---|---|
| [docs/01-architecture.md](docs/01-architecture.md) | System components, process model, data model, launch flow, storage, updates, security |
| [docs/02-ui-steamos.md](docs/02-ui-steamos.md) | SteamOS-inspired design system, screens, focus/navigation, Compose implementation |
| [docs/03-runtime-wine.md](docs/03-runtime-wine.md) | PRoot, Box64/FEX, Wine/Proton, DXVK/VKD3D, display, audio, input, performance |
| [docs/04-graphics-turnip.md](docs/04-graphics-turnip.md) | Turnip build matrix, driver pack format, injection, compatibility, rollback |
| [docs/05-networking.md](docs/05-networking.md) | Per-game VPN/proxy architecture, WireGuard, SOCKS5, split tunneling, DNS, kill switch |
| [docs/06-desktop-companion.md](docs/06-desktop-companion.md) | Companion stack, ADB bridge, device tools, packaging, roadmap |
| [docs/07-build-plan.md](docs/07-build-plan.md) | Phased roadmap, estimates, milestones, critical path, first tasks |
| [docs/08-licensing.md](docs/08-licensing.md) | License matrix, GPL/LGPL obligations, distribution, trademarks, content policy |
| [docs/09-testing.md](docs/09-testing.md) | Device matrix, test levels, benchmarks, CI, compatibility database |
| [docs/10-risks.md](docs/10-risks.md) | Risk register and mitigations |
| [docs/11-implementation-status.md](docs/11-implementation-status.md) | Verified download sources, real/stub boundaries, bridge API, release artifact |
| [docs/12-dual-screen.md](docs/12-dual-screen.md) | Dual-screen companion design and verification contract (documented, not implemented in 0.8.1) |
| [docs/libretro-cores.md](docs/libretro-cores.md) | Bundled/downloaded core licenses, files, and upstream source |
| [docs/verification/2026-12-20-device.md](docs/verification/2026-12-20-device.md) | Latest on-device verification record (0.8.0 and 0.8.1 physical-controller pass) |
| [docs/adr/](docs/adr/) | Architecture decision records (including ADR-0007 dual-screen direction) |

## 7. Feasibility warning

This is a large project. A realistic v1 with a small team is **12-18 months**. The riskiest part is not the UI, networking, or driver manager; it is the Windows runtime: PRoot, Wine, x86 translation, graphics, audio, and input on Android without root.

"Own Wine/Proton stack" in this plan means **own the integration and build pipeline**:

- We build and patch Wine/Proton, Box64/FEX, DXVK, VKD3D-Proton, Mesa, and the rootfs ourselves.
- We do not rewrite Wine, Proton, or Mesa from scratch.
- We start with Box64 + x86_64 Wine because it is the shortest path to a working 3D game, then evaluate FEX + ARM64 Wine/Proton for performance.

The build plan includes explicit go/no-go gates so the project does not spend a year on runtime work before proving the core experience.

## 8. Relationship to DroidDeck and Winlator

| Project | Approach | License | What we learn / reuse |
|---|---|---|---|
| DroidDeck | Steam client in a Linux ARM64 rootfs, ARM64 Proton, FEX, gamescope | GPL-3.0 | Public architecture ideas: PRoot, FEX, Turnip, gamescope, per-game settings. No code copied without license review. |
| Winlator | Wine x86_64 under Box64, XServer, Turnip/Zink/VirGL | LGPL-2.1 | Public architecture ideas: Box64 presets, rootfs layout, driver selection. No code copied without license review. |
| AstraDeck (this plan) | Own runtime build pipeline, SteamOS-inspired UI, per-game network profiles, desktop companion | GPL-3.0 | Different focus: console UX, network control, driver management, desktop setup. |

We are not affiliated with either project. If schedule pressure forces integration instead of an owned runtime, Winlator (LGPL-2.1) is the lower-friction fallback; DroidDeck (GPL-3.0) is the performance reference.

## 9. License and trademark note

The Android app, runtime integration, and current desktop companion are licensed under **GPL-3.0**. The desktop companion can be relicensed later because it communicates over ADB and HTTP rather than linking GPL code; that change would need contributor agreement and legal review. See [docs/08-licensing.md](docs/08-licensing.md).

AstraDeck is not affiliated with Valve, Qualcomm, Google, or the DroidDeck/Winlator projects. "Steam", "SteamOS", "Steam Deck", "Snapdragon", and "Adreno" are trademarks of their owners. The UI is **inspired by** SteamOS, not a copy: no Valve fonts, icons, sounds, logos, or artwork will be used.

Platform badges use public-domain wordmarks from Wikimedia Commons for NES, SNES, Nintendo 64, Game Boy, Game Boy Advance, Genesis, Master System, Game Gear, PlayStation, GameCube, Wii, and Nintendo 3DS. PSP and the combined GameCube/Wii category use original letter marks. Platform names and logos remain trademarks of their owners and are used only to identify the system a ROM belongs to. Sources and license details are in [docs/platform-logos.md](docs/platform-logos.md).
