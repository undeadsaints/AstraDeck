# ADR-0004: Per-Game Tunneling with Android VpnService

- Status: Accepted
- Date: 2026-11-27

## Context

Games may need a VPN or proxy for privacy, region access, or a better route. Routing the entire device is undesirable and conflicts with other apps. Android provides `VpnService`, which can route traffic per app using an allowlist.

Protocol requirements:

- UDP support is mandatory for multiplayer.
- WireGuard is the best general-purpose VPN.
- SOCKS5 with UDP ASSOCIATE covers proxy servers and a desktop relay.
- HTTP CONNECT is TCP-only.

## Decision

Implement a `TunnelService` using Android `VpnService`:

- **WireGuard** via `com.wireguard.android:tunnel` (Apache-2.0).
- **SOCKS5** via `hev-socks5-tunnel` (MIT) for TCP and UDP.
- **HTTP CONNECT** as a TCP-only option with a clear warning.
- Per-app allowlist for the target game or runtime package.
- Kill switch, DNS leak protection, IPv6 handling, MTU configuration.
- Tunnel lifecycle tied to the game session; stop on exit.

For v1, Windows games run in the same app UID, so the allowlist includes the AstraDeck package and the frontend's traffic is also tunneled during a session. v2 moves the runtime to a separate package/UID so only the runtime is tunneled.

## Consequences

Positive:

- Only the selected game is affected (native games immediately; Windows games after the v2 split).
- UDP support through WireGuard and SOCKS5.
- No root, no iptables.
- Desktop companion can provide a SOCKS5 relay without TUN/NAT.

Negative:

- Only one VPN can be active per user.
- The v1 same-UID limitation requires care with background traffic.
- Kill switch behavior must be implemented in userspace; a force-stop can leak.
- Some games use hardcoded DNS or raw sockets; per-game testing is required.

## Alternatives rejected

- Device-wide VPN: too broad, conflicts with user VPNs.
- SOCKS5 proxy environment variables only: does not cover UDP or all games.
- Root iptables: violates the no-root constraint.
- Always-on VPN: not per-game and harder to switch dynamically.
