# Astra 0.7.0

Controller-first Android gaming frontend with an embedded libretro player.

## Downloads

| Asset | Size | SHA-256 |
|---|---:|---|
| `Astra-0.7.0-full.apk` | 42,731,383 bytes | `c59822b3a39696ece76753e88f0f94bd283d2684128024678b57d0805839620f` |
| `Astra-0.7.0-libre.apk` | 26,475,438 bytes | `e8e8382aa26ec42a9c6d9ea9eb0a3ad8395d804edb63fa9dd728a47a32425ca1` |

- **Full** bundles eight libretro cores and is the recommended GitHub build.
- **Libre** contains no core binaries and downloads signed core packs from the
  libretro buildbot. It is the intended F-Droid direction, not F-Droid-ready yet.

Both APKs are v3-signed with certificate SHA-256
`e02868e87d5834fc9d6bac16ec8572aaa2b1bdf5c27126677b77d2ef60aa652a`.

## Highlights

- **Switch-style App Drawer.** Installed Android packages live on a centered
  console shelf with a focused plate, dimmed neighbors, hero metadata, an A–Z
  jump strip, search, and All/Games/Apps filters. Android apps stay out of
  Library, Home, and the console carousel.
- **Astra branding.** Metallic rocket-A adaptive launcher icon, in-app Astra
  mark, and a live brand picker. The package ID remains `com.astradeck`.
- **Per-core controller remapping.** Quick Access > Input edits the same
  profiles as the in-game pause menu, with Genesis and PlayStation button names,
  capture cancellation, and Reset defaults.
- **Correct embedded input.** PlayStation sessions switch PCSX-ReARMed to
  DualShock (`0x205`) for both sticks and shoulder/click buttons. Genesis
  sessions give BlastEm 6-button pad options before `retro_load_game`.
- **Embedded playback.** NES, SNES, N64, Genesis, and PlayStation titles run
  in-process through Astra's EGL/GLES3 libretro host. N64 never starts RetroArch.
- **Playtime and RetroAchievements.** Per-game playtime persists locally, and
  cartridge progress can be matched through the official RetroAchievements web
  API. No API key is logged or bundled.
- **Console UI.** Shelves or console-carousel Home layouts, six themes, a
  skippable 30-second boot sequence, and controller-first navigation without a
  bottom nav.

## Install

Requires Android 12 or newer (`minSdk 31`) on `arm64-v8a`.

```powershell
adb install -r Astra-0.7.0-full.apk
```

The release key differs from the debug key. Uninstall any debug build before
installing a release APK.

No ROMs, BIOS files, game keys, or copyrighted artwork are included. Point Astra
at a ROM folder you own and supply any BIOS files your cores require.

## Verified on

AYN Odin 2 Portal (QCS8550 / Adreno 740, Android 13 / API 33, 1920×1080).
Full and Libre build; boot, console carousel, App Drawer, Quick Access remap,
BlastEm Genesis playback, PCSX-ReARMed DualShock playback, Library separation,
and reinstall persistence were exercised. Details:
[docs/verification/2026-12-15-device.md](https://github.com/undeadsaints/AstraDeck/blob/v0.7.0/docs/verification/2026-12-15-device.md).

## Known limitations

- The physical Xbox controller's sticks and every button still need a hands-on
  pass; the 2026-12-15 input checks used injected key events.
- Live RetroAchievements account matching is implemented but not confirmed
  against the service.
- The Wine/PRoot runtime, driver injection, and network routing engine are not
  implemented. Their screens stage files or preferences only.
- MAME 2010, MAME 2003-Plus, and Genesis Plus GX are not bundled because of
  their licenses; MAME is downloaded on demand.
- F-Droid packaging is not complete. Libre still downloads executable core
  packs at runtime.
- The desktop companion's Tauri native window is unbuilt in this environment.

## License and source

AstraDeck is **GPL-3.0-only**. The complete source for this release is in this
repository tag. Bundled libretro cores and downloadable core packs keep their
own licenses; see [THIRD_PARTY_NOTICES.md](https://github.com/undeadsaints/AstraDeck/blob/v0.7.0/THIRD_PARTY_NOTICES.md) and
[docs/libretro-cores.md](https://github.com/undeadsaints/AstraDeck/blob/v0.7.0/docs/libretro-cores.md).

Platform names and logos remain trademarks of their owners and are used only to
identify the system a ROM belongs to.
