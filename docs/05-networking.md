# 05 - Per-Game VPN and Proxy Tunneling

## 1. Goal

Let a specific game use a VPN or proxy without routing the whole device, and without leaking traffic if the tunnel drops. Two primary use cases:

1. **Internet tunneling:** route a game's traffic through a WireGuard endpoint, SOCKS5 proxy, or HTTP CONNECT proxy for privacy, region access, or a better route.
2. **LAN reachability (optional):** connect to a desktop relay that bridges into a home LAN, so LAN-only games can find each other. This is a later extension; the core v1 is per-game internet tunneling.

> **0.3.2 status:** profile import/storage, per-game assignment, the kill-switch
> preference, and endpoint reachability probes are implemented. There is no
> `VpnService`, packet routing, DNS leak protection, or kill-switch enforcement.
> WireGuard `PrivateKey` and `PresharedKey` values are discarded at import. See
> [11-implementation-status.md](11-implementation-status.md).

## 2. Why Android `VpnService`

Android provides a single `VpnService` API that creates a TUN interface and routes traffic from selected apps. Key properties:

- Only one VPN can be active per user/profile at a time.
- Per-app filtering uses `addAllowedApplication(package)` or `addDisallowedApplication(package)`, not both.
- If an allowlist is non-empty, only those apps use the VPN; all other apps use the underlying network.
- The VPN app's own tunnel socket must be protected with `VpnService.protect(fd)` to avoid a loop.
- The user must approve the VPN with a system dialog.
- A VPN service must run in the foreground with a persistent notification.

This is exactly the primitive we need for "only this game uses the tunnel."

### 2.1 UID implications

| Scenario | Allowlist | Consequence |
|---|---|---|
| Native Android game | `com.game.package` | Only that game is tunneled |
| Windows game in our app (v1) | `com.astradeck` | All AstraDeck traffic is tunneled while the session is active |
| Windows game in a separate runtime APK (v2) | `com.astradeck.runtime` | Only the runtime is tunneled; frontend traffic bypasses |

For v1, keep tunnel sessions scoped to gameplay, protect control sockets, and avoid background sync during a session. The v2 split-runtime design removes the tradeoff.

## 3. Protocol support

| Protocol | Transport | UDP | Auth | Use |
|---|---|---|---|---|
| WireGuard | UDP | Yes | Keys | Best general-purpose per-game VPN |
| SOCKS5 | TCP control + TCP/UDP relay | Yes (UDP ASSOCIATE) | Username/password | Proxy servers, desktop relay, full-cone NAT |
| HTTP CONNECT | TCP | No | Basic/Bearer | Simple proxies, non-UDP games |
| Shadowsocks | TCP/UDP | Yes | PSK | Later; not v1 |

### 3.1 WireGuard

Use `com.wireguard.android:tunnel` (Apache-2.0), the embeddable WireGuard tunnel library. It:

- Implements the WireGuard protocol via `wireguard-go` and JNI.
- Creates a TUN interface and configures addresses, routes, DNS, and MTU.
- Supports included/excluded applications in the tunnel configuration.
- Handles key management and handshakes.

Profile fields:

- Private key (Keystore-encrypted), peer public key, preshared key (optional).
- Endpoint host/port, allowed IPs, persistent keepalive.
- Interface addresses (IPv4/IPv6), DNS, MTU (default 1420).
- Included apps (the game or runtime package).
- Kill switch and auto-connect.

Do not implement WireGuard crypto ourselves. Do not log private keys.

### 3.2 SOCKS5

Use `hev-socks5-tunnel` (MIT), a lightweight tun2socks library with an Android AAR:

- IPv4/IPv6.
- TCP redirect.
- UDP redirect with full-cone NAT, UDP-in-UDP, and UDP-in-TCP.
- Optional DNS mapping (`mapdns`).
- Configurable MTU, buffer sizes, session limits, and logging.

Flow:

1. `VpnService.Builder.establish()` returns a TUN file descriptor.
2. Pass the fd to `hev_socks5_tunnel_main_from_str()` with a YAML config.
3. The library reads IP packets from TUN, opens SOCKS5 connections, and writes responses back.
4. Protect the upstream SOCKS5 socket with `VpnService.protect()` to avoid a loop.

### 3.3 HTTP CONNECT

HTTP CONNECT only handles TCP. Options:

- Use a `tun2socks` implementation that supports HTTP upstream (for example, a Go-based tun2socks with a proxy adapter).
- Or run a local SOCKS5-to-HTTP bridge and point hev at it.
- Clearly label HTTP profiles as "TCP only; some games will not work."

Do not pretend HTTP CONNECT is equivalent to WireGuard for multiplayer games.

## 4. Architecture

```mermaid
flowchart TB
    subgraph App["AstraDeck"]
        UI["Network UI"]
        PROFILE["TunnelProfile store"]
        SESSION["Session service"]
        VPN["TunnelService (VpnService)"]
        WG["WireGuard backend"]
        T2S["hev-socks5-tunnel"]
        STATE["Tunnel state flow"]
    end

    subgraph Device["Android network"]
        TUN["TUN interface"]
        GAME["Game app / runtime UID"]
        NET["Wi-Fi / cellular"]
    end

    subgraph Remote["Remote endpoint"]
        WGS["WireGuard server"]
        S5["SOCKS5 server"]
        HTTP["HTTP proxy"]
    end

    UI --> PROFILE
    SESSION --> VPN
    PROFILE --> VPN
    VPN --> WG
    VPN --> T2S
    VPN --> TUN
    TUN --> GAME
    WG --> WGS
    T2S --> S5
    T2S --> HTTP
    VPN --> STATE
    STATE --> UI
    WG -. protected socket .-> NET
    T2S -. protected socket .-> NET
```

## 5. Profile model

```text
TunnelProfile
  id
  name
  protocol: WIREGUARD | SOCKS5 | HTTP
  enabled
  endpoint: host, port
  credentialsRef            # Keystore alias, never plaintext in DB
  wireGuardConfigRef        # encrypted blob or imported .conf
  dns: list<InetAddress>
  mtu: int
  ipv6: ENABLED | DISABLED | BLOCKED
  routes: ALL | INCLUDE_CIDRS | EXCLUDE_CIDRS
  includedPackages: list<string>
  killSwitch: bool
  autoConnect: bool
  connectTimeoutMs
  lastLatencyMs
  lastConnectedAt
```

### 5.1 Validation

- Endpoint reachable (TCP handshake or WireGuard handshake) before launching the game, unless the profile is "best effort."
- DNS resolves; if not, fail with a clear message.
- MTU is within 1280-1500; warn outside 1380-1480 for WireGuard.
- Included packages are installed.
- Another VPN is not active; if it is, explain that Android allows only one and offer to replace it.

## 6. Lifecycle

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Preparing: game launch + auto-connect
    Preparing --> Connecting: permission granted
    Preparing --> Failed: permission denied / invalid profile
    Connecting --> Connected: handshake + route ready
    Connecting --> Failed: timeout / auth error
    Connected --> Degraded: packet loss / handshake stale
    Degraded --> Connected: recovered
    Degraded --> Failed: timeout
    Connected --> Stopping: game exit / user disconnect
    Degraded --> Stopping: game exit
    Failed --> Stopping: cleanup
    Stopping --> Idle
```

### 6.1 Launch sequence

1. Session service asks the tunnel controller to prepare the game's profile.
2. Controller calls `VpnService.prepare()` if the user has not granted permission.
3. Controller starts `TunnelService` with the profile ID and target package.
4. Service builds the TUN interface with the allowlist, routes, DNS, and MTU.
5. WireGuard connects or hev starts.
6. Service waits for a readiness signal (handshake, first successful DNS query, or a test packet).
7. If ready, launch the game. If not ready, show a retry/offline choice based on the profile.
8. On game exit, stop the tunnel and restore the previous network state.

### 6.2 Failure behavior

- **Kill switch on:** keep the TUN up and drop packets; show a persistent "Tunnel lost - game traffic blocked" notification; offer reconnect or exit.
- **Kill switch off:** stop the tunnel, warn that traffic is now using the normal network, and let the user decide.
- Never silently fall back when the profile says kill switch is on.

## 7. DNS, IPv6, MTU, and leaks

### 7.1 DNS

- WireGuard: set DNS to a resolver reachable through the tunnel; route the resolver IP through the tunnel.
- SOCKS5: use `mapdns` to map DNS queries to virtual IPs and forward them through the proxy, or set a remote DNS server and route it through the tunnel.
- Block DNS to other interfaces while the tunnel is active where possible.
- Test with a DNS leak test domain and a packet capture on the host.

### 7.2 IPv6

- If the tunnel supports IPv6, add `::/0` and an IPv6 DNS server.
- If not, either block IPv6 entirely for the allowed apps or add a blackhole route. Do not let IPv6 bypass the tunnel.
- Expose the choice in the profile: Enabled / Disabled / Blocked.

### 7.3 MTU

- WireGuard default 1420; SOCKS5 default 1500; test 1380-1420 on cellular.
- Large UDP packets may fragment; games are sensitive. Provide a "MTU test" tool.
- hev-socks5-tunnel supports configurable TCP/UDP buffers; tune for throughput vs memory.

### 7.4 Leaks

- Protect the tunnel's own sockets.
- Do not add the frontend to the allowlist for Windows games in v2.
- Verify that traffic from non-allowed apps still uses the normal network.
- Verify that traffic from the allowed app does not leak when the tunnel is down (kill switch).
- Check IPv6, DNS, and QUIC/UDP 443.

## 8. Desktop relay and server

The desktop companion can act as an endpoint for per-game tunnels.

### 8.1 SOCKS5 relay (v1)

- Rust SOCKS5 server with TCP and UDP ASSOCIATE.
- Bind to LAN or localhost; require username/password; show a QR code.
- No TUN/NAT setup required, so it works on Windows, Linux, and macOS.
- The device's tunnel profile points at the desktop's LAN IP and port.
- Use case: route game traffic through the desktop's network, or reach a LAN behind the desktop.

### 8.2 WireGuard server (later)

- Use `boringtun` or the platform WireGuard implementation.
- Requires TUN creation and NAT/forwarding:
  - Linux: nftables/iptables MASQUERADE.
  - macOS: pf.
  - Windows: WinNAT or a user-mode NAT; more complex.
- Generate a device config and QR code.
- This is an advanced feature; do not block v1 on it.

### 8.3 LAN/WiFi tunneling (optional, later)

The original goal includes "WiFi and internet tunneling for games that need a network connection." Per-game VPN/proxy covers internet traffic. LAN-only games need extra work because a routed VPN is Layer 3 and does not carry Ethernet broadcasts or multicast.

Three levels of support:

| Level | What works | What does not |
|---|---|---|
| Direct IP | Games that let you type a host IP connect through WireGuard or SOCKS5 | Games that only discover via broadcast |
| Broadcast relay | A desktop relay forwards UDP broadcast/multicast discovery packets between the device and the LAN | Games with custom discovery, NAT punch-through, or link-local requirements |
| Virtual LAN (L2) | Full LAN behavior with a Layer 2 overlay (ZeroTier/tinc-style) | Not planned for v1; adds a second network stack and significant complexity |

Recommended v1.1 approach:

1. Device connects to the desktop over WireGuard.
2. Desktop enables IP forwarding and NAT between the WireGuard subnet and the home LAN.
3. Desktop runs a UDP broadcast relay for the game's discovery ports (for example, 255.255.255.255:port) and forwards packets to the device's tunnel IP.
4. The device routes the game's traffic through the tunnel; the game sees the desktop's LAN peers.
5. Document per-game ports and known limitations.

Do not claim universal LAN support. Many modern games use relay servers, NAT punch-through, or platform services that cannot be bridged this way. Test each game and label it accordingly.

## 9. Security and privacy

- Store private keys and proxy passwords in Android Keystore-backed encrypted storage.
- Never log packet contents, credentials, or full URLs.
- Redact secrets in exported logs and QR codes.
- Request VPN permission with a clear explanation; do not enable it silently.
- Do not bundle or resell VPN/proxy endpoints.
- No telemetry; optional crash reports exclude network details by default.
- Warn that using a VPN/proxy may violate a game's terms of service; the user is responsible.

## 10. Testing

### 10.1 Functional

- WireGuard connect/disconnect, handshake, reconnect after network change.
- SOCKS5 TCP and UDP; full-cone NAT; DNS mapping.
- HTTP CONNECT TCP only; clear warning for UDP games.
- Per-app allowlist: only the target app is tunneled.
- Kill switch: no traffic when the tunnel drops.
- IPv6: tunneled or blocked; no leaks.
- MTU: 1280, 1380, 1420, 1500.
- Suspend/resume, Wi-Fi <-> cellular handoff, airplane mode.
- Multiple profiles; switching profiles while a game is running (requires restart or reconnect).

### 10.2 Test tools

- A local SOCKS5 server with UDP echo (`hev-socks5-server` or a test harness).
- A WireGuard test server with a known endpoint.
- `iperf3` for throughput, `ping`/UDP echo for latency and loss.
- DNS leak test domain and a packet capture on the relay.
- Android `dumpsys connectivity` and `dumpsys netpolicy` for route verification.

### 10.3 Acceptance criteria

- A UDP multiplayer game works through SOCKS5 and WireGuard.
- A native Android game is tunneled while other apps are not.
- A Windows game in the runtime is tunneled; frontend traffic bypasses in v2.
- No DNS/IPv6 leaks in the test matrix.
- Tunnel loss is detected within 5 seconds; kill switch blocks traffic.
- Reconnect succeeds after Wi-Fi/cellular handoff.

## 11. Limitations

- Android allows only one active VPN. A user with a corporate VPN cannot run both simultaneously.
- Kernel-level anti-cheat may flag VPN/proxy use; not supported.
- HTTP CONNECT does not support UDP.
- Some games use hardcoded DNS or raw sockets; test per game.
- PRoot is not a network namespace; all runtime processes share the app UID and the tunnel allowlist.
- A userspace WireGuard implementation has more CPU overhead than a kernel module; acceptable for games, but benchmark.

## 12. Effort

| Work | Estimate |
|---|---|
| VpnService + profile model + UI | 2-3 weeks |
| WireGuard integration + lifecycle | 2-3 weeks |
| SOCKS5/tun2socks integration + UDP | 2-3 weeks |
| DNS/IPv6/kill switch hardening | 2 weeks |
| Desktop SOCKS5 relay + QR | 2 weeks |
| Test harness + device matrix | 2 weeks |

Total: ~10-14 engineer-weeks for a solid v1, plus ongoing game-specific testing.
