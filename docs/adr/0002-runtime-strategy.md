# ADR-0002: PRoot + Box64/Wine First, FEX/ARM64 Later

- Status: Accepted
- Date: 2026-11-27

## Context

Windows games on Android arm64 need:

- A Linux userland without root.
- x86_64 to ARM64 translation.
- Wine or Proton.
- D3D translation through DXVK/VKD3D.
- A display server, audio, and input.

Two viable paths:

1. **Box64 + x86_64 Wine** (Winlator-class). Proven, simpler, slower because Wine itself is translated.
2. **FEX-Emu + ARM64 Wine/Proton with ARM64EC** (DroidDeck-class). Faster, but requires custom ARM64 Wine/Proton and ARM64EC DXVK/VKD3D builds.

## Decision

Ship v1 with **PRoot + Box64 + x86_64 Wine + DXVK/VKD3D + Turnip**.

Run FEX + ARM64 Wine/Proton as a parallel performance track with an explicit gate: +30% fps or materially better compatibility before switching.

## Consequences

Positive:

- Shortest path to a playable 3D game.
- Standard Wine and DXVK builds; fewer custom patches.
- Large body of community knowledge from Winlator-class projects.
- FEX remains an option without blocking v1.

Negative:

- CPU overhead from translating Wine itself.
- May not reach 60 fps in CPU-heavy games.
- Two runtime backends to maintain if FEX is adopted.
- Box64 presets need per-game tuning.

## Gate

If no playable 3D game after one quarter of runtime work, stop and reassess integration of an existing runtime or narrow the product scope.

## Alternatives rejected

- FEX-first: too much schedule risk for v1.
- Integrate Winlator/DroidDeck immediately: fastest, but conflicts with the "own stack" goal and adds GPL/LGPL coupling. Kept as a fallback.
