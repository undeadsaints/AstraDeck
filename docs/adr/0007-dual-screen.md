# ADR-0007: Dual-Screen Companion via Standard Android Presentation APIs

- Status: Accepted
- Date: 2026-12-18

## Context

Dual-screen Android handhelds such as the AYN Thor expose a second display.
Astra wants a controller-first companion panel (selected game, save states,
embedded-session status, live input readout) without vendor SDKs, root, or a
second game loop. Android offers two public routes: a `Presentation` dialog
bound to a secondary display, or launching an activity on a display with
`ActivityOptions.setLaunchDisplayId`.

## Decision

- Discover displays with `DisplayManager`; treat secondary displays carrying
  `Display.FLAG_PRESENTATION` as companion surfaces and listen for changes.
- Use a lifecycle-aware Compose `Presentation` on the secondary display for the
  informational companion panel.
- Reserve `ActivityOptions.setLaunchDisplayId` for future full-screen
  second-display activities such as a touch gamepad or a dedicated viewport.
- Keep the primary activity as the single owner of controller input, game
  sessions, and selection state. The companion renders a read-only slice and
  routes touch actions through shared stores.
- Gate the feature behind the `dual_screen_mode` preference, default `off`; no
  presentation is created when the setting is off or no suitable display
  exists.
- Use only public Android APIs: no vendor SDK, casting protocol, or root.

## Consequences

Positive:

- Works on any device that exposes a secondary presentation display, including
  the AYN Thor if its lower panel is a standard logical display.
- No second libretro instance, no duplicated game loop, low battery cost.
- Isolated failure domain: dismissing the presentation never affects the
  primary UI.

Negative:

- Hosting Compose inside `Presentation` needs explicit lifecycle, view-model
  store, and saved-state registry owners.
- Device-specific dual-display modes that hide the second panel from
  `DisplayManager` cannot be supported without vendor SDKs and stay out of
  scope.
- Hardware verification waits for a dual-screen device or an AOSP secondary
  display simulation.
