# 02 - SteamOS-Inspired UI

## 1. Design intent

AstraDeck's interface should feel like a dedicated gaming console: dark, calm, art-first, and fully usable with a controller. It takes cues from SteamOS Gaming Mode - a hero area, horizontal shelves, a library grid, a Quick Access overlay, and focus-driven navigation - but it is an **original design system**, not a reskin.

> **0.3.2 status:** the Android shell runs on real package, device, download,
> emulator, driver-staging, network-profile, and SAF ROM data. RetroArch ROMs hand
> off through its direct-play activity with a mapped or per-game core; three
> original shell themes and focus carousels are implemented. Quick Access and
> onboarding do not invent FPS, tunnel, or controller values. Windows execution
> and packet routing remain future work. See
> [11-implementation-status.md](11-implementation-status.md).

### Principles

1. **Focus is the cursor.** The focused element is always obvious, even on a dark scene with bright game art.
2. **Art leads, chrome follows.** Game art carries the visual weight. UI surfaces are quiet until focused.
3. **Two presses to play.** From home, a game is reachable with a short focus path. The primary action is always the largest target.
4. **No dead ends.** Every screen has a clear back path and a controller-reachable exit.
5. **Information on demand.** Performance, driver, and tunnel details live in the Quick Access overlay, not on the game screen.
6. **Touch is additive.** Tap, swipe, and long-press mirror controller actions; nothing requires a mouse.
7. **Motion explains.** Transitions show where content came from and where focus went. No decorative animation that blocks input.

### Anti-goals

- No Steam logo, SteamOS wordmark, Motiva Sans, Valve icons, Valve sounds, or copied store artwork.
- No desktop-style dense menus, tiny hit targets, or hover-only interactions.
- No modal dialogs for routine actions; use inline panels and focusable sheets.
- No infinite feeds or algorithmic recommendations in v1.

## 2. Visual identity

### 2.1 Color tokens

| Token | Value | Use |
|---|---|---|
| `bg/base` | `#0A0E14` | App background |
| `bg/raised` | `#111823` | Cards, sheets |
| `bg/overlay` | `#0A0E14E6` | Quick Access scrim |
| `surface/1` | `#16202D` | Inputs, secondary cards |
| `surface/2` | `#1E2A3A` | Hover/focus surface |
| `stroke/subtle` | `#FFFFFF14` | 1px card border |
| `stroke/strong` | `#FFFFFF2E` | Focus border base |
| `accent/primary` | `#4CC2FF` | Primary action, focus ring |
| `accent/secondary` | `#9B8CFF` | Secondary highlights |
| `accent/success` | `#5BE49B` | Installed, connected |
| `accent/warning` | `#FFB454` | Experimental, thermal warning |
| `accent/danger` | `#FF6B6B` | Destructive actions, errors |
| `text/primary` | `#F2F6FC` | Titles, primary labels |
| `text/secondary` | `#A7B3C6` | Metadata, descriptions |
| `text/tertiary` | `#6B778A` | Disabled, hints |
| `scrim/hero` | `#0A0E14F2` -> transparent | Hero text legibility |

Accent color can be themed (cyan default, violet, green, orange) but the focus ring stays high-contrast. Provide a high-contrast mode with a white/yellow focus ring.

### 2.2 Typography

| Role | Size / line height | Weight | Notes |
|---|---|---|---|
| Display | 40 / 44 sp | 700 | Game titles in hero, game page |
| Title L | 28 / 34 sp | 650 | Screen titles |
| Title M | 22 / 28 sp | 600 | Section headers |
| Body L | 18 / 26 sp | 450 | Descriptions |
| Body M | 16 / 24 sp | 450 | Default |
| Label | 14 / 20 sp | 600 | Buttons, chips |
| Caption | 12 / 16 sp | 500 | Metadata, badges |

Use a variable grotesk sans with a slightly condensed display cut. Do not use Valve's Motiva Sans. Bundle the font with its license, or use the platform sans as a fallback. Numeric data (FPS, temperatures) uses tabular figures.

### 2.3 Spacing and shape

- Base grid: 8 dp.
- Screen gutter: 32 dp on handhelds, 48 dp on tablets/TV.
- Card radius: 16 dp; hero radius: 24 dp; buttons: 12 dp; chips: full pill.
- Card aspect ratios: portrait 3:4 for library, landscape 16:9 for hero/shelves.
- Focus ring: 2 dp accent stroke + 6 dp outer glow + 1.04 scale. Never rely on color alone; add a subtle inner border.
- Shadows are soft and rare; dark UI relies on borders and gradients.

### 2.4 Motion

| Motion | Duration | Easing |
|---|---|---|
| Focus move | 120 ms | standard |
| Screen push/pop | 220 ms | emphasized decelerate |
| Quick Access open | 260 ms | emphasized |
| Hero crossfade | 320 ms | linear |
| Press feedback | 80 ms | standard |

Respect "Remove animations" / reduced motion: replace movement with fades and remove parallax. Haptics on focus and primary action are optional and respect system settings.

## 3. Information architecture

```text
Home
├── Hero (continue playing / featured)
├── Jump back in
├── Installed
├── Android games
├── Windows games
└── Emulators

Library
├── Source filters (All / Android / Windows / Emulators)
├── Search
├── Sort (Recent, A-Z, Size, Playtime)
└── Grid / list

Game detail
├── Play / Install / Update
├── Manage (files, verify, uninstall)
├── Per-game settings
│   ├── Runtime
│   ├── Graphics
│   ├── Driver
│   ├── Network
│   ├── Controls
│   └── Storage
└── Activity (last sessions, logs)

Downloads
├── Active
├── Queued
└── Completed

Network
├── Tunnel profiles
├── Active session
├── Per-game assignment
└── Diagnostics

Drivers
├── Installed Turnip packs
├── Available packs
├── Per-game overrides
└── Rollback

Settings
├── Display
├── Audio
├── Controls
├── Runtime
├── Storage
├── Updates
├── About / Licenses
└── Developer
```

Bottom navigation: **Home, Library, Emulators, Downloads, Network, Settings**. If a store is added later, it becomes a seventh destination or replaces Downloads with a combined "Activity" hub.

## 4. Screen specifications

### 4.1 Onboarding

Goal: get from fresh install to first game with the fewest decisions.

**Shell status:** implemented as an 8-step, controller-first full-screen overlay. It
opens on first launch, can be skipped, and can be replayed from
**Settings > Developer > Replay onboarding**. Hardware, library, emulator, network,
controller, and runtime values are real. Permissions are not fake toggles: the
screen explains when each one is requested, and the app requests notification and
install permission only when the matching action starts. Runtime and routing
limitations are stated explicitly.

1. **Welcome.** Brand, one-sentence value proposition, "Get started".
2. **Device check.** SoC, GPU, Android version, RAM, storage, Vulkan capability. Show a clear status: Supported / Experimental / Unsupported. Explain Adreno-only Turnip support.
3. **Runtime install.** Download size, storage requirement, progress, pause/resume. Explain that runtime and drivers are separate open-source components.
4. **Permissions.** Notifications, all-files access (game folders), overlay (optional HUD), VPN (explained later when first used), battery optimization exemption.
5. **Android 14+ process restrictions.** Detect the developer option; show a guided fix. On Android 12/13, offer an optional Shizuku/ADB-assisted setup if available.
6. **Controller check.** Detect a gamepad; show button test; allow skip.
7. **Import games.** Scan Android apps, select a Windows game folder, or skip.
8. **Ready.** "Press A to play" with the first game focused.

No account creation. No email. No telemetry consent hidden in onboarding.

### 4.2 Home

**Shell status:** implemented with real installed apps, emulators, and
SAF-discovered ROMs plus live hardware readings. The hero is a focus carousel over
recent and installed items, and a ROM shelf appears when ROM folders are granted.
The Windows hero card and FPS/playtime stats below are design-only; no Windows
entries exist in 0.3.2.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ 21:14   Wi-Fi   [87%]                                  [Profile]     │
│                                                                      │
│ ┌──────────────────────────────────────────────────────────────────┐ │
│ │                                                                  │ │
│ │   HERO ART                                                       │ │
│ │                                                                  │ │
│ │   ELDEN RING                                                     │ │
│ │   Windows · 12.4 h · Turnip 26.1 · 58 FPS last session           │ │
│ │                                                                  │ │
│ │   [ ▶ Continue ]   [ Details ]                                   │ │
│ └──────────────────────────────────────────────────────────────────┘ │
│                                                                      │
│ Jump back in                                                         │
│ [card] [card] [card] [card] [card]                                   │
│                                                                      │
│ Installed                                                            │
│ [card] [card] [card] [card] [card]                                   │
│                                                                      │
│ Android games                                                        │
│ [card] [card] [card] [card] [card]                                   │
│                                                                      │
│  Home    Library    Emulators    Downloads    Network    Settings  │
└──────────────────────────────────────────────────────────────────────┘
```

Behavior:

- The hero is a focus carousel over recent items with a featured fallback. Arrow controls move it with touch; controller focus selects the card and opens its details.
- Hero art changes only when the user moves the carousel or opens a game. Avoid distracting auto-rotation.
- "Continue" launches with the last profile. "Details" opens the game page.
- Shelves are horizontally scrollable with focus; the focused card scales and reveals a one-line metadata strip.
- The ROM shelf appears after a folder grant and shows platform, mapped core, and last-played metadata.
- Empty states are actionable: "No Windows games yet - Import a folder", "Add ROM folder", "Connect a controller".
- Long-press (or X) on a card opens a context menu: Play, Details, Pin to home, Hide, Uninstall.

### 4.3 Library

**Shell status:** implemented with a real `PackageManager` scan of launchable
activities plus recursive SAF scans of user-granted ROM folders, grouped into
apps, games, emulators, and ROMs. The Windows filter exists in the model, but the
scanner produces no Windows entries until a runtime engine exists.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ Library                                                  [Search]    │
│ [All] [Android] [Windows] [ROMs] [Emulators]  Sort: Recent  [View]   │
│                                                                      │
│ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐              │
│ │  art   │ │  art   │ │  art   │ │  art   │ │  art   │              │
│ │        │ │        │ │        │ │        │ │        │              │
│ ├────────┤ ├────────┤ ├────────┤ ├────────┤ ├────────┤              │
│ │ Title  │ │ Title  │ │ Title  │ │ Title  │ │ Title  │              │
│ │ Windows│ │ Android│ │ Emu    │ │ Windows│ │ Android│              │
│ └────────┘ └────────┘ └────────┘ └────────┘ └────────┘              │
│                                                                      │
│  Home    Library    Emulators    Downloads    Network    Settings  │
└──────────────────────────────────────────────────────────────────────┘
```

Behavior:

- Source filter chips are focusable; the selected chip has a filled accent background.
- Search opens a full-screen focusable keyboard; controller users can use a grid keyboard or voice input if available.
- Sort menu is a focusable sheet, not a dropdown.
- The layout toggle switches between the grid and a focus carousel.
- The ROM filter lists SAF-discovered files. "Add ROM folder" opens Android's tree picker; the grant is persisted and no storage permission is requested.
- Installed games show a small check badge; a game with an update shows a dot.
- Compatibility badge: Verified (green), Playable (blue), Experimental (amber), Unsupported (red). Keep it subtle; details on the game page.
- Multi-select with long-press/X for batch actions: install, update, hide, add to collection.
- Empty state offers "Scan Android games", "Add ROM folder", and "Import Windows game".

### 4.4 Game detail

**Shell status:** implemented for installed Android packages, emulators, and
SAF-discovered ROMs with real labels, versions, sizes, install dates, file names,
mapped or per-game RetroArch cores, and launch actions. Runtime, driver, and
tunnel fields are stored preferences only; session FPS and performance panels in
the diagram are design-only.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ [Back]                                                    [⋯]        │
│ ┌──────────────────────────────────────────────┐                     │
│ │                                              │  ELDEN RING         │
│ │                 HERO ART                     │  Windows · Verified │
│ │                                              │  12.4 h played      │
│ │                                              │  Last played 2h ago │
│ └──────────────────────────────────────────────┘                     │
│                                                    [ ▶ Play ]        │
│                                                    [ Manage ]        │
│                                                                      │
│ Runtime     Proton 11 · Box64 · DXVK 2.7                             │
│ Driver      Turnip 26.1 (Adreno 740)                                 │
│ Network     Home WireGuard · 42 ms                                   │
│ Controls    Xbox layout · 2 controllers                              │
│ Storage     58.2 GB on internal                                      │
│                                                                      │
│ [Overview] [Launch] [Activity] [Files]                               │
└──────────────────────────────────────────────────────────────────────┘
```

Behavior:

- The primary button changes with state: Play, Install, Update, Resume, Stop.
- Per-game settings are inline accordions or a focusable side sheet, not a separate app-level settings clone.
- Changing a setting that requires a restart shows "Applies next launch" and a "Restart game" action.
- ROM entries show platform, emulator, mapped or per-game RetroArch core, file name, and SAF storage. Play hands the file to the emulator; nothing is copied or renamed.
- For RetroArch ROMs, the Launch tab shows a `RETROARCH CORE` section: **Auto** plus the curated cores for the matched platform. The first catalog entry is the automatic match. Selecting another core stores a per-game override; **Auto** clears it. The note reads `Selected: <core> · <note>. Auto match: <core>.` for an override and `Auto: <core> · matched from the <platform> platform.` otherwise. The choice persists across restarts and is passed to RetroArch as `LIBRETRO`; AstraDeck cannot verify that RetroArch has the core installed.
- Activity shows the last 5 sessions with exit code, average FPS, driver, and a "Share logs" action. For ROMs, only the launch timestamp and emulator hand-off are recorded; playtime is not tracked.
- Files shows the install path or SAF location, size, verify integrity, and open folder (if accessible).

### 4.5 Per-game settings

**Shell status:** values are stored per game but not applied. Native Android apps
ignore them, no runtime exists to consume them, and no tunnel is routed.

| Section | Controls |
|---|---|
| Runtime | Runtime kind, Wine/Proton version, prefix, architecture, Box64/FEX preset, environment variables |
| Graphics | Resolution, window mode, FPS limit, VSync, FSR, DXVK/VKD3D version, shader cache, HUD |
| Driver | Turnip pack (default/latest/pinned), `TU_DEBUG` flags, system Vulkan fallback (experimental) |
| Network | Tunnel profile, connect on launch, kill switch, DNS, MTU, split-tunnel scope |
| Controls | Layout, deadzone, vibration, touch overlay, per-game controller mapping |
| Storage | Install folder, move, verify, clear shader cache, uninstall |

Every setting has a one-line explanation and a "Reset to recommended" action. Advanced settings are behind a "Show advanced" toggle that is still controller-accessible.

### 4.6 Downloads

**Shell status:** implemented on Android with a real queue, HTTP Range resume, and
SHA-256 verification when upstream publishes a digest. The diagram below is
design-only and shows a runtime transfer that does not exist; Hangover payloads
are staged only, never installed or executed.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ Downloads                                              [Pause all]   │
│                                                                      │
│ ┌──────────────────────────────────────────────────────────────────┐ │
│ │ Runtime 2026.11        4.2 GB / 6.8 GB   62%   48 MB/s  12:40    │ │
│ │ [████████████████░░░░░░░░]                          [Pause]      │ │
│ └──────────────────────────────────────────────────────────────────┘ │
│ ┌──────────────────────────────────────────────────────────────────┐ │
│ │ Turnip 26.1 (container)  18 MB / 18 MB   100%   Installing...    │ │
│ └──────────────────────────────────────────────────────────────────┘ │
│                                                                      │
│ Completed                                                            │
│ ✓ Turnip 25.3 (rollback copy)                       [Remove]         │
│                                                                      │
│ Storage: 41.2 GB free of 256 GB                                      │
└──────────────────────────────────────────────────────────────────────┘
```

- Downloads survive app restarts via WorkManager + a foreground service.
- Pause/resume, retry, cancel, and "install later" are supported.
- Verify SHA-256 before install; show a clear error if the manifest signature fails.
- Never install an unsigned runtime or driver pack.

### 4.7 Network

**Shell status:** implemented as WireGuard/SOCKS5/HTTP profile import, storage,
per-game assignment, a stored kill-switch preference, and DNS/TCP reachability
probes. There is no `VpnService`, tunnel, or kill-switch enforcement, so the
"Connected" state and throughput in the diagram below are design-only.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ Network                                                 [+ New]      │
│                                                                      │
│ Active: Home WireGuard                    Connected · 42 ms          │
│ [Disconnect]   [Test]   Upload 1.2 MB/s · Download 8.4 MB/s          │
│                                                                      │
│ Profiles                                                             │
│ ┌──────────────────────────────────────────────────────────────────┐ │
│ │ Home WireGuard      WireGuard    Auto-connect: Windows games     │ │
│ │ Office SOCKS5       SOCKS5       Auto-connect: none              │ │
│ │ Hotel HTTP          HTTP         Auto-connect: none              │ │
│ └──────────────────────────────────────────────────────────────────┘ │
│                                                                      │
│ Split tunneling: only the selected game uses this tunnel.            │
│ Kill switch: on                                                      │
└──────────────────────────────────────────────────────────────────────┘
```

- Profile editor: protocol, endpoint, credentials, DNS, MTU, IPv6, kill switch, auto-connect, allowed apps, routes.
- "Test" runs a latency check and a UDP echo through the tunnel.
- A persistent status chip appears in the top bar when a tunnel is active.
- Import from WireGuard `.conf` and QR code; export redacts private keys.
- Clear warning when another VPN is active: Android allows only one.

### 4.8 Drivers

**Shell status:** implemented as a dedicated screen reached from
**Settings > Runtime > Drivers**. The catalog resolves live Turnip releases from
`K11MCH1/AdrenoToolsDrivers`, downloads and extracts packs into app-private
staging, and stores active-pack and per-game preferences. No emulator can import a
staged pack yet, and nothing is injected into another process.

```text
┌──────────────────────────────────────────────────────────────────────┐
│ Drivers                                                              │
│ GPU: Adreno 740 · Vulkan 1.3 · KGSL available                        │
│                                                                      │
│ Installed                                                            │
│ ┌──────────────────────────────────────────────────────────────────┐ │
│ │ Turnip 26.1 (container)   Default    [Use] [Remove] [Notes]      │ │
│ │ Turnip 25.3 (container)   Rollback   [Use] [Remove]              │ │
│ │ Turnip 26.1 (native)      Emulators  [Share] [Remove]            │ │
│ └──────────────────────────────────────────────────────────────────┘ │
│                                                                      │
│ Available                                                            │
│ Turnip 26.2-dev  Adreno 730/740/750  Experimental  [Download]        │
│                                                                      │
│ Per-game overrides                                                   │
│ Elden Ring      Turnip 26.1                                          │
│ Hades           Default                                              │
└──────────────────────────────────────────────────────────────────────┘
```

- Container and native variants are clearly labeled; native packs are for cooperating emulators, not for injecting into Android games.
- Show Mesa version, Vulkan version, GPU families, and known issues.
- If a game crashes with a driver, offer "Try previous driver" on the crash card.

### 4.9 In-game Quick Access

**Shell status:** implemented as a controller-first overlay reading real battery,
storage, network, and installed-driver values. Performance rows show unavailable
or no-runtime states instead of invented FPS, and tunnel rows state that nothing
is routed.

Opened by the Guide/Home button, a two-finger swipe from the right edge, or the top-bar status chip. It pauses input to the game (where possible) and traps focus.

```text
┌───────────────────────────────────────────────┐
│ Quick Access                            [X]   │
│ [Performance] [Graphics] [Network] [Controls] │
│                                               │
│ FPS        58      Frame time   17.2 ms       │
│ GPU        87%     CPU           42%          │
│ Temp       61°C    Battery       78%          │
│ RAM        6.1 GB  Driver        Turnip 26.1  │
│                                               │
│ Tunnel     Connected · 42 ms                  │
│ [Test tunnel]                                 │
│                                               │
│ [Resume]                    [Exit game]       │
└───────────────────────────────────────────────┘
```

- Performance tab: FPS, frame-time graph, GPU/CPU load, temperatures, battery, RAM, VRAM if available.
- Graphics tab: resolution, FPS limit, FSR, VSync, driver override (applies next launch).
- Network tab: tunnel status, latency, bytes, reconnect, kill switch.
- Controls tab: controller layout, vibration, touch overlay toggle, remap.
- Exit asks for confirmation; "Exit and stop tunnel" is the default.
- The overlay must not steal controller input from the game when closed; use a transparent, focusable window only while open.

### 4.10 Settings

Grouped list with a left category rail on tablets/TV and a single column on phones.

- **Display:** theme accent, UI scale, reduced motion, high contrast, keep screen on.
- **Audio:** output device, latency mode, volume, mute on focus loss.
- **Controls:** controller layout, deadzone, vibration, touch overlay, guide button behavior.
- **Runtime:** installed runtime, update channel, default Wine/Proton, default Box64/FEX preset, shader cache size.
- **Storage:** game folders, runtime size, driver size, clear caches, move data.
- **Network:** default tunnel, kill switch default, DNS, diagnostics.
- **Updates:** auto-update runtime/drivers, Wi-Fi only, rollback.
- **About:** version, licenses, source code, credits, privacy.
- **Developer:** log level, export logs, compatibility overrides, ADB pairing, Shizuku status.

## 5. Focus and navigation model

### 5.1 Spatial navigation

Build a small, testable spatial focus engine on top of Compose focus:

- Every focusable node registers its bounds in window coordinates.
- On a direction event, choose the nearest candidate in that direction using a weighted score: primary-axis distance + 2x secondary-axis offset + alignment penalty.
- Prefer candidates inside the same container/shelf before jumping across sections.
- Rows wrap at the edges only when the user holds the direction; otherwise stop at the edge with a subtle bounce.
- Focus restoration: returning from a game restores the exact card and scroll position.
- Focus is never lost: if the current node disappears, move to the nearest sibling or the screen's default focus.

### 5.2 Input mapping

| Input | Action |
|---|---|
| D-pad / left stick | Move focus |
| A / Cross | Activate |
| B / Circle | Back / close |
| X / Square | Context menu |
| Y / Triangle | Search (library) |
| LB / RB | Previous/next tab or shelf |
| LT / RT | Page up/down in library |
| Guide / Home | Quick Access |
| Start / Options | Pause menu (game-dependent) |
| Back | Back; long-press for Quick Access |
| Touch tap | Activate |
| Touch long-press | Context menu |
| Swipe from right edge | Quick Access |
| Pinch in library | Change grid size |
| Keyboard arrows / WASD | Move focus |
| Enter / Space | Activate |
| Esc | Back |
| Mouse | Hover reveals focus; click activates; right-click context |

### 5.3 Back behavior

- Back from a game returns to the game page, not home.
- Back from a tab returns to Home; back again exits the app (with a "Press B again to exit" toast).
- Back from Quick Access closes it and resumes the game.
- Back from a modal/sheet closes only the top layer.
- Predictive back animation is supported on Android 14+.

## 6. Component inventory

| Component | Notes |
|---|---|
| `AstraScaffold` | Background, safe insets, status bar, bottom nav, focus root |
| `TopStatusBar` | Time, Wi-Fi, battery, tunnel chip, profile |
| `HeroGame` | 16:9 art, gradient scrim, title, metadata, primary/secondary actions |
| `GameCard` | Portrait/landscape, art, title, source badge, install/update badge, focus ring |
| `Shelf` | Horizontal scroll `Row`, section title, "See all" action; cards composed eagerly so the focus engine can reach off-screen targets |
| `FilterChipRow` | Source filters, selected state, focusable |
| `PrimaryButton` | Filled accent, large hit area, loading/disabled states |
| `SecondaryButton` | Outline/tonal |
| `IconButton` | 48 dp minimum |
| `StatusChip` | Success/warning/danger, icon + label |
| `QuickAccessPanel` | Right-side sheet, tabs, focus trap, scrim |
| `PerformanceGraph` | Frame-time sparkline, 60/120 fps guides |
| `SettingRow` | Title, summary, value, chevron/toggle |
| `SettingSheet` | Focusable options list, recommended marker |
| `DownloadCard` | Progress, speed, ETA, pause/resume |
| `EmptyState` | Illustration, message, primary action |
| `ErrorCard` | Human-readable error, retry, logs, suggested fix |
| `ConfirmSheet` | Destructive confirmation, default safe action |
| `ControllerHintBar` | Contextual A/B/X/Y hints, auto-hides |

## 7. Compose implementation plan

### 7.1 Stack

- Kotlin 2.x, Jetpack Compose (BOM), Material 3 as a base but heavily themed.
- Navigation Compose with type-safe routes.
- Hilt for DI (or Koin if build speed matters; choose one and stay consistent).
- Room + DataStore + Paging 3.
- Coil for images, with memory/disk cache and request prioritization.
- WorkManager for downloads; foreground service for active sessions.
- Baseline Profiles + Macrobenchmark.
- Paparazzi or Roborazzi for screenshot tests.

### 7.2 Module boundaries

```text
core:designsystem   tokens, components, focus engine, previews
core:model          immutable domain models
core:data           repositories, mappers
core:database       Room
core:datastore      preferences
core:native         JNI + AIDL clients
feature:*           screen + ViewModel + UI state
app                 nav graph, DI, activity
```

Feature modules must not depend on each other; shared UI goes in `core:designsystem` or `core:ui`.

### 7.3 State management

- MVI-style: `UiState` (immutable), `UiEvent`, `UiEffect`.
- ViewModels expose `StateFlow<UiState>`; collect with `collectAsStateWithLifecycle`.
- One-off effects (navigation, snackbar) use `Channel`/`SharedFlow`.
- Model classes are `@Immutable`; lists use `ImmutableList` or persistent collections where it measurably reduces recomposition.
- Do not put `Context`, `NavController`, or repositories in UI state.

### 7.4 Focus engine

```kotlin
@Stable
class SpatialFocusController {
    fun register(node: FocusNode)
    fun unregister(node: FocusNode)
    fun move(direction: Direction): Boolean
    fun requestInitialFocus()
}
```

- Use `Modifier.onFocusChanged` + `Bounds` in window coordinates.
- Handle key events at the root with `onPreviewKeyEvent`; do not let the system consume D-pad events.
- Provide a `FocusGroup` for shelves and grids so focus does not jump between unrelated rows.
- Keep separate focus layers for the main shell, the Quick Access overlay, and first-run onboarding (`FocusLayers.MAIN`, `OVERLAY`, `ONBOARDING`). The host switches the active layer when an overlay opens or closes, so controls behind a modal are unreachable until it closes.
- Compose focusable lists eagerly. A focus node only exists while its composable is composed, so lazy containers hide off-screen targets from the engine; use scroll containers with `BringIntoViewRequester` instead.
- Test the engine with pure unit tests: given a set of rectangles and a direction, assert the chosen target.

### 7.5 Performance rules

- 60 fps minimum on mid-range devices; 120 fps where the display supports it.
- Avoid `Modifier.blur` on large surfaces; use pre-rendered gradients/scrims.
- Use `AsyncImage` with explicit size and `ContentScale.Crop`; never load full-resolution art into a card.
- Prefetch the next hero image and the first screen of each shelf.
- Keep the composition tree shallow. Use non-lazy `Column`/`Row` scroll containers with stable keys for focusable lists: the custom focus engine can only navigate to composed nodes, so `LazyColumn`/`LazyRow`/`LazyVerticalGrid` would make off-screen targets unreachable. Revisit with a focus-aware lazy layout once the library grows past a few hundred items.
- Avoid `remember` with unstable keys; use `derivedStateOf` for scroll-dependent UI.
- Run Macrobenchmark on the target device; track frame timing and startup time.
- Use `androidx.compose.runtime.tracing` and Perfetto for jank investigations.

### 7.6 Theming

- Dark theme only in v1; light theme is a later accessibility option.
- Three selectable shell themes, persisted in `astradeck_ui` under `theme`:
  - **AstraDeck** (`astra`): cyan/violet aurora backdrop, 14 dp cards, 24 dp panels.
  - **NeoStation** (`neostation`): amber/teal station grid, 8 dp cards, 18 dp panels.
  - **NeoSwitch** (`neoswitch`): modern console tiles, 20 dp cards, 28 dp panels, filled nav selection.
- Theme choice lives in Settings > Appearance. `DeckPalette` drives color and `DeckStyle` drives backdrop, card, panel, button, and nav geometry.
- Themes are original AstraDeck styling. No Valve or Nintendo fonts, icons, sounds, logos, or artwork are used.
- High-contrast mode: pure black background, white text, yellow focus ring.
- Font scale up to 200%; layouts must reflow, not clip.
- Use `WindowInsets` for edge-to-edge on Android 15+; never draw under the camera cutout without padding.

## 8. Accessibility

- Every interactive element has a content description; game cards announce title, source, install state, and compatibility.
- Focus order follows visual order; the focus ring is visible in high-contrast mode.
- Color is never the only signal; use icons and text for status.
- Support TalkBack, Switch Access, and keyboard-only navigation.
- Respect reduced motion and disable haptics when the system says so.
- Minimum touch target 48x48 dp.
- Captions for any video; no autoplay audio.
- Provide a "controller-only" onboarding path that never requires touch.

## 9. Content and asset policy

- All icons, illustrations, and sounds are original or licensed for redistribution.
- Game art comes from the user's files, local metadata, or a metadata provider whose terms allow it. Do not scrape store art without permission.
- No Valve-owned assets, fonts, logos, or sounds. "SteamOS-inspired" is a descriptive phrase in documentation, not a product name.
- Provide a credits/licenses screen listing every third-party asset and component.
- User-uploaded art is stored locally; no cloud upload by default.

## 10. UI milestones

| Milestone | Deliverable | Demo criteria |
|---|---|---|
| U0 | Design tokens, component gallery, focus engine prototype | Controller moves focus through a mock home screen |
| U1 | Home + Library + Game detail with mock data | 60 fps, no touch required, back stack correct |
| U2 | Real Android app library + launch | Launch an installed Android game and return |
| U3 | Downloads + Drivers + Network screens | Install a driver pack, create a tunnel profile |
| U4 | In-game Quick Access + HUD | Open overlay over a running game, exit cleanly |
| U5 | Settings + onboarding + accessibility pass | Fresh install to first game with controller only |
| U6 | Desktop companion visual parity | Companion matches tokens and navigation patterns |

## 11. Open questions

1. Should the home hero auto-rotate among featured games, or stay fixed until the user changes it? Recommendation: fixed; auto-rotation fights focus.
2. Should the library default to grid or list on phones? Recommendation: grid; list is a power-user toggle.
3. Do we need a "Collections" feature in v1? Recommendation: defer; source filters are enough.
4. Should Quick Access pause the game? Recommendation: pause input and, where the runtime supports it, `SIGSTOP` the process tree; otherwise show a warning that the game continues.
5. How much of the desktop companion UI is shared with Android? Recommendation: share tokens and component specs, not Compose code; the companion is React.
