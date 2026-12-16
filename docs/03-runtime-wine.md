# 03 - Windows Runtime: PRoot, Wine/Proton, Box64/FEX

This is the highest-risk subsystem. The goal is a no-root Android runtime that can launch Windows games with working Vulkan graphics, audio, and controller input, then expose per-game controls through the frontend.

> **0.3.2 status:** only the Hangover ARM64 tarball download and SHA-256 staging
> exist. Nothing in this document executes yet: no PRoot rootfs, Wine, Box64/FEX,
> DXVK, VKD3D, display server, or audio bridge. See
> [11-implementation-status.md](11-implementation-status.md).

## 1. Strategy

We own the **integration and build pipeline**, not a from-scratch reimplementation of Wine or Mesa.

```text
Android app
  └── Session service
        └── PRoot (rootfs isolation)
              ├── Box64 (x86_64 -> ARM64)         v1
              │     └── Wine x86_64
              │           ├── DXVK (D3D9/10/11 -> Vulkan)
              │           ├── VKD3D-Proton (D3D12 -> Vulkan)
              │           └── Zink (OpenGL -> Vulkan)
              ├── FEX-Emu (x86_64 -> ARM64)       v2 performance track
              │     └── Wine/Proton ARM64
              ├── X11 display server
              ├── PulseAudio -> Android AudioTrack
              └── Input bridge (touch / controller / keyboard)
```

### Why Box64 first

| Factor | Box64 + Wine x86_64 | FEX + ARM64 Wine/Proton |
|---|---|---|
| Time to first 3D game | Weeks to a few months | Months |
| Wine build | Standard x86_64 Wine | Custom ARM64/ARM64EC Wine/Proton |
| DXVK/VKD3D | Standard x86_64 Windows DLLs | ARM64EC builds and thunks |
| Performance | Wine itself is translated; higher CPU cost | Wine is native; game code only is translated |
| Compatibility | Proven by Winlator-class projects | Proven by DroidDeck, but fewer public builds |
| Risk | Medium | High |

**Decision:** v1 uses Box64 + x86_64 Wine. v2 evaluates FEX + ARM64 Wine/Proton. Do not start with FEX unless the performance gate fails and the team has the required ARM64 Wine expertise.

## 2. Android constraints that shape the runtime

### 2.1 No exec from app data (Android 10+)

Android blocks `execve()` on files in app-private data. The runtime has three ways to execute code:

1. **Native library directory.** Package helper executables as `lib*.so` with `android:extractNativeLibs="true"`. The loader extracts them to `nativeLibraryDir`, which is executable. Good for PRoot, Box64, small loaders.
2. **Memfd + exec.** Copy an ELF into an anonymous `memfd_create()` file and `fexecve()` it. Works only if SELinux allows exec from memfd on the device; test per OEM.
3. **Mmap loader.** A small static loader maps the ELF, applies relocations, and jumps to its entry point. This is the fallback for large guest binaries on noexec storage.

Wine's Windows PE files are not `execve`-ed; Wine loads them as images, so they do not need the noexec workaround. Linux ELF helpers (X server, PulseAudio, box64, wine loader) do.

**Plan:** ship PRoot, Box64, the ELF loader, and small helpers as native libs. Use the loader for guest ELFs in the rootfs. Validate on Android 12-16 and at least three OEMs.

### 2.2 PRoot and ptrace

PRoot uses `ptrace` to intercept syscalls and translate paths. It is not a kernel namespace and not a security boundary.

- Build PRoot for Android arm64 with the NDK.
- Patch for Android's `ptrace` restrictions and `wait4` behavior.
- Use `--link2symlink` for rootfs compatibility.
- Bind mount only what is needed: `/dev`, `/proc`, `/sys`, the game folder, the driver folder, and the rootfs.
- Do not bind the app's private data directory wholesale; expose only the prefix and logs.
- PRoot adds syscall overhead. Keep hot paths (game asset I/O) on bind-mounted real filesystems, not on emulated paths.

### 2.3 Child process restrictions

Wine, Box64, and PRoot spawn many processes. Android 12/13 and 14+ may kill "phantom" child processes.

- On Android 14+, the user must enable **Developer options > Disable child process restrictions**. Detect the setting where possible and guide the user.
- On Android 12/13, the limit can be raised via ADB/Shizuku (`settings put global settings_enable_monitor_phantom_procs false` on some builds). Offer an optional Shizuku-assisted fix; never require root.
- Use a foreground service with a persistent notification for the whole session.
- Keep the process count low: one Wine server, one game process, one display server, one audio process, one input bridge.

### 2.4 Storage

- Wine needs POSIX paths. SAF URIs are not enough.
- Prefer real paths under `/storage/emulated/0/AstraDeck/...` or `/storage/XXXX-XXXX/...`.
- Request `MANAGE_EXTERNAL_STORAGE` in the sideload build; explain why. On Play Store builds this permission is restricted, which is one reason we distribute outside Play.
- For users who only grant SAF, copy games into app storage on import. This doubles storage but works.
- Keep the rootfs and prefixes on internal storage for speed; games can live on SD cards.

### 2.5 GPU and kernel

- Turnip requires `/dev/kgsl-3d0` and a compatible KGSL kernel driver.
- Some OEM kernels restrict ioctls or power levels; test the exact device.
- Adreno 8xx support requires Mesa 26+; Adreno 710/720 have known quirks.
- The system Vulkan driver is usually too old for DXVK (Vulkan 1.3 + features). Turnip is the primary path.

### 2.6 16 KB page sizes

Android 15+ devices may use 16 KB memory pages. Build all native libraries with 16 KB alignment:

```text
-Wl,-z,max-page-size=16384
```

Use NDK r27+ and verify with `zipalign -c -P 16` and `llvm-readelf -l`.

## 3. Rootfs

### 3.1 Base

Debian arm64 (stable) minimal, built reproducibly with `debootstrap` or `mmdebstrap`. Avoid non-free firmware and unnecessary services.

Required packages:

- `libc6`, `libstdc++6`, `libgcc-s1`
- `libx11-6`, `libxext6`, `libxrandr2`, `libxi6`, `libxcursor1`, `libxfixes3`, `libxrender1`
- `libfreetype6`, `libfontconfig1`, `fonts-dejavu-core`
- `libpulse0`, `libasound2`
- `libvulkan1`, `libgl1`, `libegl1`, `libgles2`
- `libdrm2`, `libgbm1`, `libudev1`
- `ca-certificates`, `tzdata`
- `libdbus-1-3` (some installers)
- `cabextract`, `p7zip-full` (installer support)

Do not include a desktop environment or browser in the base rootfs; keep it under ~600 MB compressed.

### 3.2 Layout

```text
/opt/astradeck/
  wine/                 # our Wine build
  box64/                # box64 binary + libs
  dxvk/                 # DXVK DLLs and config templates
  vkd3d/                # VKD3D-Proton DLLs
  mesa/                 # Turnip + Zink (container variant)
  display/              # X server binaries
  audio/                # PulseAudio + sink module
  input/                # input bridge
/home/deck/
  prefixes/<game-id>/   # Wine prefixes
  .cache/
```

The rootfs is read-only at runtime except for `/home/deck`, `/tmp`, and `/var`. PRoot bind mounts a writable overlay for those paths.

### 3.3 Build and delivery

- Build in an arm64 Docker container (or cross-build with a verified toolchain).
- Produce `rootfs-<version>.tar.zst` with a manifest (package list, hashes, build ID).
- Sign the manifest; verify before extraction.
- Extract atomically to `files/rootfs/<version>/` and switch a symlink after verification.
- Keep the previous version for rollback.

## 4. PRoot

### 4.1 Build

```bash
# NDK r27+, arm64
export NDK=$ANDROID_NDK_HOME
export TOOLCHAIN=$NDK/toolchains/llvm/prebuilt/linux-x86_64
export TARGET=aarch64-linux-android
export API=31

./configure --host=$TARGET --prefix=/ --enable-static \
  CC=$TOOLCHAIN/bin/${TARGET}${API}-clang \
  CFLAGS="-O2 -fPIE -pie -Wl,-z,max-page-size=16384"
make -j$(nproc)
```

Patch notes:

- Android's `ptrace` allows tracing only descendants; PRoot already does this.
- `wait4` and `SIGCHLD` handling need Android-specific fixes.
- `--kill-on-exit` to avoid orphan processes.
- `--link2symlink` for rootfs symlinks.
- Optional "fast path" for common syscalls; profile before optimizing.

### 4.2 Example launch command

```bash
PROOT="$NATIVE_LIB_DIR/libproot.so"
ROOTFS="/data/user/0/com.astradeck/files/rootfs/2026.11"
GAME="/storage/emulated/0/AstraDeck/Games/EldenRing"
DRIVER="/data/user/0/com.astradeck/files/drivers/turnip/26.1-container"
PREFIX="/home/deck/prefixes/elden-ring"

"$PROOT" --link2symlink -0 -r "$ROOTFS" \
  -b /dev -b /proc -b /sys \
  -b "$GAME:/games/elden-ring" \
  -b "$DRIVER:/opt/astradeck/mesa/turnip" \
  -b "$PREFIX:/home/deck/prefixes/elden-ring" \
  -w /games/elden-ring \
  /usr/bin/env -i \
    HOME=/home/deck USER=deck LOGNAME=deck \
    DISPLAY=:0 \
    PULSE_SERVER=unix:/tmp/pulse.sock \
    VK_ICD_FILENAMES=/opt/astradeck/mesa/turnip/freedreno_icd.aarch64.json \
    VK_DRIVER_FILES=/opt/astradeck/mesa/turnip/freedreno_icd.aarch64.json \
    LD_LIBRARY_PATH=/opt/astradeck/mesa/turnip:/usr/lib/aarch64-linux-gnu \
    WINEPREFIX=/home/deck/prefixes/elden-ring \
    WINEARCH=win64 \
    WINEDLLOVERRIDES="d3d9,d3d10core,d3d11,d3d12,dxgi=n,b" \
    BOX64_LOG=0 \
    BOX64_DYNAREC_BIGBLOCK=3 \
    BOX64_DYNAREC_STRONGMEM=1 \
    BOX64_DYNAREC_SAFEFLAGS=1 \
    /opt/astradeck/box64/box64 /opt/astradeck/wine/bin/wine64 \
    /games/elden-ring/eldenring.exe
```

Notes:

- `-0` gives a fake root inside the container; it is not real root.
- `VK_ICD_FILENAMES` and `VK_DRIVER_FILES` are both set for loader compatibility; the newer loader uses `VK_DRIVER_FILES`.
- `WINEDLLOVERRIDES` forces DXVK's DLLs for D3D. Tune per game.
- Do not run the tunnel service inside this environment; it belongs to the frontend.

## 5. x86 translation

### 5.1 Box64 (v1)

Build:

```bash
cmake -B build -DARM_DYNAREC=ON -DBAD_SIGNAL=ON \
  -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-31
cmake --build build -j$(nproc)
```

Per-game presets:

| Preset | Flags | Use |
|---|---|---|
| Compatible | `BOX64_DYNAREC_BIGBLOCK=0`, `STRONGMEM=2`, `SAFEFLAGS=2` | Problem games, first launch |
| Balanced | `BIGBLOCK=2`, `STRONGMEM=1`, `SAFEFLAGS=1` | Default |
| Fast | `BIGBLOCK=3`, `STRONGMEM=0`, `SAFEFLAGS=0` | Stable games, benchmarked |

Other useful variables: `BOX64_DYNAREC_FASTNAN=1`, `BOX64_DYNAREC_FASTROUND=1`, `BOX64_DYNAREC_X87DOUBLE=0`, `BOX64_NOBANNER=1`, `BOX64_LOG=0`.

32-bit support: Box86 for 32-bit Windows games if needed. Start with 64-bit only to reduce scope; add Box86 after v1.

### 5.2 FEX-Emu (v2)

FEX translates x86_64 code and works with ARM64 Wine/Proton using ARM64EC for the Wine side. It is the path to DroidDeck-class performance, but it requires:

- An ARM64 Wine/Proton build with ARM64EC and FEX thunks.
- ARM64EC DXVK/VKD3D builds.
- Per-game FEX configuration and thunking.
- Significant debugging of Wine's ARM64 signal/exception paths.

Do not commit to FEX until the Box64 v1 performance gate is measured.

## 6. Wine and Proton

### 6.1 Wine v1

- Pin a known-good Wine tag (10.x/11.x) and maintain a small patch queue for Android/PRoot compatibility.
- Build 64-bit Wine with Vulkan, PulseAudio, X11, and freetype support.
- Use a 64-bit prefix (`WINEARCH=win64`).
- Install DXVK and VKD3D-Proton DLLs into the prefix with a versioned installer.
- Apply per-game registry defaults:
  - `HKCU\Software\Wine\Direct3D`: `renderer=vulkan`, `csmt=1`
  - `HKCU\Software\Wine\X11 Driver`: `Decorated=N` for fullscreen
  - `HKCU\Software\Wine\Explorer`: `Desktop=Default` (or a virtual desktop for problematic games)
- Test `esync`/`fsync`; if the Android kernel/PRoot combination does not support them reliably, fall back to Wine server sync. Evaluate `ntsync` later.
- Do not bundle Microsoft runtime DLLs; use Wine's built-in implementations and let users install redistributables when required.

### 6.2 Proton v2

Proton is a Wine fork with game-specific fixes, DXVK/VKD3D integration, and Steam integration. An ARM64 Proton build is required for the FEX path. This is a large R&D item:

- Build Proton's Wine tree for arm64 with ARM64EC.
- Build DXVK/VKD3D for ARM64EC.
- Keep Proton's game fixes but disable Steam-specific assumptions that do not apply.
- Validate with a small set of games before expanding.

### 6.3 Prefix lifecycle

- Create a prefix on first launch with a known Wine version.
- Store the Wine version in the prefix metadata; warn before upgrading a prefix.
- Back up the prefix before a runtime upgrade.
- Provide "Reset prefix" and "Repair prefix" actions.
- Keep shader caches per game and per driver version; clear them when the driver changes.

## 7. Graphics stack

### 7.1 Components

| Layer | Component | Notes |
|---|---|---|
| D3D9/10/11 | DXVK | Requires Vulkan 1.3 and specific features |
| D3D12 | VKD3D-Proton | Requires Vulkan 1.3; feature level depends on driver |
| OpenGL | Zink (Mesa) | OpenGL over Vulkan; use for GL games |
| Vulkan | Turnip (Mesa) | Adreno Vulkan driver; container and native variants |
| Loader | Vulkan Loader | Must find the Turnip ICD inside the rootfs |
| Presentation | X11 server | Wine renders to X11; X11 presents to Android Surface |

### 7.2 Per-game graphics settings

- Resolution scale (50-100%), window mode, VSync, FPS limit.
- DXVK version and config (`dxvk.conf`): `dxgi.maxFrameRate`, `d3d11.maxFeatureLevel`, `dxvk.numCompilerThreads`, `dxvk.enableGraphicsPipelineLibrary`, `dxvk.hud`.
- VKD3D config: feature level, descriptor buffer, ray tracing off by default.
- Zink: `MESA_LOADER_DRIVER_OVERRIDE=zink`, `GALLIUM_DRIVER=zink`.
- Turnip: `TU_DEBUG` flags (`sysmem`, `noconform`, `gmem`), per-game.
- Shader cache: persist DXVK/VKD3D caches; key them by driver and game version.

### 7.3 Display server

This is a make-or-buy decision.

**v0 proof:** external Termux:X11 app. Fastest path to seeing a game; GPL-3.0; not seamless. Use only for the runtime spike.

**v1 product:** embedded X11 server with an Android EGL/`ANativeWindow` backend.

Options:

1. X.org kdrive with a custom Android backend (MIT). Small, controllable, X11-native. Effort: significant but bounded.
2. Integrate an existing Android X server component under a compatible license (LGPL/GPL). Faster, but license and maintenance constraints.
3. Gamescope + Wayland compositor (DroidDeck approach). Best long-term for frame pacing, FSR, and HDR, but more complex and requires a Wayland stack.

**Recommendation:** v1 embedded X11/kdrive for Wine compatibility and schedule; v2 evaluate gamescope/Wayland for performance features. The frontend's SteamOS-style UI is native Compose and does not depend on the game compositor.

### 7.4 Frame pacing and scaling

- Present the game surface with a dedicated render thread; avoid extra composition copies.
- Use `SurfaceView`/`TextureView` appropriately; `SurfaceView` is preferred for latency.
- Frame limit via the display server or DXVK; keep a consistent cadence.
- FSR 1/2 (if licensed and implemented) as a later feature; start with integer scaling and resolution scale.
- HDR is out of scope for v1.

## 8. Audio

### 8.1 Target

- 48 kHz stereo, 16-bit or float.
- 128-256 frame buffer for low latency; allow a larger buffer for stability.
- Volume controlled by Android stream volume.
- No audio crackling under CPU load.

### 8.2 Architecture

```text
Wine -> PulseAudio client -> PulseAudio server (rootfs)
      -> AstraDeck PulseAudio sink module
      -> local Unix socket / shared-memory ring buffer
      -> Android audio bridge process (AAudio / AudioTrack)
      -> Android audio HAL
```

Build a PulseAudio sink module (`module-astradeck-sink`) that writes PCM to a local socket or ring buffer. A small Android-side audio bridge reads it and plays through AAudio/AudioTrack. Do not link bionic Android audio libraries directly into the glibc rootfs process; the socket boundary avoids libc/ABI problems and keeps the real-time path simple. This also keeps multi-app mixing and volume control inside PulseAudio and avoids patching Wine.

Alternative: an ALSA `libasound` shim that implements the ALSA API over AudioTrack. Faster to prototype, but less flexible. Use only if the PulseAudio module blocks the schedule.

### 8.3 Audio testing

- Latency measurement with a loopback file and a microphone.
- Underrun/crackle test at 30/60/120 fps and during shader compilation.
- Device switch (speaker, headphones, Bluetooth) and focus loss.
- Suspend/resume behavior.

## 9. Input

### 9.1 Sources

- Touchscreen: tap, drag, multi-touch; on-screen controls.
- Physical controller: Android `InputDevice` (gamepad, joystick, triggers, gyro).
- Keyboard/mouse: external and built-in.
- Remote play? Out of scope.

### 9.2 Bridge

```text
Android InputDevice / MotionEvent
  -> InputBridge (native + Kotlin)
  -> virtual X11 input events
  -> Wine X11 driver
  -> game (DirectInput / XInput / raw input)
```

For controllers, Wine on Linux typically reads evdev. Options:

1. Create a virtual gamepad with `uinput`. Requires `/dev/uinput` access; not guaranteed on Android.
2. Use a custom Wine patch/HID bridge that injects XInput reports.
3. Map controller input to X11 keyboard/mouse for games without native gamepad support.

**Plan:** prototype all three on the target device. Prefer a virtual XInput device if permitted; fall back to a Wine-side HID bridge; always provide an on-screen control mapper.

### 9.3 On-screen controls

- Layout editor with draggable buttons, sticks, triggers, and gesture zones.
- Per-game profiles; import/export.
- Opacity, size, haptics.
- Toggle with a gesture or Quick Access.
- Never block the game's own touch input unless the overlay is active.

## 10. Performance

### 10.1 CPU

- Pin the game/render threads to big cores when possible (`sched_setaffinity`); leave little cores for audio/input.
- Use Android `PerformanceHintManager` (API 31+) to report the game's target frame rate and CPU workload.
- Avoid busy-waiting; use `epoll`/futex waits.
- Keep Box64 DynaRec caches warm; persist if supported.
- Reduce process count and context switches.

### 10.2 GPU

- Select the Turnip pack per game; test `TU_DEBUG=sysmem` for stability.
- Avoid unnecessary surface copies; render directly to the game surface.
- Monitor GPU frequency via KGSL sysfs where readable; do not attempt to change it without root.
- Use resolution scaling and frame caps before expensive effects.

### 10.3 Thermal and power

- Read thermal zones and battery status; show warnings in the HUD.
- Offer performance profiles: Battery saver, Balanced, Performance.
- Cap FPS when on battery or when thermal status is severe.
- Do not promise sustained performance; handhelds throttle.

### 10.4 Benchmarks

- `vkmark`, `glmark2`, DXVK demos, VKD3D samples.
- Three real games with built-in benchmarks.
- Frame-time percentiles (1% low, 0.1% low), not just average FPS.
- 30-minute thermal soak; startup time; shader compilation time.

## 11. Build and release pipeline

### 11.1 Toolchains

- Android NDK r27+ for arm64 native code.
- Clang/LLVM, CMake, Meson, Ninja.
- MinGW-w64 for Windows PE DLLs (DXVK/VKD3D) with the correct exception model.
- Docker arm64 images for rootfs and Mesa container builds.
- Rust/Go only for desktop companion components, not the runtime.

### 11.2 CI stages

1. Build rootfs (arm64 Docker), sign manifest.
2. Build Wine, Box64, DXVK, VKD3D, Mesa Turnip, display, audio, input.
3. Assemble runtime pack, run smoke tests on an emulator/device farm.
4. Build Android APK, run unit/screenshot tests.
5. Build desktop companion, run Rust tests.
6. Sign artifacts, publish manifest, update compatibility DB.

### 11.3 Reproducibility

- Pin upstream commits and container images.
- Record compiler versions and build flags in the manifest.
- Produce SHA-256 for every artifact.
- Keep a source archive for GPL/LGPL compliance.

## 12. Effort and gates

| Stage | Scope | Effort | Gate |
|---|---|---|---|
| R0 | PRoot + rootfs + Wine `cmd.exe` | 2-3 weeks | A Windows console app runs and exits cleanly |
| R1 | Box64 + DXVK + Turnip + X11 | 6-8 weeks | A D3D11 demo renders at 30+ fps on Adreno 740 |
| R2 | Audio + input + prefix management | 4-6 weeks | A playable game with sound and controller |
| R3 | Productization (embedded display, session lifecycle, per-game settings) | 8-12 weeks | 20-game compatibility list, 1-hour stable sessions |
| R4 | FEX + ARM64 Wine/Proton | 12-20 weeks | +30% fps or compatibility parity on the benchmark set |

If R1 fails after two attempts, stop and reassess:

- Integrate an existing runtime (Winlator LGPL-2.1 or DroidDeck GPL-3.0) instead of building the stack.
- Or narrow the product to native Android games + emulators + networking, and treat Windows games as a later phase.

Do not spend more than one quarter on R1 without a playable 3D demo.
