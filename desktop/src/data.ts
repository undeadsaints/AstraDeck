// Fictional sample data for labelled prototype pages. None of this is read from
// a device, and none of it represents an installed runtime, driver, or tunnel.

export type Page =
  | "dashboard"
  | "library"
  | "downloads"
  | "runtime"
  | "drivers"
  | "network"
  | "logs"
  | "settings";

export type Source = "Windows" | "Android" | "Emulator";
export type Compatibility = "Verified" | "Playable" | "Experimental";
export type Motif = "peaks" | "city" | "orbit" | "forest" | "waves" | "ember";

export interface Game {
  id: string;
  title: string;
  source: Source;
  developer: string;
  year: number;
  genre: string;
  sizeGb: number;
  compatibility: Compatibility;
  installed: boolean;
  lastPlayed: string;
  runtime: string;
  driver: string;
  network: string;
  palette: [string, string, string];
  motif: Motif;
}

export interface DriverPack {
  id: string;
  name: string;
  variant: "Container" | "Native";
  role?: "Default" | "Rollback" | "Emulators";
  mesa: string;
  vulkan: string;
  size: string;
  gpuFamilies: string;
  status: "Verified" | "Experimental";
  notes: string;
  installed: boolean;
}

export interface DownloadItem {
  id: string;
  name: string;
  detail: string;
  progress: number;
  size: string;
  speed: string;
  eta: string;
  state: "Downloading" | "Installing" | "Complete" | "Queued";
}

export interface LogEntry {
  id: string;
  time: string;
  level: "INFO" | "WARN" | "ERROR" | "DEBUG";
  tag: string;
  message: string;
}

export interface TunnelProfile {
  id: string;
  name: string;
  protocol: string;
  endpoint: string;
  latencyMs: number;
  autoConnect: string;
  active: boolean;
}

export const device = {
  name: "AYN Odin 2",
  model: "Odin2",
  soc: "Snapdragon 8 Gen 2",
  gpu: "Adreno 740",
  android: "14",
  api: 34,
  ram: "12 GB",
  storage: "256 GB",
  free: "107.8 GB",
  kernel: "5.15.104",
  vulkan: "1.3",
  connection: "USB · authorized",
  status: "Supported" as const,
  battery: 78,
  temperature: "42°C",
  lastSeen: "just now",
};

export const games: Game[] = [
  {
    id: "ashen-vale",
    title: "Ashen Vale",
    source: "Windows",
    developer: "Northlight Studio",
    year: 2024,
    genre: "Action RPG",
    sizeGb: 58.2,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "2h ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Home WireGuard · 42 ms",
    palette: ["#1B3A4B", "#0B1620", "#E9A25B"],
    motif: "peaks",
  },
  {
    id: "neon-drift",
    title: "Neon Drift",
    source: "Windows",
    developer: "Afterglow Games",
    year: 2025,
    genre: "Racing",
    sizeGb: 34.8,
    compatibility: "Playable",
    installed: true,
    lastPlayed: "Yesterday",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Office SOCKS5 · 68 ms",
    palette: ["#2A1145", "#0B0F2A", "#FF3D8B"],
    motif: "city",
  },
  {
    id: "hollow-circuit",
    title: "Hollow Circuit",
    source: "Windows",
    developer: "Nullpoint",
    year: 2023,
    genre: "Immersive Sim",
    sizeGb: 41.1,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "3d ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 25.3",
    network: "Direct",
    palette: ["#0E2A1F", "#06120E", "#5BE49B"],
    motif: "city",
  },
  {
    id: "starfall-tactics",
    title: "Starfall Tactics",
    source: "Windows",
    developer: "Vantage Point",
    year: 2024,
    genre: "Tactics",
    sizeGb: 22.4,
    compatibility: "Playable",
    installed: true,
    lastPlayed: "5d ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Home WireGuard · 42 ms",
    palette: ["#231A4F", "#0B0E24", "#9B8CFF"],
    motif: "orbit",
  },
  {
    id: "ember-wake",
    title: "Ember Wake",
    source: "Windows",
    developer: "Cinderworks",
    year: 2022,
    genre: "Survival",
    sizeGb: 47.6,
    compatibility: "Experimental",
    installed: true,
    lastPlayed: "1w ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Direct",
    palette: ["#3A1410", "#140604", "#FF8A4C"],
    motif: "ember",
  },
  {
    id: "frostline",
    title: "Frostline",
    source: "Windows",
    developer: "Northwind",
    year: 2023,
    genre: "Survival",
    sizeGb: 39.2,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "2w ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Home WireGuard · 42 ms",
    palette: ["#123044", "#050D14", "#9BE7FF"],
    motif: "peaks",
  },
  {
    id: "pale-horizon",
    title: "Pale Horizon",
    source: "Windows",
    developer: "Loft Studio",
    year: 2025,
    genre: "Adventure",
    sizeGb: 26.8,
    compatibility: "Playable",
    installed: false,
    lastPlayed: "Never",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Direct",
    palette: ["#3A2E1B", "#120D07", "#FFD166"],
    motif: "waves",
  },
  {
    id: "rift-runner",
    title: "Rift Runner",
    source: "Windows",
    developer: "Splitline",
    year: 2024,
    genre: "Roguelite",
    sizeGb: 12.6,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "4d ago",
    runtime: "Wine 11.2 · Box64 0.4 · DXVK 2.7",
    driver: "Turnip 26.1",
    network: "Office SOCKS5 · 68 ms",
    palette: ["#2B1B3A", "#0D0714", "#FF7AD9"],
    motif: "city",
  },
  {
    id: "orbit-dash",
    title: "Orbit Dash",
    source: "Android",
    developer: "Pocket Comet",
    year: 2023,
    genre: "Arcade",
    sizeGb: 0.3,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "6d ago",
    runtime: "Android · Native",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#102A43", "#06121F", "#4CC2FF"],
    motif: "orbit",
  },
  {
    id: "tiny-kingdoms",
    title: "Tiny Kingdoms",
    source: "Android",
    developer: "Mossy Rock",
    year: 2024,
    genre: "Strategy",
    sizeGb: 0.8,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "2w ago",
    runtime: "Android · Native",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#1B3320", "#07120A", "#A8E6A3"],
    motif: "forest",
  },
  {
    id: "skyward",
    title: "Skyward",
    source: "Android",
    developer: "Featherlight",
    year: 2025,
    genre: "Platformer",
    sizeGb: 1.2,
    compatibility: "Playable",
    installed: true,
    lastPlayed: "1w ago",
    runtime: "Android · Native",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#1C2E4A", "#07101C", "#FFB454"],
    motif: "peaks",
  },
  {
    id: "pixel-rally",
    title: "Pixel Rally",
    source: "Android",
    developer: "Tiny Torque",
    year: 2023,
    genre: "Racing",
    sizeGb: 0.4,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "1w ago",
    runtime: "Android · Native",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#4A1A1A", "#180808", "#FFB454"],
    motif: "city",
  },
  {
    id: "chrono-saga",
    title: "Chrono Saga",
    source: "Emulator",
    developer: "Studio Halcyon",
    year: 1994,
    genre: "JRPG",
    sizeGb: 0.02,
    compatibility: "Verified",
    installed: true,
    lastPlayed: "3d ago",
    runtime: "RetroArch · bsnes",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#241A4A", "#0B0820", "#FFD166"],
    motif: "orbit",
  },
  {
    id: "metal-storm",
    title: "Metal Storm",
    source: "Emulator",
    developer: "Iron Yard",
    year: 1997,
    genre: "Mech Action",
    sizeGb: 0.6,
    compatibility: "Playable",
    installed: true,
    lastPlayed: "1w ago",
    runtime: "DuckStation",
    driver: "System Vulkan 1.3",
    network: "Direct",
    palette: ["#2A2E36", "#0A0C10", "#FF8A4C"],
    motif: "city",
  },
];

export const driverPacks: DriverPack[] = [
  {
    id: "turnip-26-1-container",
    name: "Turnip 26.1",
    variant: "Container",
    role: "Default",
    mesa: "26.1.0",
    vulkan: "1.3",
    size: "18 MB",
    gpuFamilies: "Adreno 730 / 740 / 750 / 830",
    status: "Verified",
    notes:
      "Sample entry. The Android app can download this pack into private staging, but no Wine prefix or mount path exists in 0.2.0.",
    installed: true,
  },
  {
    id: "turnip-25-3-container",
    name: "Turnip 25.3",
    variant: "Container",
    role: "Rollback",
    mesa: "25.3.0",
    vulkan: "1.3",
    size: "17.4 MB",
    gpuFamilies: "Adreno 730 / 740 / 750",
    status: "Verified",
    notes:
      "Sample entry. No rollback mechanism is implemented; staged packs are never applied to a game.",
    installed: true,
  },
  {
    id: "turnip-26-1-native",
    name: "Turnip 26.1",
    variant: "Native",
    role: "Emulators",
    mesa: "26.1.0",
    vulkan: "1.3",
    size: "16.8 MB",
    gpuFamilies: "Adreno 730 / 740 / 750 / 830",
    status: "Verified",
    notes:
      "Sample entry. Packs stay in app-private storage; no emulator import or export handoff exists yet.",
    installed: true,
  },
  {
    id: "turnip-26-2-dev-container",
    name: "Turnip 26.2-dev",
    variant: "Container",
    mesa: "26.2.0-devel",
    vulkan: "1.3",
    size: "19.2 MB",
    gpuFamilies: "Adreno 730 / 740 / 750 / 830",
    status: "Experimental",
    notes:
      "Sample entry. Experimental builds are labelled in the Android catalog but are never auto-installed.",
    installed: false,
  },
  {
    id: "turnip-26-2-dev-native",
    name: "Turnip 26.2-dev",
    variant: "Native",
    mesa: "26.2.0-devel",
    vulkan: "1.3",
    size: "18.1 MB",
    gpuFamilies: "Adreno 730 / 740 / 750 / 830",
    status: "Experimental",
    notes:
      "Sample entry. No emulator can import a staged pack, and nothing is mounted into another process.",
    installed: false,
  },
];

export const downloads: DownloadItem[] = [
  {
    id: "runtime-2026-11",
    name: "Runtime 2026.11",
    detail: "Wine 11.2 · Box64 0.4 · DXVK 2.7 · VKD3D 2.14",
    progress: 0.62,
    size: "4.2 GB / 6.8 GB",
    speed: "48 MB/s",
    eta: "12:40 left",
    state: "Downloading",
  },
  {
    id: "turnip-26-1",
    name: "Turnip 26.1",
    detail: "Container glibc · Adreno 730 / 740 / 750 / 830",
    progress: 1,
    size: "18 MB / 18 MB",
    speed: "Verifying signature",
    eta: "Installing",
    state: "Installing",
  },
  {
    id: "pale-horizon",
    name: "Pale Horizon",
    detail: "Windows game · 26.8 GB · queued behind runtime",
    progress: 0,
    size: "0 GB / 26.8 GB",
    speed: "Queued",
    eta: "Waiting",
    state: "Queued",
  },
];

export const completedDownloads = [
  { name: "Turnip 25.3", detail: "Rollback copy · container glibc", size: "17.4 MB" },
  { name: "Compatibility database", detail: "1,284 titles · signed manifest", size: "2.1 MB" },
  { name: "Shader cache pack", detail: "Ashen Vale · DXVK 2.6", size: "84 MB" },
];

export const runtimeComponents = [
  { name: "Wine", version: "11.2", detail: "x86_64 · patched for Android", size: "1.4 GB" },
  { name: "Box64", version: "0.4", detail: "x86_64 → arm64 translation", size: "18 MB" },
  { name: "DXVK", version: "2.7", detail: "D3D9–D3D11 → Vulkan", size: "24 MB" },
  { name: "VKD3D-Proton", version: "2.14", detail: "D3D12 → Vulkan", size: "16 MB" },
  { name: "Mesa Turnip", version: "26.1.0", detail: "Adreno Vulkan driver", size: "18 MB" },
  { name: "Rootfs", version: "2026.11", detail: "Debian glibc container", size: "12.1 GB" },
];

export const tunnelProfiles: TunnelProfile[] = [
  {
    id: "home-wg",
    name: "Home WireGuard",
    protocol: "WireGuard",
    endpoint: "wg.example.net:51820",
    latencyMs: 42,
    autoConnect: "Windows games",
    active: true,
  },
  {
    id: "office-socks",
    name: "Office SOCKS5",
    protocol: "SOCKS5",
    endpoint: "198.51.100.42:1080",
    latencyMs: 68,
    autoConnect: "None",
    active: false,
  },
  {
    id: "hotel-http",
    name: "Hotel HTTP",
    protocol: "HTTP CONNECT",
    endpoint: "proxy.example.net:8080",
    latencyMs: 121,
    autoConnect: "None",
    active: false,
  },
];

export const relay = {
  running: true,
  protocol: "SOCKS5",
  bind: "0.0.0.0:1080",
  endpoint: "192.168.1.24:1080",
  auth: true,
  username: "astra",
  connections: 3,
  throughput: "12.4 MB/s",
};

export const logs: LogEntry[] = [
  {
    id: "1",
    time: "21:42:08",
    level: "INFO",
    tag: "device",
    message: "AYN Odin 2 authorized over USB · adb 1.0.41",
  },
  {
    id: "2",
    time: "21:42:09",
    level: "INFO",
    tag: "device",
    message: "Adreno 740 · Vulkan 1.3 · KGSL available · compatibility Supported",
  },
  {
    id: "3",
    time: "21:42:11",
    level: "DEBUG",
    tag: "library",
    message: "Reconciled 14 games · 12 installed · 2 remote-only",
  },
  {
    id: "4",
    time: "21:42:14",
    level: "INFO",
    tag: "runtime",
    message: "Runtime 2026.11 manifest verified · signature ok",
  },
  {
    id: "5",
    time: "21:42:20",
    level: "WARN",
    tag: "runtime",
    message: "Download paused at 62% · Wi-Fi only policy",
  },
  {
    id: "6",
    time: "21:42:23",
    level: "INFO",
    tag: "drivers",
    message: "Turnip 26.1 container pack installed · rollback copy kept",
  },
  {
    id: "7",
    time: "21:42:26",
    level: "WARN",
    tag: "drivers",
    message: "Turnip 26.2-dev is experimental · not recommended for daily use",
  },
  {
    id: "8",
    time: "21:42:31",
    level: "INFO",
    tag: "tunnel",
    message: "SOCKS5 relay listening on 0.0.0.0:1080 · auth required",
  },
  {
    id: "9",
    time: "21:42:35",
    level: "INFO",
    tag: "tunnel",
    message: "Home WireGuard profile active · latency 42 ms",
  },
  {
    id: "10",
    time: "21:42:40",
    level: "DEBUG",
    tag: "sync",
    message: "Library snapshot pushed · 14 games · 3 profiles",
  },
  {
    id: "11",
    time: "21:42:44",
    level: "ERROR",
    tag: "sync",
    message: "Cover art cache miss for pale-horizon · using procedural art",
  },
  {
    id: "12",
    time: "21:42:48",
    level: "INFO",
    tag: "session",
    message: "Ashen Vale last session exited cleanly · 58 FPS average",
  },
];

export const storage = {
  usedGb: 148.2,
  totalGb: 256,
  gamesGb: 121.4,
  runtimeGb: 14.2,
  driversGb: 0.1,
  otherGb: 12.5,
};
