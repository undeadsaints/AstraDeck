# 12 — Dual-Screen Support

Status: design + implementation contract (0.8). **No dual-screen hardware has
been verified yet** and no companion UI is wired in 0.8.0; this document and
[ADR-0007](adr/0007-dual-screen.md) fix the approach before code ships.

## 1. Why

Dual-screen Android handhelds such as the **AYN Thor** add a second AMOLED panel
below the main display. Astra's controller-first shell and embedded libretro
host only need standard Android APIs to make that panel useful:

- **Shell companion** — while browsing Home, Library, or a game detail page,
  the second screen shows a focused panel for the selected game (cover, title,
  resume state, save slots) and leaves the main display uncluttered.
- **Session deck** — during an embedded libretro session, the second screen
  shows the Save State Timeline (slot 0 automatic resume plus slots 1–4 manual
  checkpoints), the Controller Lab live readout, and game/core info.
- **Future** — a touch gamepad or secondary viewport on the lower panel while
  the main display keeps the full-size picture.

Nothing requires root, vendor SDKs, or screen capture. ROMs and save states
stay device-local; the second screen renders the same state as the primary UI.

## 2. Platform building blocks

### Display discovery

- `DisplayManager.getDisplays()` lists logical displays. Secondary displays
  suitable for a presentation surface carry `Display.FLAG_PRESENTATION`; the
  default display does not.
- `DisplayManager.registerDisplayListener()` tracks hot-plug, wake/doze, and
  removal.
- Size, density, rotation, and refresh rate come from the live `Display` /
  `Display.Mode`; never hard-code AYN Thor resolutions or aspect ratios.
- `Display.STATE_ON` vs `STATE_DOZE`/`STATE_OFF` decides whether the companion
  draws or sleeps.

### Showing content on the second display

Two public, supported routes (see ADR-0007):

1. **`Presentation` + Compose** — `Presentation(context, display)` is a `Dialog`
   bound to a secondary display (`TYPE_APPLICATION_PRESENTATION`). It does not
   appear in Recents and is dismissed automatically when the display goes away.
   Hosting Compose requires the presentation to implement `LifecycleOwner`,
   `ViewModelStoreOwner`, and `SavedStateRegistryOwner` and to install those on
   the `ComposeView` before `setContent`.
2. **Activity on a display** — `ActivityOptions.makeBasic()
   .setLaunchDisplayId(display.id)` (API 26+) launches an activity directly on a
   secondary display. Use it when the second screen needs full activity
   semantics (own insets, back stack, focus, touch input).

Astra uses **`Presentation`** for the informational companion panel and reserves
`launchDisplayId` for future full-screen second-display activities (touch
gamepad, secondary viewport).

### Input and focus

- Gamepad and key events stay on the primary activity. The companion must not
  take key focus (`FLAG_NOT_FOCUSABLE`), so controller shortcuts never leak to
  the second screen.
- Touch on the companion surface (on panels that support it) routes to the same
  actions as the primary UI. The primary activity stays the single source of
  truth for selection and sessions.
- `Presentation.onDisplayRemoved` / `dismiss()` must cancel observers and clear
  state; losing the panel mid-session must never disturb the primary screen.

## 3. Astra contract

### Setting

- Preference `dual_screen_mode` in `astradeck_ui`: `off` | `auto`, default
  `off`. `off` never creates a presentation. `auto` attaches whenever the app
  is in the foreground, boot is finished, and a presentation display exists.

### State (read-only slice shared with the primary UI)

| Field | Source |
|---|---|
| Selected game, cover path | Selection reported to `AstraApp` (same signal Ambient Artwork uses) |
| Slot 0 resume state | `SaveStateStore.Info` under the embedded-core match rule |
| Save State Timeline slots | `SaveStateStore` slots 0–4 for the running session |
| Live controller input | `ControllerInputMonitor` StateFlow (Controller Lab) |
| Session info | Game title, embedded core name, elapsed wall time |

### Screen behavior

| Primary state | Companion panel |
|---|---|
| Boot / onboarding | No presentation attached |
| Home (shelves or console), Library, Game detail | "Now selected": cover, title, platform, RESUME chip, last played, save slots for that game |
| Embedded session | "Session deck": game + core, Save State Timeline (auto + four manual slots, with age and DIFFERENT CORE state), Controller Lab readout, pause/resume hint |
| Other tabs (Downloads, Themes, Settings, Emulators, Apps, Network) | Minimal Astra mark, clock, and status; no game data |
| App backgrounded | Presentation dismissed |

The companion never starts a second libretro instance and never duplicates the
game loop.

## 4. AYN Thor notes

- The Thor ships two AMOLED panels and a dual-display mode. Expected layout:
  main upper display for the shell or game, lower panel for the companion.
  Confirm the actual topology (two logical displays vs one logical display with
  two panels) with `dumpsys display` before coding against it.
- If the lower panel appears as a logical display with `FLAG_PRESENTATION`, the
  standard `Presentation` path works unchanged.
- If the panel is reachable only through a vendor "dual screen mode" that hides
  it from `DisplayManager`, Astra documents that limitation rather than adding a
  proprietary SDK.
- Battery: the companion renders static content (the live readout ticks only
  while a session is active) and dims when the panel dozes.
- Controller input remains on the main activity; lower-panel touch mirrors the
  actions already available through Quick Access and Game Detail.

## 5. Limitations and non-goals (0.8.0)

- No dual-screen hardware was available in this workspace (test device: AYN
  Odin 2 Portal, single display, Android 13 / API 33). Nothing here is claimed
  as device-verified.
- No second-screen video mirroring, no independent game rendering, no casting
  protocols (Miracast/Chromecast), no network video.
- No touch gamepad in 0.8; it follows once the companion panel is verified on
  hardware.
- AOSP's developer option "Simulate secondary displays"
  (`settings put global overlay_display_devices ...`) may be absent on OEM
  builds; an AOSP emulator image is the development fallback.

## 6. Verification plan (requires hardware or simulated display)

1. `adb shell dumpsys display | Select-String "DisplayDeviceInfo|mDisplayId"` —
   confirm a second logical display with `FLAG_PRESENTATION`.
2. Enable `dual_screen_mode=auto`, cold start, confirm the companion attaches
   and shows the selected game; move through Home, Library, and Game detail and
   confirm it follows the selection.
3. Launch an embedded session; confirm "Session deck" shows the save slots,
   Controller Lab readout, and core info; pause and exit — the companion returns
   to "Now selected".
4. Disable the setting, background the app, detach the panel (if hot-pluggable),
   rotate, and force-stop; confirm no leaked presentations, no ANR, and no app
   `FATAL EXCEPTION` in logcat.
5. Battery/thermal spot check with the companion attached for 15 minutes.
6. Emulator-only pre-check: simulated secondary display plus host-side
   `adb exec-out` capture; never write screenshots or text files to device
   storage.
