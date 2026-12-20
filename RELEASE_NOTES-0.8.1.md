# Astra 0.8.1

Controller-first Android gaming frontend with an embedded libretro player.
**0.8.1** is a patch release for the 0.8.0 feature set: it fixes physical
controllers whose D-pad is reported only as hat-axis motion and records the
hands-on physical-controller pass.

## Downloads

| Asset | Size | SHA-256 |
|---|---:|---|
| `Astra-0.8.1-full.apk` | 42,881,935 bytes | `822091383323c43ae9f105358b415161b84f8594c8f1118e7402e5c89b4b0fc7` |
| `Astra-0.8.1-libre.apk` | 26,625,990 bytes | `8f78aaf7fa04afc47fae7fa2667e4c30b5f82fafdd7a285d52718215ea111071` |

- **Full** bundles eight libretro cores and is the recommended GitHub build.
- **Libre** contains no core binaries and downloads signed core packs from the
  libretro buildbot. It is the intended F-Droid direction, not F-Droid-ready yet.

Both APKs are v3-signed with certificate SHA-256
`e02868e87d5834fc9d6bac16ec8572aaa2b1bdf5c27126677b77d2ef60aa652a`.
This release is non-debuggable (`versionCode 12`).

## Fixes

- **Xbox-style hat-axis D-pads now work everywhere.** Some pads, including the
  Xbox Wireless Controller, send no `KEYCODE_DPAD_*` key events at all: a D-pad
  press is only `AXIS_HAT_X`/`AXIS_HAT_Y` changing from 0 to ±1 on a generic
  motion event. On 0.8.0 those presses appeared only as raw axis motion and
  never reached the Controller Lab key readout, shell focus navigation, Quick
  Access, remap capture, or the pause menu. The new `DpadHatBridge` converts hat
  changes into synthetic `KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT` events (`ACTION_DOWN`
  on entering a direction, `ACTION_UP` on leaving, diagonals supported, 0.5
  threshold, original event time and device id carried).
  - **Shell and Quick Access:** feeds the Controller Lab so D-pad presses show
    in the live readout, and routes D-pad keys through shell focus navigation,
    Quick Access tabs/rows, and remap capture.
  - **Embedded player:** while the pause menu or another overlay is visible, hat
    motion drives overlay focus and can be bound in Controller mapping; during
    gameplay the existing behavior (hat merged into the left stick) is unchanged.
  - Pads that report real D-pad key events never change a hat axis, so they pass
    through untouched. Bridge state resets on pause and overlay transitions so a
    held direction cannot stick.
- **Physical-controller pass completed.** Checked with a physical Xbox Wireless
  Controller on an AYN Odin 2 Portal (Android 13): all four D-pad directions
  responded in the Controller Lab, D-pad focus worked in Casino Kid II's pause
  menu (each direction pressed twice), A and B responded, Quick Access navigation
  worked, and movement worked in Casino Kid II (Mesen), Gunstar Heroes (BlastEm),
  Vagrant Story (PCSX-ReARMed), and Paper Mario (Mupen64Plus-Next GLES3). No app
  `FATAL EXCEPTION` or ANR was recorded.
- **No stick calibration added.** The physical pass did not report resting drift
  or a range problem, so 0.8.1 stays scope-tight without a calibration wizard. A
  compact per-device center/min/max calibration remains a follow-up only if a pad
  shows drift.

## Install

Requires Android 12 or newer (`minSdk 31`) on `arm64-v8a`.

```powershell
adb install -r Astra-0.8.1-full.apk
```

The release key differs from the debug key. Uninstall any debug build before
installing a release APK. Upgrading from the signed 0.8.0 release keeps app data,
library entries, save states, and the ROM folder grant.

No ROMs, BIOS files, game keys, or copyrighted artwork are included. Point Astra
at a ROM folder you own and supply any BIOS files your cores require.

## Verified on

AYN Odin 2 Portal (QCS8550 / Adreno 740, Android 13 / API 33, 1920×1080).

The signed 0.8.1 Full release installed over 0.8.0 Full (`versionCode 12`,
non-debuggable) with the 1,164-title library and save states preserved. The
physical Xbox Wireless Controller pass confirmed the D-pad bridge in Controller
Lab, Quick Access, the Casino Kid II pause menu, and gameplay in all four
embedded games. Details:
[docs/verification/2026-12-20-device.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.1/docs/verification/2026-12-20-device.md).

For the full 0.8.0 feature list, see
[RELEASE_NOTES-0.8.0.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/RELEASE_NOTES-0.8.0.md).

## Known limitations

- **Controller coverage is one physical pad.** Verification used an Xbox
  Wireless Controller on an AYN Odin 2 Portal; other pad models and D-pad
  encodings were not tested on hardware. Hat-axis bridging assumes directions
  are exposed on `AXIS_HAT_X/Y` with a roughly ±1 range. Per-device stick
  calibration is not implemented.
- Dual-screen support is documented, not implemented. No companion presentation
  is wired and no dual-screen hardware was tested.
- Save states are app-private and core-specific. A slot written by one core is
  marked **DIFFERENT CORE** and cannot be loaded under another core; slots cannot
  be exported or moved between devices.
- Live RetroAchievements account matching is implemented but not confirmed
  against the service (still 0 live matches observed). The web API key is stored
  in app-private preferences, not encrypted at rest.
- The Wine/PRoot runtime, driver injection, and network routing engine are not
  implemented. Their screens stage files or preferences only.
- MAME 2010, MAME 2003-Plus, and Genesis Plus GX are not bundled because of
  their licenses; MAME is downloaded on demand. Some sets need newer BIOS or
  device ROMs.
- F-Droid packaging is not complete. Libre still downloads executable core packs
  at runtime.
- The desktop companion's Tauri native window is unbuilt in this environment.

## License and source

AstraDeck is **GPL-3.0-only**. The complete source for this release is in this
repository tag. Bundled libretro cores and downloadable core packs keep their
own licenses; see
[THIRD_PARTY_NOTICES.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.1/THIRD_PARTY_NOTICES.md) and
[docs/libretro-cores.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.1/docs/libretro-cores.md).

Platform names and logos remain trademarks of their owners and are used only to
identify the system a ROM belongs to.
