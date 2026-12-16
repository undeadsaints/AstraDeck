# ADR-0006: GPL-3.0 and Sideload/F-Droid Distribution

- Status: Accepted
- Date: 2026-11-27

## Context

The runtime depends on GPL/LGPL components (PRoot, Wine, Termux:X11) and downloads executable runtime/driver packs. Google Play policies restrict downloading executable code and all-files access, and VPN/emulation apps face additional review.

## Decision

- License the Android app and runtime integration under **GPL-3.0**.
- Keep the desktop companion separable; final license (GPL-3.0 or MIT) after legal review.
- Distribute via **GitHub Releases** and **F-Droid**; do not target Google Play for v1.
- Sign all artifacts and manifests; publish source and build scripts.
- Provide a source offer for GPL/LGPL components.

## Consequences

Positive:

- Clean compliance with PRoot/Termux:X11 and the Wine ecosystem.
- F-Droid eligibility.
- Users can audit and rebuild.
- No Play policy dependency for core features.

Negative:

- The app cannot include proprietary closed-source libraries.
- Sideloading is a barrier for mainstream users.
- F-Droid requires reproducible builds and no proprietary blobs.
- The desktop companion's license must be kept separate if it is to be permissive.

## Alternatives rejected

- Closed-source app with GPL runtime: high compliance risk.
- Play Store-first: policy risk and likely rejection.
- MIT app that downloads GPL components separately: possible, but the integration boundary is hard to defend and still requires legal review.
