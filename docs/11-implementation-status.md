# 11 - Implementation Status

This document records what the **0.8.1** build actually does, where each download
comes from, and which parts are still design-only. It is intentionally stricter
than the roadmap documents: if a subsystem is not wired, it is listed as a
boundary rather than a feature.

Last verified: 2026-12-20.

## 1. Release artifact

Two flavors share `com.astradeck`:

- **full** — GitHub Releases APK. Bundles the GPL-compatible libretro cores.
- **libre** — F-Droid APK. Contains no core `.so` files; each core is downloaded
  from the libretro buildbot, wrapped in a signed core-pack APK, and installed
  through Android's package installer.

| Field | Full | Libre |
|---|---|---|
| Package | `com.astradeck` | `com.astradeck` |
| Version | `0.8.1` (`versionCode 12`) | `0.8.1` (`versionCode 12`) |
| Min / target SDK | 31 / 36 | 31 / 36 |
| APK | `app/build/outputs/apk/full/release/app-full-release.apk` | `app/build/outputs/apk/libre/release/app-libre-release.apk` |
| APK size | 42,881,935 bytes (40.89 MiB) | 26,625,990 bytes (25.39 MiB) |
| Signing | v3, release key (non-debuggable) | v3, release key (non-debuggable) |
| Certificate SHA-256 | `e02868e87d5834fc9d6bac16ec8572aaa2b1bdf5c27126677b77d2ef60aa652a` | same |
| APK SHA-256 | `822091383323c43ae9f105358b415161b84f8594c8f1118e7402e5c89b4b0fc7` | `8f78aaf7fa04afc47fae7fa2667e4c30b5f82fafdd7a285d52718215ea111071` |

Build commands that pass in this workspace:

```powershell
cd AstraDeck/android
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleFullRelease :app:assembleLibreRelease
```

The signed **0.8.1 Full** release (`versionCode 12`, non-debuggable) installed
over the signed 0.8.0 Full release on an **AYN Odin 2 Portal** on 2026-12-20
with app data, the library (1,164 titles), and save states preserved. It adds
`DpadHatBridge`, which turns the hat-axis-only D-pad of an Xbox Wireless
Controller into synthetic `KEYCODE_DPAD_*` events for the Controller Lab,
shell/Quick Access navigation, remap capture, and pause-menu focus. The
physical-controller pass reported all four D-pad directions responding and
displayed in the Lab, physical A/B responding, Quick Access and pause-menu
navigation working, and movement working in Casino Kid II, Gunstar Heroes,
Vagrant Story, and Paper Mario; no app `FATAL EXCEPTION` or `ANR in
com.astradeck` was recorded. Only Full 0.8.1 was installed; Libre 0.8.1 was
built and hash-recorded. The 0.8.1 record is appended to
[`docs/verification/2026-12-20-device.md`](verification/2026-12-20-device.md).

The previous signed 0.8.0 Full release (`versionCode 11`, non-debuggable)
installed over the prior signed release on an **AYN Odin 2 Portal** on 2026-12-20 with app
data, the library (1,164 titles), and save states preserved. Cold start rendered
the new programmatic star-A mark and 14-second observatory boot sequence, and a
key press skipped it to Home. Library showed the Smart Collections row; Game
Detail showed the **RESUME** badge and ambient cover wash; Resume loaded the
automatic slot-0 state (`loaded state: 35840 bytes`, `game loaded, 60.100 fps`)
into bundled Mesen. The pause menu opened **Resume / Save states / Controller
mapping / Restart from beginning / Exit session**; an injected key sequence
confirmed **Restart from beginning**, and **Exit session** returned to Game
Detail with playtime updated to **15 min played · Last played Just now**. The
automatic resume point survived a device reboot and resumed again. Quick Access
> **Lab** rendered the live Controller Lab readout from the injected input
device. No app `FATAL EXCEPTION` or `ANR in com.astradeck` was recorded. Only
Full was installed for the final pass; Libre was built and hash-recorded. The
full pass record is
[`docs/verification/2026-12-20-device.md`](verification/2026-12-20-device.md).

The 0.8 feature pass on development builds covered the rest of the new surface
on the same device: the Save State Timeline (slot-0 automatic resume, manual
slots 1–4, load/overwrite/delete confirmation), the Game Detail **Saves** tab
with READY / DIFFERENT CORE / EMPTY status, the Controller Lab (live input,
direct binding on focused rows, Reset defaults, persisted stick-deadzone
steps), Ambient Artwork (Off / Subtle / Vivid with live crossfade on Home,
Library wheel, and Game Detail; theme backdrop elsewhere), and Smart Collections
(NES narrowing to 136 titles under **By platform**, toggling off to All 1,164,
**Unplayed** at 1,141 in wheel and grid, tailored empty state, **Reset filters**,
and D-pad focus into the wheel). The 0.8 brand art is fully programmatic: a live
Compose vector star-A mark replaces the old raster in the header badge and theme
previews, and the 14-second boot sequence assembles the same geometry inside an
observatory gate.

#### Previous release passes (0.7.0 and earlier)

The signed 0.7.0 Full APK updated the 0.6.0 lineage on an **AYN Odin 2 Portal**
on 2026-12-12. App data and the persisted SD-card ROM grant survived. The
30-second rocket boot sequence was observed at 3, 10, 16, 22, and 28 seconds,
ended on the console carousel, and skipped to Home with a single tap. A NES
cartridge played in Mesen through Astra's embedded libretro player; Back paused
the core and opened **Resume / Controller mapping / Exit session**. A mapping
change (`A` → Button X) persisted across a force-stop, Reset defaults restored
`A = Button B` and `Y = Button X`, and Exit session confirmed, closed the ROM,
returned to the detail page, and updated playtime to `3 min played · Last played
Just now`. Paper Mario booted through Mupen64Plus-Next GLES3 with the same pause
and exit flow. The signed Libre APK then installed over Full and downloaded,
built, signed, and installed the Mesen-S and Mesen core packs. Mesen-S booted
Mystic Quest Legend in-process (`loaded core Mesen-S 0.4.0 (fullpath=0)`), and
both Downloads rows returned to **Installed**. No app `FATAL EXCEPTION` or
`ANR in com.astradeck` was recorded. The pass used touch taps and injected key
events, not the physical controller.

The 0.7.0 APKs were rebuilt on 2026-12-13 with the App Drawer, and Full was
installed over the prior Full build. The drawer listed 12 installed Android
packages in A–Z sections, search narrowed the grid to Chrome, and the Apps filter
showed only the seven utility apps. Activating Chrome launched
`com.android.chrome` directly, with no game-detail detour, and returning to Astra
showed `Just now` playtime on its tile. Library showed 1,017 titles with no
Android filter, and searching for the Android-only title `Aniimo` returned zero
results.

On 2026-12-15 the Full build was rebuilt with the metallic rocket-A launcher
icon, the in-app Astra mark, a Switch-style App Drawer, and expanded embedded
input. The drawer now presents a centered console carousel with 168 dp cells, a
158 dp focused plate, 108 dp rest plates, dimmed neighbors, and a hero
title/metadata block instead of a dense grid. Its A–Z jump strip, search,
All/Games/Apps filters, and direct package launch were exercised on-device.
Quick Access > Input exposed console-specific labels, bound Genesis `A` to
Button X, preserved that override across a force-stop and reinstall, restored
defaults, and cancelled a capture with Back or Guide without closing the panel.
Gunstar Heroes then ran in bundled BlastEm with
`blastem_io_1 = gamepad6.1` and `blastem_io_2 = gamepad6.2` logged before load,
and Vagrant Story ran in PCSX-ReARMed with `controller port 0 device set to
0x205` and `Pad1: Auto-enabling dualshock analog mode`. Library showed 1,164
titles and `Aniimo` still returned zero results. The pass used touch taps and
injected key events; the physical controller's sticks and buttons were not
exercised. The full log for this pass is
[`docs/verification/2026-12-15-device.md`](verification/2026-12-15-device.md).

### 1.1 Hardware verification record (0.8.1)

| Item | Result |
|---|---|
| Device | AYN Odin 2 Portal, serial `f5f8c3e1`, QCS8550, Adreno 740, Android 13 / API 33, arm64-v8a |
| Install | `adb install -r` over signed 0.8.0 Full; `versionCode 12` / `0.8.1`; app data, the 1,164-title library, and the Casino Kid II save state preserved (Game Detail showed **Resume · just now**); final state Full |
| Build | Both flavors rebuilt 2026-12-20; Full 42,881,935 bytes / `822091383323c43ae9f105358b415161b84f8594c8f1118e7402e5c89b4b0fc7`, Libre 26,625,990 bytes / `8f78aaf7fa04afc47fae7fa2667e4c30b5f82fafdd7a285d52718215ea111071`; v3-signed with certificate SHA-256 `e02868e87d5834fc9d6bac16ec8572aaa2b1bdf5c27126677b77d2ef60aa652a` |
| Controller | Physical **Xbox Wireless Controller** (`/dev/input/event7`, vendor `0x2020`, product `0x0112`); kernel `getevent` capture showed D-pad presses only as `ABS_HAT0X/Y` values (`-1`/`0`/`1`) and A/B as key events |
| D-pad fix | `DpadHatBridge` maps `AXIS_HAT_X/Y` (0.5 threshold) to synthetic `KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT` events in `MainActivity` (Lab readout, shell/Quick Access, remap capture) and `EmbeddedPlayerActivity` while an overlay is visible (pause-menu focus, mapping capture); in-game hat-to-left-stick behavior is unchanged, and pads emitting real D-pad keys pass through untouched |
| Controller Lab | Physical D-pad Up, Down, Left, and Right all responded and displayed in the Lab readout; physical A and B responded |
| Pause menu | In Casino Kid II, D-pad Up/Down/Left/Right each pressed twice and focus responded every time; physical A and B responded |
| Shell and Quick Access | Physical D-pad navigation and Quick Access confirmed working |
| Gameplay | Physical D-pad movement confirmed working in all tested games: Casino Kid II (Mesen), Gunstar Heroes (BlastEm), Vagrant Story (PCSX-ReARMed), Paper Mario (Mupen64Plus-Next GLES3) |
| Stick calibration | Not added: no drift or range problem was reported; compact per-device calibration remains a follow-up only if a pad shows drift |
| Stability | No app `FATAL EXCEPTION` or `ANR in com.astradeck` in the last 1,500 logcat lines; top activity `com.astradeck/.MainActivity` |

Not verified in the 0.8.1 pass: other controller models and D-pad encodings,
Libre 0.8.1 installation and core-pack downloads (built and hash-recorded only),
dual-screen companion UI or hardware (design only), live RetroAchievements
account matching, box art matching, emulator APK install, driver/runtime
downloads, network profile import and probes, generic `ACTION_VIEW` ROM
hand-off, and bridge install/push/uninstall.

### 1.2 Hardware verification record (0.8.0)

| Item | Result |
|---|---|
| Device | AYN Odin 2 Portal, serial `f5f8c3e1`, QCS8550, Adreno 740, Android 13 / API 33, arm64-v8a |
| Install | `adb install -r` over the prior signed release; `versionCode 11` / `0.8.0`; app data, library (1,164 titles), and save states preserved; non-debuggable (`run-as` refused: `package not debuggable`); final state Full |
| Build | Both flavors rebuilt 2026-12-20; Full 42,877,211 bytes / `0450fe9296e0d14d026d3f2f22a6e375230e7cce5d573cdc066667788321d5de`, Libre 26,621,266 bytes / `2e722d0a8e2412010997f8556dc00dddc227899ea145b8ecb8165b4b4a8a3ec0` |
| Boot and mark | 14-second observatory-gate sequence rendered on cold start; header badge showed the crisp programmatic vector star-A tile; one injected key skipped to Home |
| Library and collections | 1,164 titles; Smart Collections row with live counts; NES narrowed to 136 under **By platform**; toggling off restored All; **Unplayed** showed 1,141 in wheel and grid; gibberish query showed the tailored empty state; **Reset filters** cleared query and collection; D-pad from a collection chip moved focus into the wheel |
| Ambient Artwork | Settings > Appearance offered Off / Subtle (default) / Vivid; blurred cached-cover wash with 560 ms crossfade on Home, Library wheel, and Game Detail; theme backdrop elsewhere; missing covers fell back without fetching art |
| Embedded resume | Mesen session for Casino Kid II loaded automatic slot 0 (`game loaded, 60.100 fps`; `loaded state: 35840 bytes`); the same state loaded again after a device reboot |
| Pause menu | Resume / Save states / Controller mapping / Restart from beginning / Exit session; D-pad focus moved between rows; **Restart from beginning** confirmed with the restart toast; **Exit session** confirmation returned to Game Detail with **RESUME · just now** and **15 min played · Last played Just now** |
| Save State Timeline | Slot 0 automatic resume written on pause/background/exit; manual slots 1–4; load, overwrite/update resume point, and delete confirmation in the pause menu; Game Detail **Saves** tab shows READY / DIFFERENT CORE / EMPTY with inline delete confirmation; state files live in app-private `files/savestates`, metadata in `astradeck_savestates` |
| Controller Lab | Quick Access > Lab showed live input from Android events (`LIVE INPUT`, `Listening to Virtual` for the injected device), Focus navigation, Guide button, Stick deadzone, per-core bind rows, Reset defaults, and Clear live readout; direct bind, Reset defaults, and persisted deadzone steps were exercised in the development pass |
| Stability | No app `FATAL EXCEPTION` or `ANR in com.astradeck` across boot, Library, Game Detail, resume, pause menu, restart, exit, reboot recovery, and Quick Access; `adb shell input keyevent` occasionally dropped presses, confirmed by retrying/tapping the same targets |

Not verified in this pass: the physical controller's sticks, triggers, and
buttons (and Controller Lab axis bars via real stick motion, since adb cannot
inject joystick axes), dual-screen companion UI or hardware (design only in
0.8.0), Libre 0.8.0 installation and core-pack downloads (built and
hash-recorded only), live RetroAchievements account matching, box art matching,
emulator APK install, driver/runtime downloads, network profile import and
probes, generic `ACTION_VIEW` ROM hand-off (PPSSPP, Dolphin, Azahar), and bridge
install/push/uninstall. Details:
[`docs/verification/2026-12-20-device.md`](verification/2026-12-20-device.md).

### 1.3 0.7.0 baseline record

| Item | Result |
|---|---|
| Device | AYN Odin 2 Portal, serial `f5f8c3e1`, QCS8550, Adreno 740, Android 13 / API 33, arm64-v8a |
| Install | `adb install -r` over the 0.6.0 lineage; `versionCode 10` / `0.7.0`; app data, library, and ROM grant preserved; Full and Libre each installed over the other cleanly; final state Full |
| Final rebuild | Both flavors rebuilt on 2026-12-15; Full 42,731,383 bytes / `c59822b3…9620f`, Libre 26,475,438 bytes / `e8e8382a…25ca1`; Full reinstalled (`lastUpdateTime` 22:52:01) and launched to the console carousel |
| Launch | Cold start `Status: ok`; `com.astradeck/.MainActivity` resumed |
| Boot | Rocket/A sequence observed at 3, 10, 16, 22, and 28 seconds; ended on the console carousel; one tap skipped it |
| Home | Console carousel moved between systems and opened Nintendo 64 into the filtered Library; Wi-Fi/battery/clock status and the system pill rendered |
| Embedded NES | NES cartridge booted in Mesen inside `EmbeddedPlayerActivity`; no RetroArch activity started |
| Pause menu | Back froze render/audio and opened **Resume / Controller mapping / Exit session**; Back resumed |
| Controller mapping | `A` → Button X; the conflicting `Y` was left Unbound; persisted across force-stop; Reset defaults restored `A = Button B`, `Y = Button X`; Done returned to the pause menu |
| Exit session | Confirmation closed the ROM, returned to the detail page, and playtime advanced from `1 min` to `3 min played · Last played Just now` |
| N64 | Paper Mario booted through Mupen64Plus-Next GLES3; pause menu and exit behaved as on NES |
| Libre core packs | Mesen-S and Mesen downloaded from the libretro buildbot, were wrapped in generated template APKs, signed on device, and installed through the package installer; both showed **Installed**; Mesen-S booted Mystic Quest Legend (`AstraDeckCore: loaded core Mesen-S 0.4.0 (fullpath=0)`) |
| Full reinstall | Full installed over Libre; with the downloaded Mesen and Mesen-S packs removed, `Casino Kid II` still loaded bundled Mesen 0.9.9 (`fullpath=1`) and Paper Mario loaded bundled Mupen64Plus-Next 3.0 (`fullpath=0`); pause, mapping, and exit remained intact |
| App Drawer | Switch-style centered console carousel: 168 dp cells, 158 dp focused plate, 108 dp rest plates, dimmed neighbors, hero title/metadata block, A–Z jump strip, search, All/Games/Apps filters, and direct package launch; `chrome` search narrowed to one result and launched `com.android.chrome` |
| Brand mark | Metallic rocket-A adaptive launcher icon rendered on solid `#111A29`; the in-app Astra mark used the 384 px center crop; the monochrome A remained for themed icons |
| Quick Access Input | Console-specific labels rendered for Genesis and PlayStation; Genesis `A` bound to Button X; the override survived force-stop and reinstall; Reset defaults restored it; Back and Guide cancelled capture while leaving Quick Access open |
| BlastEm | Gunstar Heroes booted in bundled BlastEm 1.0.1-pre; logcat showed `core option blastem_io_1 = gamepad6.1`, `core option blastem_io_2 = gamepad6.2`, and `game loaded, 59.923 fps`; Start and A advanced the intro and gameplay |
| PCSX-ReARMed | Vagrant Story booted with a SCPH1001 BIOS; logcat showed `port: 1 device: dualshock`, `controller port 0 device set to 0x205`, and `Pad1: Auto-enabling dualshock analog mode`; Start, Cross, and Triangle advanced the game |
| Library separation | Android packages removed from All/Installed, Home shelves, and the console carousel; no Android filter remains; searching for `Aniimo` returned 0 of 1,164 titles |
| Stability | No app `FATAL EXCEPTION` or ANR across boot, carousel, embedded play, mapping, exit, core-pack install, and the 2026-12-15 pass. One system `surfaceflinger` restart occurred outside Astra and recovered after relaunch. |

Not verified in the 0.7.0 pass: a live RetroAchievements account and web API
key, box art matching, emulator APK install, driver/runtime download, network
profile import and probes, generic `ACTION_VIEW` ROM hand-off (PPSSPP, Dolphin,
Azahar), bridge install/push/uninstall, and the physical controller. Both
flavors were rebuilt for this record; only Full was reinstalled for the
2026-12-15 pass.

## 2. Android: real integrations

### 2.1 Library and app launching

- Enumerates launcher activities through `PackageManager.queryIntentActivities`.
- Excludes AstraDeck itself and disabled packages; hides unupdated system apps
  unless they are games or a registered emulator.
- Reads the real label, version name, first-install time, APK + split sizes, and
  launcher icon.
- Persists launch timestamps in `SharedPreferences` and sorts the library by
  category, recent play, then title.
- Launches packages with `getLaunchIntentForPackage`; optionally opens Android's
  app-info screen and the system uninstall dialog.
- Android packages are isolated from the game library: `GameSource.ANDROID` is
  excluded from Library `All`/`Installed`, both Home layouts, and the console
  carousel. Only the App Drawer lists them.
- There are no Windows entries yet. `GameSource.WINDOWS` remains in the model and
  filters, but the scanner never creates one because no execution engine exists.

The **App Drawer** is the Android-software destination. It presents installed
launchable packages on a centered Switch-style shelf: 168 dp cells with a raised
158 dp focused plate and smaller dimmed 108 dp neighbors, a hero title/metadata
block, an A–Z jump strip, search by title or package name, and All / Games / Apps
filters. Activating a cell launches the package directly instead of opening a
game-detail page. Emulators and ROMs stay in Library and Emulation.

ROM files come from user-granted SAF trees (`ACTION_OPEN_DOCUMENT_TREE`) with
persisted read access. The scanner walks each tree recursively to depth 12 with a
1,500-entry budget, keeps the document URI, tree URI, relative path, size, and
modified time, and maps the extension plus folder name to a platform. ROMs are
never copied, renamed, or modified. They appear in the Library grid/carousel, the
ROM filter, and the Home ROM shelf.

- `.zip` archives are listed but have no mapped RetroArch core, so Play returns an
  error instead of launching.
- `.iso` defaults to Dolphin when installed, then PPSSPP, then Dolphin; folder
  names disambiguate ambiguous formats.
- RetroArch SAF paths use `saf://` plus the percent-encoded tree URI plus the raw
  relative path. AstraDeck grants read access to the tree and document before
  launch, including prefix access for the tree.
- The detail screen's Launch tab offers **Auto** plus the curated cores for a
  handed-off ROM's platform. A non-default choice is stored in `astradeck_data`
  and passed as `LIBRETRO`; **Auto** clears it. This is selection only: AstraDeck
  does not install or inspect RetroArch's cores.
- ROMs whose platform matches a bundled or downloaded Astra core play in
  `EmbeddedPlayerActivity` instead of another app. Cartridge bytes are staged to
  app cache when the core requires a full path, SRAM is written before the player
  finishes, and no RetroArch activity is started.
- Launch history is keyed by ROM id, so two files with the same title in different
  folders keep separate entries. Embedded sessions add elapsed wall time to that
  record, which game cards display as `N min played · Last played …`.

### 2.2 Device readings

`DeviceRepository` reads:

- Manufacturer, model, SoC model/manufacturer, primary ABI, Android release, API.
- Total and available RAM from `ActivityManager`.
- Data-partition used/total storage.
- Battery percentage and charging state.
- Thermal status mapped to Nominal / Light / Moderate / Severe / Critical /
  Emergency / Shutdown.
- Active network transport, validated internet capability, downstream/upstream
  link Kbps, private address, DNS servers, and interface name.
- EGL renderer/vendor/version, GLES version, and best-effort Vulkan version.

Refresh is receiver-driven for battery/power and network changes, with a periodic
poll. Nothing on the device screen is fabricated.

### 2.3 Downloads

`DownloadRepository` plus `DownloadService`:

- Destination: app-private `files/downloads/`.
- HTTPS GET with HTTP Range resume from a `.part` file.
- Pause/resume/cancel per task and for the whole queue; queued work is persisted
  as JSON in `SharedPreferences`.
- SHA-256 is computed and compared **only when a 64-hex digest is available**.
  A mismatch deletes the file and fails the task.
- A `dataSync` foreground service owns progress notifications while work runs.
- On process restart, in-flight tasks return to `QUEUED`; installer handoffs are
  marked complete because Android owns the remaining confirmation.
- Emulator APKs, driver ZIPs, runtime tarballs, and core packs share the queue
  but have different completion paths.
- Core packs add one more step: after the package installer returns, the task
  completes only when `CoreStore` validates the signed pack and its native
  library. On startup, a stale `FAILED` core task is reconciled to `COMPLETE`
  when that pack is already installed, so an interrupted installer confirmation
  does not leave a permanent error.

### 2.4 Emulators

Registry: RetroArch, PPSSPP, Dolphin, and Azahar.

| Emulator | Package | Source | Notes |
|---|---|---|---|
| RetroArch | `com.retroarch.aarch64` (alt: `com.retroarch`) | `https://buildbot.libretro.com/stable/1.22.2/android/RetroArch_aarch64.apk` | Pinned official AArch64 build |
| PPSSPP | `org.ppsspp.ppsspp` | `https://www.ppsspp.org/files/1_20_4/ppsspp.apk` | Pinned official build |
| Dolphin | `org.dolphinemu.dolphinemu` | F-Droid API + repo | Resolves `suggestedVersionCode` from `https://f-droid.org/api/v1/packages/org.dolphinemu.dolphinemu` |
| Azahar | `org.azahar_emu.azahar` | GitHub `azahar-emu/azahar` latest release | Asset pattern `azahar-android-vanilla-*.apk` |

Install flow:

1. Resolve the current release (network or bundled definition).
2. Enqueue the APK download when the user taps Install.
3. Verify SHA-256 if the source supplied a digest (currently GitHub Azahar only).
4. If the exact version is already installed, delete the APK and mark complete.
5. Otherwise hand the file to Android's package installer through `FileProvider`.
6. The user confirms in the system sheet; AstraDeck never silently installs.
7. Launch uses the launcher intent. Opening a ROM uses one of two paths:
   - **RetroArch:** explicit
     `com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture`
     with `ROM`, `LIBRETRO`, and `CONFIGFILE` extras. `ROM` is a RetroArch
     `saf://` path, and `LIBRETRO` is the selected core from the catalog below.
   - **PPSSPP, Dolphin, Azahar:** `ACTION_VIEW` with the selected content URI,
     MIME type, and read permission, scoped to the emulator package.

#### RetroArch core catalog and per-game overrides

The catalog lives in `RetroArchCores.kt`. The first core for each platform is the
automatic match; the others are offered on the detail screen's Launch tab.

| Platform | Automatic core | Curated alternatives | Verification |
|---|---|---|---|
| NES | `nestopia_libretro_android.so` | FCEUmm, QuickNES, Mesen | Booted `Casino Kid (USA)` on the test device |
| SNES | `snes9x2010_libretro_android.so` | Snes9x, Snes9x 2005, bsnes | Booted `Dragon Ball Z-Super Butouden 1`; per-game Snes9x override passed to RetroArch, persisted, and cleared back to Auto |
| N64 | `parallel_n64_libretro_android.so` | Mupen64Plus-Next GLES3, Mupen64Plus-Next GLES2 | Astra embeds Mupen64Plus-Next GLES3 and booted Paper Mario; RetroArch hand-off not exercised |
| Genesis | `genesis_plus_gx_libretro_android.so` | PicoDrive | Hand-off not exercised; core must be installed |
| Game Boy | `gambatte_libretro_android.so` | SameBoy, Gearboy | Hand-off not exercised; core absent on the test device |
| Game Boy Advance | `mgba_libretro_android.so` | VBA-M, gpSP | Hand-off not exercised; neither mGBA nor Gambatte installed |
| PlayStation | `pcsx_rearmed_libretro_android.so` | SwanStation | Hand-off not exercised; core must be installed |

Selecting a non-default core stores `game id → core file` as JSON in
`astradeck_data` under `retroarch_core_overrides`. Selecting **Auto** removes the
entry, and the platform match applies again. The override is read during the ROM
scan, so it survives process restarts, and `EmulatorRepository` passes the chosen
file as the `LIBRETRO` extra. Each hand-off logs
`AstraDeckLaunch: RetroArch core hand-off: <file>` before the activity starts, so
the selected core can be checked in logcat.

Core files live under `/data/user/0/com.retroarch.aarch64/cores/`. AstraDeck cannot
enumerate that directory under scoped storage, so it cannot warn before launch
when a selected core is missing; a missing core is a RetroArch-side failure.
RetroArch owns core installation. `.zip` ROMs have no mapped core and are
rejected by AstraDeck instead of being handed over.

Update status is computed as `installedVersion.startsWith(latest.version) != true`,
which tolerates vendor suffixes without treating every build as an update.

### 2.4.1 Embedded libretro host and core packs

ROMs that match an Astra core open in `EmbeddedPlayerActivity`. The native
`libretro_host.cpp` creates an off-screen EGL pbuffer and FBO, loads the core
with `dlopen`, runs it on its own render thread with GLES3, and copies each frame
with `glReadPixels` into an RGBA buffer that the player draws. Input is fed from
the activity's controller/key handling; audio runs through the core's libretro
audio callback. The host passes ROM bytes through `retro_game_info` when the core
reports `need_fullpath = false`, and stages cartridge files in app cache when it
does. SRAM is saved and the core is unloaded before the activity finishes.

Core sources:

- **Full APK** — bundles BlastEm, GearSystem, Mesen, Mesen-S, mGBA,
  Mupen64Plus-Next GLES3, PCSX-ReARMed, and PPSSPP as `lib*.so` files under
  `src/full/jniLibs/arm64-v8a`. Android loads them from the APK's read-only
  `nativeLibraryDir`.
- **Libre APK** — contains no core binaries. Downloads > Cores lists the
  13-entry catalog from the libretro Android buildbot's arm64-v8a nightly tree:
  MAME 2010, MAME 2003-Plus, MAME (current), Mesen, Mesen-S, mGBA, BlastEm,
  GearSystem, Mupen64Plus-Next, PCSX-ReARMed, PPSSPP, Gambatte, and Genesis Plus
  GX. Each ZIP entry's CRC is verified before use.

Android 10+ refuses to `dlopen` native code from writable app or public storage,
so a downloaded core is installed as an APK. `CorePackBuilder` opens the bundled
template APK for that core from `assets/corepacks/<id>.apk`, adds the renamed
`lib*.so` entry, and signs the result with the Astra core-pack key. The signed
pack is handed to Android's package installer and `CoreStore` then validates the
installed package's signing certificate, native library path, and pinned APK
SHA-256 before the player will load it. Pack ids map to package segments by
replacing non-alphanumeric characters (`mesen-s` → `com.astradeck.corepack.mesen_s`),
and `AndroidManifest.xml` declares every one of the 13 pack packages in
`<queries>` so Android 11+ package visibility can see them.

Controller mapping for embedded cores is stored per core in `astradeck_controls`
as `core_<id>_<RetroPad action> → keycode`, with `-2` recording a deliberate
**Unbound**. The pause menu's **Controller mapping** panel and **Quick Access >
Lab** edit the same profiles. Quick Access cycles installed cores, captures a
bindable controller or keyboard key, resets only that core's profile, and
persists immediately; Back or Guide cancels capture without closing the panel.
Capturing a key that another action already owns leaves the other action
**Unbound** until reassigned. Labels follow the console: Genesis shows
A/B/C/X/Y/Z/Mode, PlayStation shows Cross/Circle/Square/Triangle/L1/R1/L2/R2/L3/R3,
and other cores use the RetroPad names. Genesis profiles omit L2, R2, L3, and R3
because BlastEm exposes only a 3/6-button pad. These mappings apply only to
Astra's embedded cores; other emulators keep their own controller configuration.

Embedded input also adapts the device to the core. PCSX-ReARMed receives
`RETRO_DEVICE_PSE_DUALSHOCK` (`0x0205`) on port 0 after `retro_load_game`, which
enables both analog sticks, L2/R2, and L3/R3; the host supplies the right-stick
axes separately. Before `retro_load_game`, BlastEm receives
`blastem_io_1 = gamepad6.1` and `blastem_io_2 = gamepad6.2` so Genesis C and Z
stay on the shoulders. The native host also accepts a joypad bitmask and
subclassed controller devices.

Hat-axis D-pad bridge: some pads, including the Xbox Wireless Controller, emit
no `BTN_DPAD_*`/`KEYCODE_DPAD_*` key events at all; their D-pad is only
`AXIS_HAT_X`/`AXIS_HAT_Y` values on generic motion events. `DpadHatBridge`
converts those changes (0.5 threshold) into synthetic
`KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT` key events: `ACTION_DOWN` on entering a
direction, `ACTION_UP` on leaving, diagonals supported, original event time and
device id carried, `SOURCE_DPAD`. `MainActivity.dispatchGenericMotionEvent`
feeds the bridge so Controller Lab held/last-key readouts, shell focus
navigation, Quick Access, and remap capture receive the D-pad;
`EmbeddedPlayerActivity.dispatchGenericMotionEvent` bridges hat motion only
while its pause/overlay screen is visible, keeping the in-game
hat-merged-into-left-stick path unchanged. Bridge state resets on activity
pause, pause-menu open, overlay close, and session exit. Pads that emit real
D-pad key events never change a hat axis and pass through untouched.

Save states live in app-private storage only. `SaveStateStore` writes each slot
to `files/savestates/<sha256(gameId)>.slot<N>.state` and keeps metadata (`core`,
`title`, `savedAt`) in `astradeck_savestates`. **Slot 0** is the automatic
resume point written whenever an embedded session pauses, backgrounds, or exits;
**slots 1–4** are manual checkpoints. The pause menu's **Save states** panel
opens the Save State Timeline where a slot can be loaded, saved/overwritten, or
deleted with an explicit confirmation; deleting removes only the app-private
state file and never touches SRAM or in-game saves. Resume indicators count
slot 0 only when its stored core id is blank or matches the game's embedded core;
states written by another core stay visible in Game Detail's **Saves** tab but
are marked **DIFFERENT CORE** and cannot be loaded. The serializer is each
core's libretro `serialize`/`unserialize` through `EmbeddedSession`.

Controller Lab is the **Lab** tab of Quick Access (`QuickAccessOverlay`). It
collects live Android key and joystick events through `ControllerInputMonitor`
(key down/up, generic motion axes, device name) and renders held unmapped keys,
mapped pad actions, and stick directions on the active core — all real events,
with no simulated FPS or battery figures. It keeps per-core remapping on focused
`qa-input-*` rows (tapping a row begins capture directly) and adds a persisted
**Stick deadzone** (`stick_deadzone` in `astradeck_controls`, default `0.45`,
steps `0.25/0.35/0.45/0.55/0.65`) that controls how far the left stick travels
before it counts as a D-pad direction in Astra's embedded player; the right
stick stays analog. Hat-only D-pad motion (for example the Xbox Wireless
Controller) is bridged into D-pad key events by `DpadHatBridge`, so it appears
in the held/last-key readout and drives shell and overlay navigation.
**Clear live readout** resets the readout without changing
bindings, and **Reset defaults** restores only the active core's profile.

### 2.5 Turnip driver staging

- Catalog: `https://api.github.com/repos/K11MCH1/AdrenoToolsDrivers/releases?per_page=10`.
- Assets must start with `Turnip_`/`turnip_` and end with `.zip`.
- The app reads the release asset digest when GitHub provides one, downloads the
  ZIP, verifies it, and extracts it under `files/drivers/<slug>/`.
- Extraction requires `meta.json` and the declared `libraryName` file (`.so`).
- Installed packs expose name, vendor, driver version, minimum API, size, source
  URL, digest, and directory.
- Active pack and per-game overrides are stored preferences only.
- **Boundary:** app-private storage cannot be read by other apps. No export or
  SAF handoff exists yet, so an emulator cannot import a staged pack. Packs are
  never mounted into another process or injected globally.

Point-in-time development check:

| Asset | SHA-256 |
|---|---|
| `Turnip_v26.0.0_R8.zip` | `e634db0f929e2205e95511c769071817d0390180ec72c8e690bc76375e813715` |

The live catalog resolves the newest releases, so a later build may offer a
different asset. The digest shown above is not pinned in code.

### 2.6 Hangover runtime staging

- Catalog: `https://api.github.com/repos/AndreRH/hangover/releases/latest`.
- Asset selection prefers `*_arm64.tar` containing `debian12_bookworm`, then falls
  back to the first `*_arm64.tar`.
- The tarball is downloaded to app-private storage and SHA-256 verified when the
  release asset publishes a digest.
- The completion message says "staged · runtime engine not installed".
- **Boundary:** the tarball is not extracted. There is no PRoot rootfs, no Wine
  binary execution, no Box64/FEX, no DXVK/VKD3D, and no Windows game launch path.

Point-in-time development check:

| Asset | SHA-256 |
|---|---|
| Hangover Debian 12 ARM64 tar | `dd7373202a168b7200cc36627a25b588511f3783756c2661bf4c022be8380aa8` |

### 2.7 Azahar APK check

| Asset | SHA-256 |
|---|---|
| `azahar-android-vanilla-2127.1.apk` | `237e005c31f547b85d2483aa35ad63b789a222c0fc211ec8c93f2cb1c9eda600` |

### 2.8 Themes and presentation

Six original shell themes are selectable in Settings > Appearance and persisted
in `astradeck_ui` under `theme`:

| Key | Name | Character |
|---|---|---|
| `astra` | AstraDeck | Cyan/violet, aurora backdrop, 14 dp cards, 24 dp panels |
| `neostation` | NeoStation | Amber/teal, station grid, 8 dp cards, 18 dp panels |
| `neoswitch` | NeoSwitch | Modern console tiles, 20 dp cards, filled nav selection |
| `arcade` | Arcade | Neon pink/mint, CRT scanlines and cabinet floor, 10 dp cards |
| `hanami` | Hanami | Sakura pink/wisteria, translucent petals, 18 dp cards |
| `toon` | Toon | Ink blue with sunny yellow, comic halftone, 22 dp cards |

`DeckPalette` supplies every shell color; `DeckStyle` supplies backdrop, card,
panel, button, and nav geometry. `AstraDeckTheme` owns the active theme at the app
root. Settings > Appearance selects **Shelves** or **Console carousel** as the
Home layout (`home_layout`) and a **24-hour** or **12-hour** clock
(`clock_format`). Shelves keeps the featured cover wheel and ROM shelf. Console
carousel is an original Astra interpretation for 16:9 landscape handhelds: a
full-bleed dark-tinted backdrop crossfades between systems, system logos sit in a
centered row (focused 1.25x at full opacity, unfocused 0.85x at 50%), a
translucent `[System] • [N] Games` pill sits below, and the bottom bar shows
`[A] Select / [B] Back / [Start] Menu`, with Wi-Fi, battery, and clock at the top
right. D-pad Left/Right snaps between systems with sound and haptic feedback.
System marks are modular placeholder vectors with theme-pack slots, not copied
ES-DE assets. The 14-second boot sequence is original Compose vector art drawn
from the shared star-A geometry: an observatory gate (hairline ring, rotating
ticks, counter-rotating arcs) draws in, the two faceted A blades rise, the
angular crossbar sweeps, the four-point star at the apex ignites with a
shockwave, a light sheen passes, the **ASTRA** wordmark and subtitle settle, and
the sequence ends on **READY**; it is skippable by tap or any key. Library has
grid and carousel modes, ROM/emulator filters, the SAF folder action, and the
Smart Collections row. Destinations are Home, Downloads, Theme Store, Settings,
Library, Emulation, App Drawer, and Network, reached with LB/RB or Quick Access >
Nav; there is no bottom navigation.
The App Drawer is a Switch-style centered console carousel of installed Android
packages with a hero title/metadata block, A–Z jump strip, search, and
All/Games/Apps filters, kept separate from the game Library. The visible brand is
**Astra**: the in-app mark and theme previews draw the programmatic star-A vector
tile (`AstraVectorMark` in `AstraVectorMark.kt`, 108 × 108 design space,
palette-aware, shared with the boot sequence), while the adaptive launcher icon
keeps its metallic rocket-A artwork over solid `#111A29` and the monochrome A
remains available for themed icons. Default art is procedural; fetched box art
is cached separately and is never bundled. No Valve or Nintendo fonts, icons,
sounds, or artwork are bundled.

Library's built-in **Smart Collections** row filters both the wheel and grid:
**Recently played**, **Resume ready** (a matching automatic slot-0 state),
**Unplayed**, and **By platform** (which adds platform chips that narrow the
selected collection). Collections replace the source filter chips while active;
each has its own empty state and message, Sort: Recent keeps a natural order,
and **Reset filters** clears the query and the collection together.

**Ambient Artwork** (Settings > Appearance, `ambient_artwork` in `astradeck_ui`)
selects **Off**, **Subtle** (default), or **Vivid**. The selected game's cached
cover is decoded at 320 px, blurred, and drawn under a palette scrim with a
560 ms crossfade on Home (console spotlight or shelves selection), Library wheel,
and Game Detail; other tabs keep the pure theme backdrop. It never fetches art:
only covers already in app-private `files/boxart` are reused, and games without
one simply keep the theme backdrop.

**Dual-screen support** is documented, not implemented in 0.8.1:
[`docs/12-dual-screen.md`](12-dual-screen.md) and
[ADR-0007](adr/0007-dual-screen.md) define the `DisplayManager` +
`Display.FLAG_PRESENTATION`, lifecycle-aware Compose `Presentation` companion
plan, the reserved `ActivityOptions.setLaunchDisplayId` path for future
full-screen second-display activities, and the planned `dual_screen_mode` pref
(default `off`). No companion UI or presentation code is wired in this build and
no dual-screen hardware was available to verify.

Settings > Appearance also selects a global icon style, persisted as `icon_style`:

- **Line** — the default 1.8 px rounded-stroke glyphs.
- **Cartoon** — the same original AstraDeck geometry with thicker 2.1 px strokes
  and a soft offset shadow. No third-party icon artwork is introduced.

The style flows through `LocalDeckIconStyle` and is applied by the shared
`DeckIcon` composable, so navigation, status, settings, and detail icons change
together.

### 2.9 Box art

- Catalog: the keyless public `libretro-thumbnails` GitHub organizations. Each
  platform key maps to one catalog; `rvz` merges the GameCube and Wii catalogs so
  either disc can match.
- On first fetch for a platform, AstraDeck downloads that catalog's Git-tree JSON
  from `api.github.com`, caches it in app-private storage for 14 days, and falls
  back to a stale index when the network fails.
- Titles are normalized against the ROM filename: three-digit shelf prefixes are
  stripped, region tags are ignored, `&` becomes `and`, common articles are
  dropped, and a fuzzy Levenshtein pass accepts near-exact titles. Region
  preference favors USA/World, then Europe, then Japan.
- The selected PNG is validated, downscaled to at most 900 px, and re-encoded as
  WebP under `files/boxart/`. The decoded bitmap cache is capped at 32 MB.
- Per-game fetch, refresh, remove, a background batch for missing covers, cache
  size reporting, and clear-all live on the ROM detail page and Settings >
  Storage. No artwork file is uploaded, and the ROM is never sent anywhere.
- **Find another cover** opens a real catalog picker. With an empty query the list
  is ranked against the ROM filename using combined Levenshtein and token overlap,
  so abbreviated names can surface near titles. A manual query searches every
  title in that platform's index by token containment. Each row shows the catalog
  name, region tag, source repository, and an on-device relevance percentage.
  Choosing a row revalidates that exact name and repository against the loaded
  index before downloading, so the picker cannot inject an arbitrary URL.

Matching is filename-based, so an abbreviated or translated ROM name can miss.
A miss is reported as a miss; no placeholder is labelled as real artwork, and the
picker's percentage is relevance, not a correctness guarantee.

### 2.10 Emulator hand-off session and close protocol

AstraDeck cannot see inside another app, so the protocol is deliberately narrow:

1. After a successful `startActivity` hand-off, `PlaySessionRepository` records
   the exact package, game title, emulator name, and start time in
   `astradeck_data`.
2. The record is persisted, so a process restart does not lose it.
3. `MainActivity.onResume` treats the next frontend return as the end of the
   hand-off. Round trips under two seconds are cleared silently as a bounced
   intent. Longer sessions produce a duration report and add the elapsed time to
   the game's play statistics.
4. With **Settings > Playback > Release emulator after exit** enabled (default),
   AstraDeck calls `ActivityManager.killBackgroundProcesses` for that one
   package. This is Android's supported background reclaim hint, not a
   force-stop. A process that is still in front, hosts a foreground service, or
   is marked important can survive.
5. The manual **Close last emulator** action sends the same request to the most
   recent emulator package. No other package is ever targeted, and AstraDeck
   refuses to target itself.

AstraDeck adds no root, Shizuku, accessibility service, or hidden API. It cannot
observe an emulator's own Quit menu action, and it cannot send RetroArch an
undocumented quit command. Turning the toggle off keeps the emulator cached.

Embedded sessions bypass this hand-off protocol. `EmbeddedPlayerActivity` owns the
core lifecycle, freezes the render and audio loops when Back opens the native
pause overlay, and writes SRAM before **Exit session** finishes. Elapsed wall
time is added to the same play record, so the card and detail page update as soon
as the player returns.

### 2.11 Playtime and RetroAchievements

`PlayStatsRepository` accumulates per-game totals in `astradeck_data` under
`play_stats_v1`, keyed by `Game.id`. Each entry stores `totalMs`, `sessions`,
`lastPlayedMs`, and `lastSessionMs`; a session only increments the counter after
10 seconds. Embedded play, external emulator hand-offs, and Android app launches
all feed the same record. Cards show `N min played · Last played …` (or hours
past 60 minutes), and Library can sort by playtime.

`RetroAchievementsRepository` uses the official web API. The Settings >
Achievements panel accepts the user's username and **web API key**, stored only
in app-private preferences (`ra_username` plus the key); they are never logged or
bundled. On refresh Astra:

1. Validates the account with `API_GetUserProfile.php`.
2. Fetches and caches `API_GetGameList.php?i=<consoleId>&f=1` for each supported
   cartridge console (NES, SNES, N64, GB, GBC, GBA, Genesis, Master System, Game
   Gear), reusing a stored list when the network fails.
3. Hashes matching local ROMs: 512-byte copier headers are stripped, `.v64` is
   byte-swapped, `.n64` is word-reversed, and plain cartridge dumps use their file
   MD5. Disc and arcade images are deliberately skipped because their
   RetroAchievements recipes differ.
4. Matches those MD5s against the cached game lists and batches the matched game
   IDs through `API_GetUserProgress.php`.
5. Caches the resulting awarded/total counts on device, so cards keep showing the
   last known progress offline.

Cards and the detail page render progress bars, achievement counts, and a mastery
badge when every achievement is earned. No browser or external app is opened, and
nothing is uploaded to a third party chosen by Astra. The upload path is
implemented but has not been confirmed against a live account; see section 5.

## 3. Network profile semantics

Profiles are stored as JSON in `SharedPreferences`; they never open a socket
except during an explicit reachability test.

### WireGuard import

- Requires `[Interface]` and `[Peer]` sections plus a non-empty `Endpoint`.
- Parses the endpoint into host and port (default 51820).
- Replaces `PrivateKey` and `PresharedKey` values with `<discarded>` before the
  redacted configuration is stored. The rest of the text (addresses, DNS, public
  keys, allowed IPs) remains available for display.
- Status copy: "Imported · private key discarded · routing engine not installed".

### SOCKS5 / HTTP import

- Accepts `socks5://`, `socks5h://`, `http://`, `https://`, or a bare host:port
  (normalized to `socks5://`).
- Defaults to port 1080 for SOCKS, 8080 for HTTP.
- Credentials are not used for routing because no proxy client exists.

### Reachability test

| Protocol | Test | Result copy |
|---|---|---|
| WireGuard | DNS resolve endpoint, then HTTPS GET `https://connectivitycheck.gstatic.com/generate_204` | "Endpoint resolves · internet X ms · no tunnel" |
| SOCKS5 / HTTP | DNS resolve endpoint, then TCP connect to host:port | "Proxy reachable · X ms · no tunnel" |

The latency value is elapsed time for that probe. It is **not** tunnel latency,
and a successful probe does not mean traffic is routed.

### Preferences that do nothing yet

- Active profile: stored and displayed, but no packet is routed.
- Kill switch: stored boolean only; it cannot block traffic.
- Per-game assignment: stored and shown on the game page; it does not alter
  Android networking.

## 4. Desktop ADB bridge

`desktop/bridge/server.mjs` is a local Node process with no npm dependencies.

### Runtime setup

```powershell
cd AstraDeck/desktop
node bridge/server.mjs
```

Defaults to `127.0.0.1:19444`. Override the port with
`ASTRADECK_BRIDGE_PORT`; override adb with `ADB_PATH`.

### Routes

| Method | Route | Argument validation |
|---|---|---|
| GET | `/health` | Runs `adb version` and `adb devices -l` |
| GET | `/devices` | `adb devices -l` |
| GET | `/devices/:serial/props` | Serial restricted to safe characters |
| GET | `/devices/:serial/packages` | `pm list packages -3 -f` |
| POST | `/devices/:serial/install` | `apkPath` must be an existing local `.apk` |
| POST | `/devices/:serial/launch` | `packageName` restricted to `[A-Za-z0-9._]+` |
| POST | `/devices/:serial/uninstall` | Same package-name rule |
| POST | `/devices/:serial/push` | Local file must exist; remote path under `/sdcard`, `/storage`, or `/data/local/tmp`, no `..` |
| GET | `/devices/:serial/logcat` | `lines` 1..4000; `tag` restricted to `[A-Za-z0-9_.-]+` |

### Security posture

- Listens on loopback only.
- Allows only `http://localhost:1420`, `http://127.0.0.1:1420`,
  `tauri://localhost`, and `https://tauri.localhost` origins.
- Request bodies are capped at 1 MiB.
- No arbitrary shell endpoint. Each route maps to a fixed adb command.
- Commands time out per action (10 s health, 240 s install, 600 s push).

### Bridge smoke test

Performed in this workspace with adb installed and no device attached:

- `/health` returned `ok: true`, adb version `1.0.41`, zero devices.
- `/devices` returned an empty device list and `online: 0`.
- An unknown device action returned HTTP 404.
- An install request with a missing APK returned HTTP 400 with the resolved path.

Repeated with an AYN Odin 2 Portal attached:

- `/health` returned `ok: true` with three online transports (USB, wireless, mDNS).
- `/devices` listed serial `f5f8c3e1` and `192.168.1.217:34641` as `device`.
- `/props` returned the AYN Odin 2 Portal summary (`QCS8550`, Android 13, SDK 33,
  `arm64-v8a`) plus the raw property set.
- `/packages` returned 16 third-party packages, including `com.astradeck` and
  `com.retroarch.aarch64`.
- `/launch` with `com.astradeck` brought the app to the front.
- `/logcat` returned parsed entries with time, level, tag, and message.
- Install, push, and uninstall were not exercised against hardware.

### Desktop page status

| Page | Backing |
|---|---|
| Settings | Real bridge health, devices, properties, packages, install, launch, push, uninstall |
| Logs | Real logcat polling, device snapshot, local filtering, export, redacted diagnostics JSON |
| Dashboard, Library, Downloads, Runtime, Drivers, Network | Labelled prototypes backed by `desktop/src/data.ts` sample data. Each page shows a sample-data banner and honest empty states; runtime/tunnel actions are disabled. No page claims an active tunnel, installed runtime, mounted driver, or live transfer. |

## 5. Known boundaries

1. **No routing engine.** There is no `VpnService`, no WireGuard handshake, no
   SOCKS client, no split tunneling, and no enforced kill switch.
2. **No Windows execution.** Hangover payloads are staged only. No PRoot, Wine,
   Box64/FEX, DXVK, VKD3D, display server, or audio bridge.
3. **No driver handoff.** Staged Turnip packs cannot be imported by emulators
   yet; an explicit export/SAF flow is future work.
4. **No libretro core injection into RetroArch.** Android 11+ scoped storage
   prevents writing into RetroArch's private directory; RetroArch manages its own
   cores. Astra's own downloaded core packs are installed as separate signed APKs
   instead, which is the supported path for the embedded player.
5. **Partial emulator verification.** RetroArch and PPSSPP use pinned direct
   URLs without an upstream digest; Dolphin uses F-Droid without a digest. Only
   GitHub releases that publish `digest` are hash-verified.
6. **Desktop Tauri build unverified.** Rust/MSVC is absent, so only the Vite
   bundle and the Node bridge are exercised.
7. **Most desktop pages remain labelled prototypes.** They render sample data,
   but runtime/tunnel actions are disabled and the pages no longer claim live
   state.
8. **RetroArch core presence is still opaque.** Scoped storage hides RetroArch's
   core directory, so AstraDeck cannot confirm that a RetroArch hand-off core
   exists before launch. Astra's own core packs are validated by package name,
   signature, native library, and pinned hash, so that path fails visibly instead
   of loading unknown code.
9. **ROM launch verification is still narrow.** Embedded NES, SNES, N64,
   Genesis (BlastEm), and PlayStation (PCSX-ReARMed) were verified on hardware,
   including pause, mapping, and exit where exercised. Game Boy/GBC, GBA, and PSP
   embedded play were not exercised, and the generic
   PPSSPP/Dolphin/Azahar `ACTION_VIEW` path was not hardware-verified in this
   pass. The physical Xbox Wireless Controller pass on 0.8.1 covered the D-pad
   (through the hat-axis bridge), face buttons, Quick Access navigation,
   pause-menu navigation, and gameplay movement in those four embedded games;
   only that pad model and this Odin 2 Portal were tested. Per-device stick
   calibration is not implemented because no drift or range problem was
   reported; it remains a follow-up only for pads that show one.
10. **Playtime is Astra-observed only.** Embedded sessions measure wall time; an
    external emulator hand-off is bounded by the time the frontend is away. Time
    spent inside another app after Astra returns, or play launched outside Astra,
    is not observed. Android does not expose another app's foreground time.
11. **Emulator close is best-effort.** The only public mechanism used is
    `ActivityManager.killBackgroundProcesses` for the exact launched package.
    Android does not permit one app to force-stop another; a foreground or
    important process may survive, and AstraDeck cannot observe an emulator's own
    Quit action. No root, Shizuku, or accessibility path is used.
12. **Box art matching is filename-based.** Very abbreviated, translated, or
    hacked ROM names can miss the public catalog. A miss is reported; AstraDeck
    never substitutes unrelated artwork or claims a match.
13. **RetroAchievements live sync is unverified.** The client, local hashing,
    caching, and card rendering are implemented, but no live matching was
    confirmed in the 0.8.0 pass (still 0 matches observed), and the web API key
    is stored in app-private preferences without encryption at rest. A rejected
    key, a changed API response, or an offline refresh is reported in the
    Achievements panel without erasing saved progress.
14. **Disc and arcade achievement matching is absent.** RetroAchievements hashes
    for disc images and arcade sets are not the plain file MD5, so those
    platforms are skipped rather than matched incorrectly.
15. **Save states are core-specific and app-private.** Slots cannot be exported
    to other apps or moved between devices. A state written by a different core
    is marked **DIFFERENT CORE** and cannot be loaded until the matching core is
    active. Deleting a state removes only its file; SRAM and in-game saves are
    untouched.
16. **Dual-screen support is design-only.** `docs/12-dual-screen.md` and
    ADR-0007 record the plan, but no `Presentation`/companion UI is wired and no
    dual-screen hardware was available to test. Android devices or OEM modes
    that hide the second panel from `DisplayManager` are out of scope without
    vendor SDKs.
17. **Ambient Artwork is cache-only.** It reuses only covers already downloaded
    into app-private `files/boxart`; it never fetches artwork and games without
    a cached cover show the plain theme backdrop. It is applied only to Home,
    Library wheel, and Game Detail.
