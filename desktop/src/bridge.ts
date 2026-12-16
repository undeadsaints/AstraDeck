/**
 * Typed client for the loopback ADB bridge in desktop/bridge/server.mjs.
 * Start the bridge separately with `node bridge/server.mjs`; the desktop UI
 * reports a clear error when it is not running.
 */

const BASE_URL = "http://127.0.0.1:19444";

export interface BridgeHealth {
  ok: boolean;
  bridgeVersion: string;
  adbPath: string;
  adbVersion: string | null;
  devices: number;
  online: number;
  timestamp: string;
}

export interface AdbDevice {
  serial: string;
  state: string;
  model: string | null;
  product: string | null;
  device: string | null;
  transportId: string | null;
  details: string | null;
}

export interface DeviceProps {
  serial: string;
  props: Record<string, string>;
  summary: {
    manufacturer: string | null;
    model: string | null;
    soc: string | null;
    socManufacturer: string | null;
    androidRelease: string | null;
    sdkInt: number | null;
    abi: string | null;
  };
}

export interface PackageEntry {
  packageName: string;
  apkPath: string | null;
}

export interface PackageList {
  serial: string;
  packages: PackageEntry[];
  count: number;
}

export type BridgeLogLevel = "INFO" | "WARN" | "ERROR" | "DEBUG";

export interface BridgeLogEntry {
  id: string;
  time: string;
  level: BridgeLogLevel;
  tag: string;
  message: string;
}

export interface CommandResult {
  serial: string;
  output: string;
  [key: string]: unknown;
}

async function request<T>(
  route: string,
  init: RequestInit = {},
  timeoutMs = 15_000,
): Promise<T> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(`${BASE_URL}${route}`, {
      ...init,
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        ...(init.headers ?? {}),
      },
    });
    const text = await response.text();
    let payload: unknown = {};
    if (text.trim()) {
      try {
        payload = JSON.parse(text);
      } catch {
        payload = { error: text.slice(0, 400) };
      }
    }
    if (!response.ok) {
      const message =
        typeof payload === "object" &&
        payload !== null &&
        "error" in payload &&
        typeof payload.error === "string"
          ? payload.error
          : `Bridge returned HTTP ${response.status}`;
      throw new Error(message);
    }
    return payload as T;
  } catch (error) {
    if (error instanceof DOMException && error.name === "AbortError") {
      throw new Error("The ADB bridge did not respond in time");
    }
    if (error instanceof TypeError) {
      throw new Error(
        "ADB bridge is offline. Run `node bridge/server.mjs` in the desktop folder.",
      );
    }
    throw error;
  } finally {
    window.clearTimeout(timer);
  }
}

function deviceRoute(serial: string, action: string): string {
  return `/devices/${encodeURIComponent(serial)}/${action}`;
}

export const bridge = {
  health: () => request<BridgeHealth>("/health", {}, 10_000),

  devices: async () => {
    const result = await request<{ devices: AdbDevice[]; online: number }>("/devices");
    return result;
  },

  props: (serial: string) => request<DeviceProps>(deviceRoute(serial, "props"), {}, 20_000),

  packages: (serial: string) =>
    request<PackageList>(deviceRoute(serial, "packages"), {}, 30_000),

  install: (serial: string, apkPath: string) =>
    request<CommandResult>(
      deviceRoute(serial, "install"),
      { method: "POST", body: JSON.stringify({ apkPath }) },
      240_000,
    ),

  launch: (serial: string, packageName: string) =>
    request<CommandResult>(
      deviceRoute(serial, "launch"),
      { method: "POST", body: JSON.stringify({ packageName }) },
      30_000,
    ),

  uninstall: (serial: string, packageName: string) =>
    request<CommandResult>(
      deviceRoute(serial, "uninstall"),
      { method: "POST", body: JSON.stringify({ packageName }) },
      120_000,
    ),

  push: (serial: string, localPath: string, remotePath: string) =>
    request<CommandResult>(
      deviceRoute(serial, "push"),
      { method: "POST", body: JSON.stringify({ localPath, remotePath }) },
      600_000,
    ),

  logcat: async (serial: string, lines = 250, tag = "") => {
    const params = new URLSearchParams({ lines: String(lines) });
    if (tag) params.set("tag", tag);
    const result = await request<{ serial: string; entries: BridgeLogEntry[] }>(
      `${deviceRoute(serial, "logcat")}?${params.toString()}`,
      {},
      30_000,
    );
    return result.entries;
  },
};
