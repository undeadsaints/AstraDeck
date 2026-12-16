# Libretro cores bundled or downloaded by Astra

Astra does not bundle ROMs, BIOS files, keys, or game artwork. Core binaries are
third-party works under their own licenses.

## Bundled in the Full APK

These eight libraries ship in `android/app/src/full/jniLibs/arm64-v8a`. They are
loaded from the installed APK's read-only native library directory.

| Core | File | License | Upstream source |
|---|---|---|---|
| Mesen | `libmesen_libretro.so` | GPL-3.0 | https://github.com/libretro/Mesen |
| Mesen-S | `libmesen-s_libretro.so` | GPL-3.0 | https://github.com/libretro/Mesen-S |
| mGBA | `libmgba_libretro.so` | MPL-2.0 | https://github.com/libretro/mgba |
| BlastEm | `libblastem_libretro.so` | GPL-3.0 | https://github.com/libretro/blastem |
| GearSystem | `libgearsystem_libretro.so` | GPL-3.0 | https://github.com/drhelius/Gearsystem |
| Mupen64Plus-Next | `libmupen64plus_next_gles3_libretro_android.so` | GPL-2.0 | https://github.com/libretro/mupen64plus-libretro-nx |
| PCSX-ReARMed | `libpcsx_rearmed_libretro.so` | GPL-2.0 | https://github.com/libretro/pcsx_rearmed |
| PPSSPP | `libppsspp_libretro.so` | GPL-2.0-or-later | https://github.com/hrydgard/ppsspp |

The corresponding source for these GPL/MPL works is available from the upstream
repositories above. If you need the exact source revision used for a tagged
Astra binary, open an issue on the Astra repository.

## Downloadable core packs

The Libre flavor ships no core binaries. The Full flavor also offers these as
optional downloads. Each core is fetched from the official libretro arm64-v8a
buildbot, wrapped in a generated APK on-device, and installed through Android's
package installer.

| Core | Buildbot file | License | Upstream source |
|---|---|---|---|
| MAME 2010 | `mame2010_libretro_android.so` | MAME 0.139 non-commercial | https://github.com/libretro/mame2010-libretro |
| MAME 2003-Plus | `mame2003_plus_libretro_android.so` | MAME 0.78 non-commercial | https://github.com/libretro/mame2003-plus-libretro |
| MAME (current) | `mamearcade_libretro_android.so` | GPL-2.0-or-later | https://github.com/libretro/mame |
| Mesen | `mesen_libretro_android.so` | GPL-3.0 | https://github.com/libretro/Mesen |
| Mesen-S | `mesen-s_libretro_android.so` | GPL-3.0 | https://github.com/libretro/Mesen-S |
| mGBA | `mgba_libretro_android.so` | MPL-2.0 | https://github.com/libretro/mgba |
| BlastEm | `blastem_libretro_android.so` | GPL-3.0 | https://github.com/libretro/blastem |
| GearSystem | `gearsystem_libretro_android.so` | GPL-3.0 | https://github.com/drhelius/Gearsystem |
| Mupen64Plus-Next | `mupen64plus_next_gles3_libretro_android.so` | GPL-2.0 | https://github.com/libretro/mupen64plus-libretro-nx |
| PCSX-ReARMed | `pcsx_rearmed_libretro_android.so` | GPL-2.0 | https://github.com/libretro/pcsx_rearmed |
| PPSSPP | `ppsspp_libretro_android.so` | GPL-2.0-or-later | https://github.com/hrydgard/ppsspp |
| Gambatte | `gambatte_libretro_android.so` | GPL-2.0-or-later | https://github.com/libretro/gambatte-libretro |
| Genesis Plus GX | `genesis_plus_gx_libretro_android.so` | Genesis Plus GX non-commercial | https://github.com/libretro/Genesis-Plus-GX |

Buildbot source: https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/

The core-pack APK signing key in `android/app/src/main/assets/corepacks/` exists
so Astra can install a generated pack without a separate file host. It is
extractable from the APK by design; treat core-pack signatures as an integrity
check, not as a secret.
