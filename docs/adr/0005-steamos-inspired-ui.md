# ADR-0005: Original SteamOS-Inspired UI

- Status: Accepted
- Date: 2026-11-27

## Context

The user wants a SteamOS-style interface. SteamOS Gaming Mode has a recognizable language: dark immersive surfaces, art-first hero content, horizontal shelves, a library grid, controller focus, and a Quick Access overlay.

Copying Valve's visual assets, fonts, icons, sounds, or exact layouts would create trademark/copyright risk and make the product feel derivative.

## Decision

Build an **original design system** inspired by the interaction model, not a visual clone:

- Dark, art-first surfaces with a cyan/violet accent.
- Controller-first spatial focus with a visible focus ring.
- Home hero, shelves, library grid, game page, Quick Access overlay.
- Original typography (not Motiva Sans), icons, sounds, and illustrations.
- No Valve logos, store art, or Steam branding.
- Compose implementation with a custom focus engine and screenshot tests.

## Consequences

Positive:

- Distinct brand and no Valve asset licensing.
- Full control over accessibility, performance, and device layouts.
- The interaction model is familiar to Steam Deck users without impersonating it.

Negative:

- More design work than copying a screenshot.
- Users expecting an exact SteamOS clone may be surprised.
- The focus engine and component library must be built and tested.

## Alternatives rejected

- Pixel-perfect SteamOS clone: legal risk and no product identity.
- Standard Material 3 phone UI: fails the console-first requirement.
- Compose for TV defaults: too TV-specific and not enough control over the handheld layout.
