# ADR-0003: Signed Turnip Driver Packs with Two Variants

- Status: Accepted
- Date: 2026-11-27

## Context

Turnip is Mesa's open-source Vulkan driver for Adreno. It is required for modern DXVK features on many devices. Two runtime environments need different builds:

- The PRoot Debian rootfs uses **glibc**.
- Native Android emulators use **bionic**.

A single `.so` cannot serve both. Users also need per-game driver selection and rollback.

## Decision

Ship **signed Turnip driver packs** with two variants:

- `container-glibc` for the AstraDeck Wine runtime.
- `android-bionic` for cooperating native emulators.

Each pack has a signed manifest, Mesa version/commit, GPU families, Vulkan version, file hashes, known issues, and license. Install atomically, keep the previous known-good pack, and allow per-game overrides.

## Consequences

Positive:

- Correct ABI for each environment.
- Independent driver updates without an app update.
- Rollback when a driver causes GPU hangs.
- Clear compatibility metadata.

Negative:

- Double the build/test matrix.
- Users may confuse the variants; UI must explain them.
- Driver bugs can crash games; safe mode and rollback are mandatory.
- Native Android games cannot use the packs without root; expectation management is required.

## Alternatives rejected

- One bionic pack for everything: fails in the glibc container.
- One glibc pack for everything: fails in native emulators.
- Bundle one driver in the APK: no updates, no rollback, larger APK.
