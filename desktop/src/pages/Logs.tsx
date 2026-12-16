import { useEffect, useMemo, useState } from "react";
import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  EmptyState,
  Panel,
  SectionTitle,
  Select,
  SettingRow,
  StatusDot,
  Toggle,
} from "../components/Ui";
import { bridge } from "../bridge";
import type { AdbDevice, BridgeLogEntry, DeviceProps } from "../bridge";
import type { PageProps } from "../page-types";

const levels = ["All", "INFO", "WARN", "ERROR", "DEBUG"] as const;
type LevelFilter = (typeof levels)[number];

function redactText(text: string): string {
  return text
    .replace(/[A-Z]:\\Users\\[^\\\s]+/gi, "C:\\Users\\<user>")
    .replace(/\/home\/[^/\s]+/g, "/home/<user>")
    .replace(/\/data\/user\/\d+/g, "/data/user/<id>")
    .replace(/\b(token|key|secret|password)=[^\s&]+/gi, "$1=<redacted>");
}

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Unknown bridge error";
}

function download(name: string, body: string, type: string): void {
  const blob = new Blob([body], { type });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = name;
  anchor.click();
  URL.revokeObjectURL(url);
}

export function Logs({ notify }: PageProps) {
  const [entries, setEntries] = useState<BridgeLogEntry[]>([]);
  const [devices, setDevices] = useState<AdbDevice[]>([]);
  const [serial, setSerial] = useState("");
  const [props, setProps] = useState<DeviceProps | null>(null);
  const [level, setLevel] = useState<LevelFilter>("All");
  const [query, setQuery] = useState("");
  const [tag, setTag] = useState("");
  const [follow, setFollow] = useState(true);
  const [redact, setRedact] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [refreshToken, setRefreshToken] = useState(0);

  const selectedDevice = devices.find((device) => device.serial === serial) ?? null;

  async function refreshDevices(): Promise<void> {
    setLoading(true);
    try {
      const result = await bridge.devices();
      setDevices(result.devices);
      setError(null);
      setSerial((current) => {
        if (current && result.devices.some((device) => device.serial === current)) {
          return current;
        }
        const online = result.devices.find((device) => device.state === "device");
        return online?.serial ?? result.devices[0]?.serial ?? "";
      });
    } catch (bridgeError) {
      setDevices([]);
      setSerial("");
      setError(errorMessage(bridgeError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void refreshDevices();
  }, []);

  useEffect(() => {
    if (!serial) {
      setEntries([]);
      return;
    }
    let cancelled = false;

    async function load(): Promise<void> {
      try {
        const next = await bridge.logcat(serial, 500, tag);
        if (cancelled) return;
        setEntries(next.slice().reverse());
        setError(null);
      } catch (bridgeError) {
        if (!cancelled) setError(errorMessage(bridgeError));
      }
    }

    void load();
    if (!follow) {
      return () => {
        cancelled = true;
      };
    }
    const timer = window.setInterval(() => void load(), 2500);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [serial, tag, follow, refreshToken]);

  useEffect(() => {
    if (!serial) {
      setProps(null);
      return;
    }
    let cancelled = false;
    bridge
      .props(serial)
      .then((result) => {
        if (!cancelled) setProps(result);
      })
      .catch(() => {
        if (!cancelled) setProps(null);
      });
    return () => {
      cancelled = true;
    };
  }, [serial, refreshToken]);

  const filtered = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return entries.filter((entry) => {
      const matchesLevel = level === "All" || entry.level === level;
      const matchesQuery =
        !needle || `${entry.tag} ${entry.message}`.toLowerCase().includes(needle);
      return matchesLevel && matchesQuery;
    });
  }, [entries, level, query]);

  const visible = useMemo(
    () =>
      filtered.map((entry) => ({
        ...entry,
        message: redact ? redactText(entry.message) : entry.message,
      })),
    [filtered, redact],
  );

  const command = `adb${serial ? ` -s ${serial}` : ""} logcat -v threadtime -s ${
    tag || "AstraDeck"
  }:V`;

  function copyCommand(): void {
    navigator.clipboard
      .writeText(command)
      .then(() => notify("Logcat command copied"))
      .catch(() => notify("Clipboard access was blocked; select the command manually"));
  }

  function createDiagnostics(): void {
    const payload = {
      capturedAt: new Date().toISOString(),
      bridge: "http://127.0.0.1:19444",
      device: props?.summary ?? null,
      serial: serial || null,
      lines: visible.slice(0, 500),
    };
    download("astradeck-diagnostics.json", JSON.stringify(payload, null, 2), "application/json");
    notify(`Diagnostics saved · ${Math.min(visible.length, 500)} log lines`);
  }

  return (
    <div className="page">
      <div className="toolbar">
        <div className="search">
          <Icon name="search" size={16} />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Filter by tag or message"
            aria-label="Search logs"
          />
        </div>
        <input
          className="text-input toolbar-tag"
          value={tag}
          onChange={(event) => setTag(event.target.value.trim())}
          placeholder="Tag (optional)"
          aria-label="Logcat tag filter"
          spellCheck={false}
        />
        {devices.length > 0 && (
          <Select
            value={serial}
            onChange={setSerial}
            options={devices.map((device) => ({
              value: device.serial,
              label: `${device.model ?? device.serial} · ${device.state}`,
            }))}
            ariaLabel="Logcat source device"
          />
        )}
        <div className="segmented" role="group" aria-label="Filter by log level">
          {levels.map((option) => (
            <button
              key={option}
              type="button"
              className={option === level ? "is-active" : ""}
              onClick={() => setLevel(option)}
            >
              {option}
            </button>
          ))}
        </div>
        <div className="toolbar-spacer" />
        <div className="live-pill">
          <StatusDot tone={error ? "danger" : follow && serial ? "success" : "neutral"} />
          {error ? "Bridge error" : follow ? (serial ? "Live tail" : "No device") : "Paused"}
        </div>
        <Toggle checked={follow} onChange={setFollow} label="Live log tail" />
        <Button
          icon="download"
          disabled={visible.length === 0}
          onClick={() => {
            download(
              `astradeck-logcat-${Date.now()}.log`,
              visible
                .map((entry) => `${entry.time} ${entry.level} ${entry.tag}: ${entry.message}`)
                .join("\n"),
              "text/plain",
            );
            notify(`Exported ${visible.length} log lines`);
          }}
        >
          Export
        </Button>
      </div>

      <div className="split-grid">
        <Panel padded={false} className="console-panel">
          <div className="console-head">
            <div className="console-title">
              <Icon name="logs" size={15} />
              <span>{serial ? `logcat · ${serial}` : "logcat"}</span>
              <Badge tone="neutral">{visible.length} lines</Badge>
            </div>
            <div className="row-gap">
              <Button
                size="sm"
                variant="ghost"
                icon="refresh"
                disabled={!serial || loading}
                onClick={() => setRefreshToken((token) => token + 1)}
              >
                Refresh
              </Button>
              <Button
                size="sm"
                variant="ghost"
                icon="trash"
                disabled={entries.length === 0}
                onClick={() => {
                  setEntries([]);
                  notify("Local log buffer cleared; the device buffer is untouched");
                }}
              >
                Clear
              </Button>
            </div>
          </div>
          {error && (
            <div className="inline-note inline-note-warning">
              <Icon name="warning" size={15} />
              <span>{error}</span>
            </div>
          )}
          {visible.length === 0 ? (
            <EmptyState
              icon="logs"
              title={serial ? "No log lines" : "No device attached"}
              description={
                serial
                  ? "The device buffer is empty or no line matches the current filter."
                  : "Start the ADB bridge, connect a handheld with USB debugging enabled, then refresh."
              }
              action={
                <Button icon="refresh" onClick={() => void refreshDevices()}>
                  Find devices
                </Button>
              }
            />
          ) : (
            <div className="log-console" role="log" aria-live={follow ? "polite" : "off"}>
              {visible.map((entry) => (
                <div className="log-row" key={entry.id}>
                  <span className="log-time">{entry.time || "—"}</span>
                  <span className={`log-level ${entry.level}`}>{entry.level}</span>
                  <span className="log-tag">{entry.tag}</span>
                  <span className="log-msg">{entry.message}</span>
                </div>
              ))}
            </div>
          )}
        </Panel>

        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Diagnostics"
              title="Bug report bundle"
              description="Exports the device summary and the last 500 visible log lines as JSON."
            />
            <ul className="bundle-list">
              <li>
                <Icon name="check" size={14} /> Device snapshot ·{" "}
                {props?.summary.model ?? (serial || "not connected")}
              </li>
              <li>
                <Icon name="check" size={14} /> Android version and ABI
              </li>
              <li>
                <Icon name="check" size={14} /> Last 500 visible log lines
              </li>
              <li>
                <Icon name="check" size={14} /> Redaction applied before export
              </li>
            </ul>
            <SettingRow
              title="Redact personal data"
              summary="Usernames, data paths, tokens, and password-like values."
              control={<Toggle checked={redact} onChange={setRedact} label="Redact personal data" />}
            />
            <Button
              className="btn-block"
              variant="primary"
              icon="bug"
              disabled={visible.length === 0 && !props}
              onClick={createDiagnostics}
            >
              Save diagnostics JSON
            </Button>
          </Panel>

          <Panel>
            <SectionTitle kicker="Console" title="ADB logcat" />
            <pre className="code-block code-block-sm">{command}</pre>
            <div className="row-gap">
              <Button size="sm" icon="copy" onClick={copyCommand}>
                Copy command
              </Button>
              <Button
                size="sm"
                variant="ghost"
                icon="refresh"
                disabled={!serial}
                onClick={() => setRefreshToken((token) => token + 1)}
              >
                Pull again
              </Button>
            </div>
          </Panel>

          <Panel>
            <SectionTitle kicker="Snapshot" title="Device state" />
            {props ? (
              <dl className="meta-list">
                <div className="meta-row">
                  <dt>Model</dt>
                  <dd>
                    {props.summary.manufacturer ?? "Unknown"} {props.summary.model ?? ""}
                  </dd>
                </div>
                <div className="meta-row">
                  <dt>SoC</dt>
                  <dd>{props.summary.soc ?? "Unknown"}</dd>
                </div>
                <div className="meta-row">
                  <dt>Android</dt>
                  <dd>
                    {props.summary.androidRelease ?? "?"} · API {props.summary.sdkInt ?? "?"}
                  </dd>
                </div>
                <div className="meta-row">
                  <dt>ABI</dt>
                  <dd>{props.summary.abi ?? "Unknown"}</dd>
                </div>
                <div className="meta-row">
                  <dt>Connection</dt>
                  <dd>{selectedDevice?.details ?? serial ?? "USB / wireless ADB"}</dd>
                </div>
              </dl>
            ) : (
              <div className="inline-note">
                <Icon name="info" size={15} />
                <span>
                  {serial
                    ? "Reading device properties…"
                    : "Connect a device to load its snapshot."}
                </span>
              </div>
            )}
          </Panel>
        </div>
      </div>
    </div>
  );
}
