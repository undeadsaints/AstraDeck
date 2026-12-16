# Third-party notices

AstraDeck is licensed under **GPL-3.0-only**. See `LICENSE`.

This repository contains or downloads third-party components under their own
licenses. This notice is a summary; the upstream projects and their license
files remain authoritative.

## Bundled libretro cores

The **full** APK bundles Mesen, Mesen-S, mGBA, BlastEm, GearSystem,
Mupen64Plus-Next, PCSX-ReARMed, and PPSSPP. Their licenses and upstream source
repositories are listed in [docs/libretro-cores.md](docs/libretro-cores.md).

The **libre** APK contains no core binaries. It downloads core packs from the
official libretro arm64-v8a buildbot at runtime. The same document lists every
downloadable core, its license, and its upstream source.

## Android dependencies

The Android app uses AndroidX, Jetpack Compose, Kotlin, and Kotlin Coroutines,
primarily under the Apache License 2.0. Their copyright notices and license
texts are available from the respective upstream projects and in the dependency
metadata resolved by Gradle.

## Desktop companion

The desktop companion uses React and React DOM (MIT), Vite (MIT), TypeScript
(Apache-2.0), and Tauri (MIT or Apache-2.0). Their license texts are available
from the upstream projects and installed packages.

## Platform names and marks

Platform names and logos are trademarks of their owners and are used only to
identify the system a ROM belongs to. Sources and license details are in
[docs/platform-logos.md](docs/platform-logos.md).

## Game content

AstraDeck does not bundle ROMs, BIOS files, game keys, store credentials, or
copyrighted box art. Users supply their own legally acquired content.
