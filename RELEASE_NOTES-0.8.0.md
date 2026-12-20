# Astra 0.8.0

Controller-first Android gaming frontend with an embedded libretro player.

## Downloads

| Asset | Size | SHA-256 |
|---|---:|---|
| `Astra-0.8.0-full.apk` | 42,877,211 bytes | `0450fe9296e0d14d026d3f2f22a6e375230e7cce5d573cdc066667788321d5de` |
| `Astra-0.8.0-libre.apk` | 26,621,266 bytes | `2e722d0a8e2412010997f8556dc00dddc227899ea145b8ecb8165b4b4a8a3ec0` |

- **Full** bundles eight libretro cores and is the recommended GitHub build.
- **Libre** contains no core binaries and downloads signed core packs from the
  libretro buildbot. It is the intended F-Droid direction, not F-Droid-ready yet.

Both APKs are v3-signed with certificate SHA-256
`e02868e87d5834fc9d6bac16ec8572aaa2b1bdf5c27126677b7d2ef60aa652a`.
This release is non-debuggable (`versionCode 11`).

## Highlights

- **Instant Resume and Save State Timeline.** Pausing, backgrounding, or exiting
  an embedded session writes an automatic resume point (slot 0) in app-private
  storage. The pause menu now opens a five-slot timeline: slot 0 for the automatic
  resume state plus slots 1–4 for manual checkpoints with load, overwrite, and
  delete confirmation. Game cards, the console carousel, and Game Detail show a
  **RESUME** badge when a matching auto state exists, and the new **Saves** tab on
  Game Detail lists every slot with READY / DIFFERENT CORE / EMPTY status. States
  are keyed per game and core in `files/savestates`; deleting one never touches
  in-game saves or SRAM.
- **Controller Lab.** Quick Access has a new **Lab** tab that reads real Android
  key and joystick events — held buttons, axis bars, mapped pad actions, and the
  reported pad — with a clear readout action and no invented FPS, battery, or
  connection figures. Per-core controller remapping stays there too, plus a
  persisted **Stick deadzone** setting (default 45%, steps from 25% to 65%) that
  controls how far the left stick travels before it counts as a D-pad direction
  in Astra's embedded player. Bindings save as soon as a button is pressed.
- **Ambient Artwork.** The selected game's cached cover glows behind Home, the
  Library wheel, and Game Detail, blurred and dimmed under a palette scrim with a
  560 ms crossfade between selections. **Settings > Appearance > Ambient Artwork**
  offers **Off**, **Subtle** (default), and **Vivid**. It only reuses covers
  already in Astra's app-private box-art cache — nothing is fetched from the
  backdrop — and **Off** restores the pure theme backdrop.
- **Smart Collections.** Library now has a built-in collections row —
  **Recently played**, **Resume ready**, **Unplayed**, and **By platform** — with
  live counts. Collections filter both the wheel and grid, replace the source
  chips while active, and **By platform** adds platform chips that narrow the
  current collection. Each collection has a tailored empty state, **Reset
  filters** clears the collection and query together, and Sort: Recent keeps a
  natural order.
- **Fresh Astra mark and boot sequence.** A new programmatic star-A vector mark
  (two faceted blades, an angular crossbar, and a four-point star apex, drawn in
  a 108 × 108 design space) replaces the raster in-app mark and adapts to the
  active theme palette. The cold-start sequence is now a 14-second observatory
  gate around that mark: a hairline ring with rotating ticks and
  counter-rotating arcs, the blades rising, the crossbar sweeping across, the
  star igniting with a shockwave, a light sheen, then the wordmark and **READY**.
  A tap or any key still skips it. All of it is drawn live in Compose; no
  video, raster logo, or third-party artwork is bundled.
- **Dual-screen direction documented.** [docs/12-dual-screen.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/docs/12-dual-screen.md)
  and [ADR-0007](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/docs/adr/0007-dual-screen.md)
  define the standard-Android-API plan for a second-display companion panel on
  dual-screen handhelds. It is a design and contract only: no dual-screen code
  ships in 0.8.0 and no dual-screen hardware was available to verify.

## Install

Requires Android 12 or newer (`minSdk 31`) on `arm64-v8a`.

```powershell
adb install -r Astra-0.8.0-full.apk
```

The release key differs from the debug key. Uninstall any debug build before
installing a release APK. Upgrading from the signed 0.7.0 release keeps app
data, library entries, and the ROM folder grant.

No ROMs, BIOS files, game keys, or copyrighted artwork are included. Point Astra
at a ROM folder you own and supply any BIOS files your cores require.

## Verified on

AYN Odin 2 Portal (QCS8550 / Adreno 740, Android 13 / API 33, 1920×1080).

The signed 0.8.0 Full release installed over the 0.7.0 lineage (`versionCode 11`,
non-debuggable). Cold start rendered the new vector mark and boot sequence and
accepted a key skip; Library showed the collections row; Game Detail showed the
**RESUME** badge and ambient wash; Resume loaded the automatic slot-0 state
(35,840 bytes) into Mesen, the pause menu opened the Save State Timeline, and
**Exit session** returned to Game Detail with updated playtime and no app
`FATAL EXCEPTION` or ANR. The automatic resume point survived a device reboot
and resumed again. The Smart Collections pass covered NES narrowing under **By
platform**, toggling collections off, **Unplayed** in wheel and grid, the
tailored empty state, **Reset filters**, and D-pad focus into the wheel. The
Controller Lab readout, deadzone steps, and remapping were exercised during the
0.8 development pass; the final release smoke test opened the Lab tab and showed
live input listening. Only the Full release APK was installed for the final
0.8.0 pass; Libre was built and hash-recorded. Details:
[docs/verification/2026-12-20-device.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/docs/verification/2026-12-20-device.md).

## Known limitations

- The physical Xbox controller's sticks, triggers, and every button still need a
  hands-on pass. The 0.8.0 checks used injected key events and touch taps; adb
  cannot inject joystick axis motion, so the Lab's axis bars were verified by
  code path only.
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
own licenses; see [THIRD_PARTY_NOTICES.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/THIRD_PARTY_NOTICES.md) and
[docs/libretro-cores.md](https://github.com/undeadsaints/AstraDeck/blob/v0.8.0/docs/libretro-cores.md).

Platform names and logos remain trademarks of their owners and are used only to
identify the system a ROM belongs to.
