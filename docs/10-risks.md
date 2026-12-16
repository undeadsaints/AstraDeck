# 10 - Risk Register

| # | Risk | Likelihood | Impact | Mitigation | Trigger / early warning |
|---|---|---|---|---|---|
| 1 | Runtime performance is too low for modern games | High | High | Start with Box64 + proven presets; benchmark early; FEX/ARM64 track; target 30 fps at 720p, not 60 | No playable 3D game after 8-10 weeks of runtime work |
| 2 | Android 14+ process restrictions break PRoot/Wine | High | Medium | Foreground service; onboarding to disable child process restrictions; Shizuku-assisted fix; support Android 12/13 well | Games die when many child processes spawn |
| 3 | OEM kernels restrict KGSL or GPU access | High | High | Device whitelist; early `vulkaninfo` tests; system Vulkan fallback; community reports | Turnip fails to initialize on a target device |
| 4 | Display server/audio/input take longer than planned | High | High | External X11 for spike; buy/integrate a proven component; timebox; ship a "basic but working" path | No embedded display after 6 weeks of Phase 3 |
| 5 | Scope creep (stores, VR, desktop mode, streaming) | High | High | Explicit non-goals; MVP cut list; milestone gates; say no to new features before beta | Roadmap grows while runtime slips |
| 6 | GPL/LGPL compliance missed | Medium | High | GPL-3.0 for app; source offers; legal review; CI license checks; publish build scripts | Shipping binaries without source/notices |
| 7 | Google Play policy blocks distribution | Medium | Medium | Sideload/F-Droid first; no Play dependency; limited Play build later if needed | Plan to "just put it on Play" |
| 8 | Anti-cheat/online game bans | Medium | Medium | Warn users; do not support kernel anti-cheat; compatibility labels; no bypass tools | Users expect Valorant/Fortnite to work |
| 9 | Storage/scoped storage friction | Medium | Medium | All-files access in sideload build; SAF import fallback; SD-card support; clear storage UI | Users cannot point Wine at their game folder |
| 10 | Thermal throttling ruins sustained play | High | Medium | Performance profiles; frame caps; thermal warnings; realistic benchmarks | 30-minute soak drops below playable fps |
| 11 | Driver pack build matrix explodes | Medium | Medium | Two Mesa versions, three GPU families; automated builds; community testing | Every Mesa commit becomes a support request |
| 12 | Tunnel leaks or breaks UDP games | Medium | High | Kill switch; DNS/IPv6 tests; hev-socks5 UDP; WireGuard default; packet capture tests | Game works but voice/party chat fails |
| 13 | Desktop companion cross-platform ADB/tunnel complexity | Medium | Medium | SOCKS5 first; WireGuard server later; Windows/Linux first; macOS later | Companion blocked on Windows NAT/firewall |
| 14 | Security issue in runtime or update path | Medium | High | Signed manifests; fuzzing; sandbox warnings; no secrets in runtime; security review | Any unsigned artifact path or plaintext key |
| 15 | Team/budget insufficient | High | High | Vertical slice; phase gates; open-source contributors; narrow MVP; integrate existing runtime if needed | Missed M1/M2 by >30% |
| 16 | Upstream churn (Wine/Mesa/Box64) | High | Medium | Pin versions; patch queue; CI; release cadence; no nightly dependencies in stable | Build breaks weekly |
| 17 | Legal challenge from platform/store | Low | High | No DRM circumvention; no bundled content; nominative trademarks; legal review | Marketing implies Steam/Valve affiliation |
| 18 | User data loss on runtime/driver update | Medium | High | Backups; atomic installs; rollback; prefix versioning | Update overwrites prefix or driver |
| 19 | 16 KB page incompatibility | Medium | High | NDK r27+, 16 KB alignment, test on Android 15+ | Native lib fails to load on new devices |
| 20 | UI feels like a phone app, not a console | Medium | Medium | Controller-only testing; focus engine; design reviews; no mouse-dependent flows | Onboarding requires touch |

## Assumptions

1. Target devices are arm64 Qualcomm Adreno with KGSL and Android 12+.
2. Users can sideload APKs and grant all-files/VPN permissions.
3. Users accept that Windows games are experimental and game-specific.
4. Upstream Wine/Box64/FEX/Mesa remain open source and actively maintained.
5. The team has or can hire native Linux/Android graphics experience.
6. The product is distributed outside Google Play for v1.
7. No root, no custom kernels, no proprietary driver blobs.
8. The desktop companion is optional for gameplay.

## Kill criteria

Stop or pivot if any of these remain true after the stated effort:

- No playable 3D Windows game after one quarter of runtime work.
- Turnip cannot initialize on two primary target devices.
- The embedded display/audio/input path has no viable plan after Phase 2.
- Legal review concludes the distribution model is not viable.
- The team cannot sustain the runtime maintenance burden.

Pivot options:

1. Integrate an existing runtime (Winlator LGPL-2.1 or DroidDeck GPL-3.0) and focus on UI, drivers, networking, and desktop.
2. Ship a native Android + emulator frontend with Turnip driver management and per-game tunneling; add Windows games later.
3. Ship the desktop companion and network/driver tooling as standalone products.

## Open questions

1. Which two physical devices are the reference targets?
2. Is GPL-3.0 acceptable to the project owner and any contributors?
3. Is the goal a personal/hobby project, a community open-source project, or a commercial product? The answer changes the team, legal, and support plans.
4. Is FEX/ARM64 Proton a hard requirement for v1, or a performance track?
5. How much game compatibility is "enough" for launch: 20, 50, or 100 titles?
6. Will the desktop companion be required for setup, or optional?
7. Is there a preference for X11 vs Wayland/gamescope for the long-term display stack?
