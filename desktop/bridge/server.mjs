#!/usr/bin/env node
/**
 * AstraDeck local ADB bridge.
 *
 * A loopback-only helper for the desktop companion. It never listens on a
 * public interface and never exposes an arbitrary shell endpoint: every route
 * maps to a fixed adb command with validated arguments. Android itself still
 * owns installation, uninstallation, and runtime permission prompts.
 *
 * Usage:
 *   node bridge/server.mjs
 *   ADB_PATH="C:\...\platform-tools\adb.exe" node bridge/server.mjs
 */

import { createServer } from "node:http";
import { spawn } from "node:child_process";
import { existsSync } from "node:fs";
import path from "node:path";
import process from "node:process";

const BRIDGE_VERSION = "0.2.0";
const HOST = "127.0.0.1";
const PORT = Number.parseInt(process.env.ASTRADECK_BRIDGE_PORT ?? "19444", 10);
const MAX_BODY_BYTES = 1_048_576;
const ALLOWED_ORIGINS = new Set([
  "http://localhost:1420",
  "http://127.0.0.1:1420",
  "tauri://localhost",
  "https://tauri.localhost",
]);

const isWindows = process.platform === "win32";
const adbName = isWindows ? "adb.exe" : "adb";

function adbCandidates() {
  const candidates = [];
  if (process.env.ADB_PATH) candidates.push(process.env.ADB_PATH);
  for (const root of [process.env.ANDROID_SDK_ROOT, process.env.ANDROID_HOME]) {
    if (root) candidates.push(path.join(root, "platform-tools", adbName));
  }
  if (process.env.LOCALAPPDATA) {
    candidates.push(
      path.join(process.env.LOCALAPPDATA, "Programs", "android-sdk", "platform-tools", adbName),
      path.join(process.env.LOCALAPPDATA, "Android", "Sdk", "platform-tools", adbName),
    );
  }
  candidates.push(adbName);
  return candidates;
}

const adbPath = adbCandidates().find((candidate) => {
  if (candidate === adbName) return true;
  return existsSync(candidate);
}) ?? adbName;

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function runAdb(args, timeoutMs = 45_000) {
  return new Promise((resolve, reject) => {
    const child = spawn(adbPath, args, {
      windowsHide: true,
      stdio: ["ignore", "pipe", "pipe"],
    });
    let stdout = "";
    let stderr = "";
    let settled = false;

    const timer = setTimeout(() => {
      if (settled) return;
      settled = true;
      child.kill();
      reject(new HttpError(504, `adb ${args[0] ?? ""} timed out after ${timeoutMs} ms`));
    }, timeoutMs);

    child.stdout.setEncoding("utf8");
    child.stderr.setEncoding("utf8");
    child.stdout.on("data", (chunk) => {
      stdout += chunk;
      if (stdout.length > 8_000_000) {
        settled = true;
        clearTimeout(timer);
        child.kill();
        reject(new HttpError(500, "adb output exceeded the 8 MB limit"));
      }
    });
    child.stderr.on("data", (chunk) => {
      stderr += chunk;
    });
    child.on("error", (error) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      reject(
        new HttpError(
          503,
          `Could not start adb at ${adbPath}. Set ADB_PATH or install Android platform-tools. (${error.message})`,
        ),
      );
    });
    child.on("close", (code) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      resolve({ code: code ?? -1, stdout, stderr });
    });
  });
}

function requireDevice(serial) {
  if (!serial || !/^[A-Za-z0-9._:\-]+$/.test(serial)) {
    throw new HttpError(400, "Invalid device serial");
  }
  return serial;
}

function requirePackage(packageName) {
  if (!packageName || !/^[A-Za-z0-9._]+$/.test(packageName)) {
    throw new HttpError(400, "Invalid package name");
  }
  return packageName;
}

function requireLocalFile(filePath, extension) {
  if (typeof filePath !== "string" || filePath.trim() === "") {
    throw new HttpError(400, "A local file path is required");
  }
  const resolved = path.resolve(filePath);
  if (!existsSync(resolved)) {
    throw new HttpError(400, `Local file not found: ${resolved}`);
  }
  if (extension && !resolved.toLowerCase().endsWith(extension)) {
    throw new HttpError(400, `Expected a ${extension} file`);
  }
  return resolved;
}

function requireRemotePath(remotePath) {
  const normalized = String(remotePath ?? "").replaceAll("\\", "/");
  if (!/^\/(sdcard|storage|data\/local\/tmp)\//.test(normalized) || normalized.includes("..")) {
    throw new HttpError(
      400,
      "Remote path must be under /sdcard, /storage, or /data/local/tmp",
    );
  }
  return normalized;
}

async function adbOk(args, timeoutMs) {
  const result = await runAdb(args, timeoutMs);
  if (result.code !== 0) {
    const detail = (result.stderr || result.stdout).trim().slice(0, 600);
    throw new HttpError(502, detail || `adb exited with code ${result.code}`);
  }
  return result;
}

function parseDevices(stdout) {
  return stdout
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line && !line.startsWith("List of devices"))
    .map((line) => {
      const match = /^(\S+)\s+(\S+)(?:\s+(.*))?$/.exec(line);
      if (!match) return null;
      const [, serial, state, rest = ""] = match;
      const details = Object.fromEntries(
        rest
          .split(/\s+/)
          .filter((token) => token.includes(":"))
          .map((token) => {
            const index = token.indexOf(":");
            return [token.slice(0, index), token.slice(index + 1)];
          }),
      );
      return {
        serial,
        state,
        model: details.model ?? null,
        product: details.product ?? null,
        device: details.device ?? null,
        transportId: details.transport_id ?? null,
        details: rest || null,
      };
    })
    .filter(Boolean);
}

function parseProps(stdout) {
  const props = {};
  for (const line of stdout.split(/\r?\n/)) {
    const match = /^\[([^\]]+)\]:\s*\[(.*)\]$/.exec(line);
    if (match) props[match[1]] = match[2];
  }
  return props;
}

function parsePackages(stdout) {
  return stdout
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line.startsWith("package:"))
    .map((line) => {
      const body = line.slice("package:".length);
      const equals = body.lastIndexOf("=");
      if (equals === -1) return { packageName: body, apkPath: null };
      return {
        apkPath: body.slice(0, equals),
        packageName: body.slice(equals + 1),
      };
    });
}

function parseLogcat(stdout) {
  const levelMap = {
    V: "DEBUG",
    D: "DEBUG",
    I: "INFO",
    W: "WARN",
    E: "ERROR",
    F: "ERROR",
  };
  return stdout
    .split(/\r?\n/)
    .filter(Boolean)
    .map((line, index) => {
      const match =
        /^(\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+)\s+\d+\s+\d+\s+([VDIWEF])\s+(.+?)\s*:\s(.*)$/.exec(
          line,
        );
      if (!match) {
        return {
          id: `raw-${index}-${line.slice(0, 24)}`,
          time: "",
          level: "INFO",
          tag: "logcat",
          message: line,
        };
      }
      return {
        id: `log-${index}-${match[1]}-${match[3]}`,
        time: match[1].slice(6),
        level: levelMap[match[2]] ?? "INFO",
        tag: match[3].trim(),
        message: match[4],
      };
    });
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.setEncoding("utf8");
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > MAX_BODY_BYTES) {
        reject(new HttpError(413, "Request body is too large"));
        req.destroy();
      }
    });
    req.on("end", () => {
      if (!raw.trim()) return resolve({});
      try {
        const parsed = JSON.parse(raw);
        if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
          throw new Error("not an object");
        }
        resolve(parsed);
      } catch {
        reject(new HttpError(400, "Request body must be a JSON object"));
      }
    });
    req.on("error", reject);
  });
}

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload, null, 2);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
  });
  res.end(body);
}

function applyCors(req, res) {
  const origin = req.headers.origin;
  if (!origin) return true;
  if (!ALLOWED_ORIGINS.has(origin)) {
    res.writeHead(403, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ error: "Origin is not allowed by the AstraDeck bridge" }));
    return false;
  }
  res.setHeader("Access-Control-Allow-Origin", origin);
  res.setHeader("Vary", "Origin");
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
  res.setHeader("Access-Control-Max-Age", "600");
  return true;
}

async function route(req, res) {
  if (!applyCors(req, res)) return;
  if (req.method === "OPTIONS") {
    res.writeHead(204);
    res.end();
    return;
  }

  const url = new URL(req.url ?? "/", `http://${HOST}:${PORT}`);
  const parts = url.pathname.split("/").filter(Boolean).map(decodeURIComponent);
  const method = req.method ?? "GET";

  if (method === "GET" && (parts.length === 0 || parts[0] === "health")) {
    const version = await runAdb(["version"], 10_000);
    const devicesResult = await runAdb(["devices", "-l"], 10_000);
    const devices = devicesResult.code === 0 ? parseDevices(devicesResult.stdout) : [];
    sendJson(res, 200, {
      ok: version.code === 0,
      bridgeVersion: BRIDGE_VERSION,
      adbPath,
      adbVersion: (version.stdout || version.stderr).split(/\r?\n/)[0] ?? null,
      devices: devices.length,
      online: devices.filter((device) => device.state === "device").length,
      timestamp: new Date().toISOString(),
    });
    return;
  }

  if (method === "GET" && parts[0] === "devices" && parts.length === 1) {
    const result = await adbOk(["devices", "-l"], 15_000);
    const devices = parseDevices(result.stdout);
    sendJson(res, 200, { devices, online: devices.filter((d) => d.state === "device").length });
    return;
  }

  if (parts[0] !== "devices" || parts.length < 3) {
    throw new HttpError(404, "Unknown bridge route");
  }

  const serial = requireDevice(parts[1]);
  const action = parts[2];

  if (method === "GET" && action === "props" && parts.length === 3) {
    const result = await adbOk(["-s", serial, "shell", "getprop"], 20_000);
    const props = parseProps(result.stdout);
    sendJson(res, 200, {
      serial,
      props,
      summary: {
        manufacturer: props["ro.product.manufacturer"] ?? null,
        model: props["ro.product.model"] ?? null,
        soc: props["ro.soc.model"] ?? null,
        socManufacturer: props["ro.soc.manufacturer"] ?? null,
        androidRelease: props["ro.build.version.release"] ?? null,
        sdkInt: Number.parseInt(props["ro.build.version.sdk"] ?? "", 10) || null,
        abi: props["ro.product.cpu.abi"] ?? null,
      },
    });
    return;
  }

  if (method === "GET" && action === "packages" && parts.length === 3) {
    const result = await adbOk(
      ["-s", serial, "shell", "pm", "list", "packages", "-3", "-f"],
      30_000,
    );
    const packages = parsePackages(result.stdout);
    sendJson(res, 200, { serial, packages, count: packages.length });
    return;
  }

  if (method === "POST" && action === "install" && parts.length === 3) {
    const body = await readJsonBody(req);
    const apk = requireLocalFile(body.apkPath, ".apk");
    const result = await adbOk(["-s", serial, "install", "-r", "-g", apk], 240_000);
    const output = `${result.stdout}\n${result.stderr}`.trim();
    if (!/Success/i.test(output)) {
      throw new HttpError(502, output || "adb install did not report Success");
    }
    sendJson(res, 200, { serial, apk, output });
    return;
  }

  if (method === "POST" && action === "launch" && parts.length === 3) {
    const body = await readJsonBody(req);
    const packageName = requirePackage(body.packageName);
    const result = await adbOk(
      [
        "-s",
        serial,
        "shell",
        "monkey",
        "-p",
        packageName,
        "-c",
        "android.intent.category.LAUNCHER",
        "1",
      ],
      30_000,
    );
    sendJson(res, 200, { serial, packageName, output: (result.stdout || result.stderr).trim() });
    return;
  }

  if (method === "POST" && action === "uninstall" && parts.length === 3) {
    const body = await readJsonBody(req);
    const packageName = requirePackage(body.packageName);
    const result = await adbOk(["-s", serial, "uninstall", packageName], 120_000);
    const output = `${result.stdout}\n${result.stderr}`.trim();
    sendJson(res, 200, { serial, packageName, output, success: /Success/i.test(output) });
    return;
  }

  if (method === "POST" && action === "push" && parts.length === 3) {
    const body = await readJsonBody(req);
    const localPath = requireLocalFile(body.localPath);
    const remotePath = requireRemotePath(body.remotePath);
    const result = await adbOk(
      ["-s", serial, "push", localPath, remotePath],
      600_000,
    );
    sendJson(res, 200, {
      serial,
      localPath,
      remotePath,
      output: (result.stdout || result.stderr).trim(),
    });
    return;
  }

  if (method === "GET" && action === "logcat" && parts.length === 3) {
    const lines = Math.min(
      Math.max(Number.parseInt(url.searchParams.get("lines") ?? "250", 10) || 250, 1),
      4000,
    );
    const tag = url.searchParams.get("tag")?.trim() ?? "";
    if (tag && !/^[A-Za-z0-9_.\-]+$/.test(tag)) {
      throw new HttpError(400, "Invalid logcat tag");
    }
    const args = ["-s", serial, "logcat", "-d", "-v", "threadtime", "-t", String(lines)];
    if (tag) args.push("-s", `${tag}:V`);
    const result = await adbOk(args, 30_000);
    sendJson(res, 200, { serial, entries: parseLogcat(result.stdout) });
    return;
  }

  throw new HttpError(404, "Unknown device action");
}

const server = createServer((req, res) => {
  route(req, res).catch((error) => {
    const status = error instanceof HttpError ? error.status : 500;
    sendJson(res, status, {
      error: error instanceof Error ? error.message : "Bridge request failed",
    });
  });
});

server.listen(PORT, HOST, () => {
  console.log(`AstraDeck ADB bridge ${BRIDGE_VERSION}`);
  console.log(`Listening on http://${HOST}:${PORT} (loopback only)`);
  console.log(`adb: ${adbPath}`);
});

for (const signal of ["SIGINT", "SIGTERM"]) {
  process.on(signal, () => {
    server.close(() => process.exit(0));
  });
}
