# 04 - Graphics: Turnip Driver Management

## 1. Why Turnip

Qualcomm's stock Adreno Vulkan driver is optimized for Android games but is often too old or too locked down for DXVK/VKD3D. Mesa's **Turnip** driver is an open-source Vulkan driver for Adreno 6xx/7xx/8xx that:

- Exposes a modern Vulkan feature set (1.3/1.4 depending on Mesa) required by DXVK.
- Can be built from source and shipped as a driver pack.
- Can be updated independently of the device's system image.
- Works with Zink for OpenGL games.

It only works on **Qualcomm Adreno with KGSL**. Mali, Xclipse, and PowerVR are out of scope.

> **0.3.2 status:** the app resolves AdrenoTools-format Turnip packs from
> `K11MCH1/AdrenoToolsDrivers` and extracts them into private staging. It does not
> inject or export them; no emulator can import a staged pack yet. The glibc
> container variant is not built. See
> [11-implementation-status.md](11-implementation-status.md).

## 2. Two variants are required

This is the most common mistake in Android driver projects.

| Variant | Target | libc | Used by |
|---|---|---|---|
| `container-glibc` | PRoot/chroot Debian arm64 rootfs | glibc | Our Wine/Proton runtime, DXVK, VKD3D, Zink |
| `android-bionic` | Native Android process | bionic | Cooperating emulators (Yuzu, etc.) that support custom drivers |

A bionic-linked `.so` cannot be loaded inside a glibc rootfs, and vice versa. Build and package both. The frontend must never offer a native pack for the container runtime.

## 3. Supported hardware

| GPU | Status | Notes |
|---|---|---|
| Adreno 830 (8 Elite) | Target | Mesa 26+; validate KGSL and thermals |
| Adreno 750 (8 Gen 3) | Target | Primary development device |
| Adreno 740 (8 Gen 2) | Target | Primary development device |
| Adreno 730 (8 Gen 1) | Supported | Lower settings |
| Adreno 6xx | Experimental | Game-dependent; older KGSL |
| Adreno 710/720 | Experimental | Known quirks; `TU_DEBUG=sysmem` often required |
| Mali / Xclipse / PowerVR | Unsupported | No Turnip path |

Software requirements:

- Android 12+ (API 31), arm64.
- Kernel with KGSL and the required ioctls.
- Vulkan loader inside the rootfs.
- 16 KB page alignment for all native libraries on newer devices.

## 4. Build pipeline

### 4.1 Container (glibc) build

Build inside an arm64 Debian/Ubuntu container so the output links against glibc, not bionic. This is the approach used by Mesa-for-Android-container projects.

```bash
# Inside an arm64 Debian container
apt-get build-dep mesa
git clone https://gitlab.freedesktop.org/mesa/mesa.git
cd mesa
meson setup build-container \
  --buildtype=release \
  -Dplatforms=x11 \
  -Dgallium-drivers=zink \
  -Dvulkan-drivers=freedreno \
  -Dglx=dri \
  -Degl=enabled \
  -Dgles2=enabled \
  -Dfreedreno-kgsl=true \
  -Dbuild-tests=false
ninja -C build-container
```

Outputs:

- `libvulkan_freedreno.so`
- `freedreno_icd.aarch64.json` (or the generated ICD JSON)
- `libGLX_mesa.so`, `libEGL_mesa.so`, Zink support libraries
- `LICENSE` / Mesa notices

Verify the ICD JSON's `library_path` is relative to the JSON or set it to an absolute path inside the container.

### 4.2 Native (bionic) build

Use the Android NDK and Mesa's Android platform:

```bash
meson setup build-android \
  --cross-file android-aarch64.txt \
  --buildtype=release \
  -Dplatforms=android \
  -Dplatform-sdk-version=31 \
  -Dandroid-stub=true \
  -Dgallium-drivers=zink \
  -Dvulkan-drivers=freedreno \
  -Dfreedreno-kgsl=true
ninja -C build-android
```

Use NDK r27+ and 16 KB page alignment:

```text
-Wl,-z,max-page-size=16384
```

The native pack is for emulators that load a custom Vulkan driver in-process. It cannot be injected into arbitrary Android games without root.

### 4.3 Build matrix

Build and test combinations of:

- Mesa version (stable, plus one development snapshot)
- GPU family (6xx, 7xx, 8xx)
- Variant (container, native)
- Android API level (31, 34, 35, 36)

Do not publish a pack for a GPU family until it passes the smoke suite on at least one physical device.

## 5. Driver pack format

A driver pack is a signed `.tar.zst` or `.zip` with a manifest.

```text
turnip-26.1.0-container/
  manifest.json
  libvulkan_freedreno.so
  freedreno_icd.aarch64.json
  libGLX_mesa.so
  libEGL_mesa.so
  LICENSE
  README.md
```

`manifest.json`:

```json
{
  "schema": 1,
  "id": "turnip-26.1.0-container",
  "kind": "DRIVER",
  "variant": "container-glibc",
  "mesaVersion": "26.1.0",
  "mesaCommit": "abcdef123456",
  "vulkanVersion": "1.3",
  "gpuFamilies": ["adreno-730", "adreno-740", "adreno-750", "adreno-830"],
  "minAndroid": 31,
  "kernelRequirements": ["kgsl"],
  "knownIssues": ["Adreno 710 requires TU_DEBUG=sysmem"],
  "files": [
    { "path": "libvulkan_freedreno.so", "sha256": "..." },
    { "path": "freedreno_icd.aarch64.json", "sha256": "..." }
  ],
  "license": "MIT",
  "sourceUrl": "https://gitlab.freedesktop.org/mesa/mesa/-/tree/...",
  "signature": "..."
}
```

Pack rules:

- No absolute paths in the archive; reject path traversal.
- Verify every file hash before installation.
- Verify the manifest signature before extraction.
- Install atomically to a staging directory, then rename.
- Keep the last two versions for rollback.
- Never overwrite a pack in use by a running session.

## 6. Installation and selection

### 6.1 Storage

```text
/data/user/0/com.astradeck/files/drivers/turnip/
  26.1.0-container/
  25.3.0-container/
  26.1.0-native/
```

Each pack has a `state` file: `installed`, `active`, `rollback`, `broken`.

### 6.2 Selection

- **Global default:** used by new games and games without an override.
- **Per-game override:** stored in `RuntimeProfile.driverPackId`.
- **Runtime fallback:** if the selected pack is missing or fails validation, use the previous known-good pack and notify the user.
- **System Vulkan (experimental):** use the device's stock Vulkan driver. Most Adreno stock drivers are too old for DXVK; expose only for diagnostics.

### 6.3 Injection into the container

Bind-mount the pack into the rootfs and set environment variables:

```bash
-b "$DRIVER:/opt/astradeck/mesa/turnip"
```

```text
VK_ICD_FILENAMES=/opt/astradeck/mesa/turnip/freedreno_icd.aarch64.json
VK_DRIVER_FILES=/opt/astradeck/mesa/turnip/freedreno_icd.aarch64.json
LD_LIBRARY_PATH=/opt/astradeck/mesa/turnip:/usr/lib/aarch64-linux-gnu
```

For Zink:

```text
MESA_LOADER_DRIVER_OVERRIDE=zink
GALLIUM_DRIVER=zink
```

For Turnip debugging:

```text
TU_DEBUG=sysmem
TU_DEBUG=noconform
TU_DEBUG=sysmem,noconform
```

Do not enable debug flags by default; they can reduce performance or change behavior.

### 6.4 Native emulator support

- Provide an "Export native driver" action that shares the `.so` with the emulator's driver picker via SAF.
- For emulators with a known driver directory, offer a one-tap copy if the directory is accessible.
- Document that the emulator must support custom Vulkan drivers and the correct ABI.
- Never claim that the native pack can be injected into Play Store games.

## 7. Per-game configuration

| Setting | Options | Default |
|---|---|---|
| Driver pack | Default / specific version / system | Default |
| `TU_DEBUG` | none, sysmem, noconform, custom | none |
| Zink | on/off | off unless GL game |
| DXVK version | bundled versions | latest tested |
| VKD3D version | bundled versions | latest tested |
| Shader cache | on/off, clear | on |
| Resolution scale | 50-100% | 100% |
| Frame limit | 30/40/45/60/90/120/off | device refresh |

Store these in the `RuntimeProfile`; snapshot them in the `Session` for diagnostics.

## 8. Validation

### 8.1 Smoke tests

- `vulkaninfo` inside the container: device name, API version, extensions.
- `vkmark` or a small Vulkan triangle: render 300 frames without device loss.
- DXVK demo: D3D11 triangle.
- VKD3D sample: D3D12 triangle if the driver supports the required feature level.
- Zink: `glxinfo`/`glmark2` with `MESA_LOADER_DRIVER_OVERRIDE=zink`.

### 8.2 Game tests

- Three games per GPU family: one D3D11, one D3D12, one OpenGL.
- 30-minute soak; monitor GPU hangs, device loss, thermal throttling.
- Capture `dmesg`/logcat KGSL errors if accessible.
- Verify suspend/resume and driver switch behavior.

### 8.3 Compatibility metadata

Each pack carries:

- Mesa version and commit.
- Vulkan API version and key features.
- GPU families tested.
- Known game issues.
- Recommended `TU_DEBUG` flags.
- Minimum kernel/Android version.

The frontend shows a compatibility badge and a "Report issue" action.

## 9. Failure handling and rollback

- If a game crashes with a GPU fault, mark the session and offer "Try previous driver".
- If the driver fails validation at install time, do not activate it.
- If a driver fails twice in a row for the same game, automatically pin the previous known-good pack and notify.
- Keep a "Safe mode" launch that uses the system driver or the oldest installed pack.
- Never delete the active pack while a session is running.

## 10. Licensing and updates

- Mesa/Turnip is MIT. Include the license and source URL in every pack and in the app's licenses screen.
- Do not bundle Qualcomm proprietary blobs.
- Publish build scripts and patches for reproducibility.
- Sign packs with an offline key; publish the public key in the app.
- Support stable and experimental channels; default to stable.

## 11. Risks

| Risk | Mitigation |
|---|---|
| OEM kernel restricts KGSL | Device compatibility list; detect early; fall back to system Vulkan |
| Adreno 8xx needs newer Mesa | Build Mesa 26+; test on 8 Elite |
| 16 KB page devices fail to load | Build with 16 KB alignment; test on Android 15+ |
| Driver causes GPU hangs | Per-game pinning; rollback; safe mode |
| Users expect native game injection | Clear UI copy; native pack is for emulators only |
| Build matrix explodes | Limit to two Mesa versions and three GPU families per release |
