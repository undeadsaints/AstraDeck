# ADR-0001: Native Android App + Tauri Desktop Companion

- Status: Accepted
- Date: 2026-11-27

## Context

The product needs a console-like Android UI, deep integration with Android services (`VpnService`, `PackageManager`, foreground services, input devices), native runtime process control, and a desktop companion for ADB-based setup and management.

Candidates:

1. Native Android (Kotlin + Compose) + Tauri desktop.
2. Flutter + Tauri.
3. React Native + Electron.
4. Web app + native shell.

## Decision

Use **Kotlin + Jetpack Compose** for Android and **Tauri 2 + React + Rust** for desktop.

## Consequences

Positive:

- Best access to Android APIs, focus/input handling, foreground services, and native process control.
- Compose gives precise control over the SteamOS-inspired focus UI.
- Tauri's Rust backend fits ADB, file transfer, SOCKS5, and WireGuard work; installers are small.
- Shared design tokens can be implemented in both UI stacks without sharing code.

Negative:

- Two UI codebases (Compose and React).
- The team needs Kotlin, Rust, and TypeScript skills.
- Desktop and Android UI parity must be maintained manually.

## Alternatives rejected

- Flutter: good UI control, but native Android service/input integration still requires Kotlin, adding a layer.
- React Native: weaker for focus-driven 10-foot UI and native runtime control.
- Electron: larger installers and heavier runtime; the existing team experience is noted but not decisive.
- Web app: cannot provide the required native integration.
