import { GameArt } from "../components/Art";
import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  EmptyState,
  Panel,
  Progress,
  PrototypeNotice,
  SectionTitle,
  Stat,
  StatusDot,
} from "../components/Ui";
import { games } from "../data";
import type { PageProps } from "../page-types";

const milestones = [
  {
    label: "Signed 0.2.0 build",
    detail: "versionCode 2 · min SDK 31 · target SDK 36",
    done: true,
  },
  {
    label: "Android library and launching",
    detail: "Real PackageManager scan and Android intents",
    done: true,
  },
  {
    label: "Downloads and staging",
    detail: "Emulator APKs, Turnip packs, Hangover payloads",
    done: true,
  },
  {
    label: "Desktop ADB bridge",
    detail: "Install, launch, push, logcat · Settings and Logs",
    done: true,
  },
  {
    label: "Windows runtime",
    detail: "Not built: no PRoot, Wine, Box64/FEX, or display server",
    done: false,
  },
  {
    label: "Packet routing",
    detail: "Not built: no VpnService, WireGuard, or SOCKS client",
    done: false,
  },
];

export function Dashboard({ onNavigate }: PageProps) {
  const doneSteps = milestones.filter((step) => step.done).length;
  const sampleGames = games.filter((game) => game.source !== "Windows").slice(0, 4);

  return (
    <div className="page">
      <PrototypeNotice>
        This overview summarizes the 0.2.0 build; it does not read a device. Runtime
        execution, driver import, and packet routing are not implemented. Device state
        lives in Settings and real logcat lives in Logs.
      </PrototypeNotice>

      <Panel className="hero">
        <div className="hero-copy">
          <span className="kicker">AstraDeck 0.2.0</span>
          <h2>Real integrations, staged runtime</h2>
          <p className="hero-sub">
            The Android app scans and launches installed packages, queues verified
            downloads, and stores network profiles. The desktop companion can drive adb
            through a loopback bridge.
          </p>
          <div className="hero-chips">
            <Badge tone="success">
              <StatusDot tone="success" /> Desktop bundle builds
            </Badge>
            <Badge tone="neutral">Tauri window unverified</Badge>
            <Badge tone="warning">No device linked</Badge>
          </div>
          <div className="hero-actions">
            <Button variant="primary" icon="usb" onClick={() => onNavigate("settings")}>
              Open Settings
            </Button>
            <Button icon="logs" onClick={() => onNavigate("logs")}>
              Read logcat
            </Button>
            <Button icon="library" onClick={() => onNavigate("library")}>
              Preview library
            </Button>
          </div>
        </div>

        <div className="hero-stats">
          <Stat
            label="ADB bridge"
            value="Loopback"
            hint="127.0.0.1:19444 · fixed routes"
            icon="usb"
          />
          <Stat
            label="Devices"
            value="—"
            hint="Health check lives in Settings"
            icon="device"
          />
          <Stat
            label="Runtime"
            value="Absent"
            hint="Staging only · no execution"
            icon="runtime"
            tone="warning"
          />
          <Stat
            label="Routing"
            value="Absent"
            hint="Profiles only · no tunnel"
            icon="network"
            tone="warning"
          />
        </div>
      </Panel>

      <div className="dashboard-grid">
        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Release status"
              title="What works in 0.2.0"
              description="These are the shipped pieces, not a setup checklist that was completed on a device."
              action={
                <Badge tone="accent">
                  {doneSteps} / {milestones.length}
                </Badge>
              }
            />
            <Progress value={doneSteps / milestones.length} />
            <ul className="checklist">
              {milestones.map((step) => (
                <li key={step.label} className={step.done ? "is-done" : "is-active"}>
                  <span className="check-dot">
                    <Icon name={step.done ? "check" : "warning"} size={12} />
                  </span>
                  <div className="check-copy">
                    <div className="check-title">{step.label}</div>
                    <div className="check-detail">{step.detail}</div>
                  </div>
                  {!step.done && <Badge tone="warning">Not built</Badge>}
                </li>
              ))}
            </ul>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Layout preview"
              title="Sample library art"
              description="Fictional entries exercise the shelf layout. The real library is a PackageManager scan inside the Android app."
              action={<Badge tone="warning">Sample data</Badge>}
            />
            <div className="shelf">
              {sampleGames.map((game) => (
                <button
                  key={game.id}
                  type="button"
                  className="shelf-card"
                  onClick={() => onNavigate("library")}
                >
                  <GameArt game={game} />
                  <span className="shelf-title">{game.title}</span>
                  <span className="shelf-meta">{game.source} · sample</span>
                </button>
              ))}
            </div>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Activity"
              title="Device events"
              action={<Badge tone="neutral">Not connected</Badge>}
            />
            <EmptyState
              icon="logs"
              title="No device activity"
              description="Live logcat is available from Logs once an Android device is attached and authorized. This overview does not poll it."
              action={
                <Button size="sm" onClick={() => onNavigate("logs")}>
                  Open Logs
                </Button>
              }
            />
          </Panel>
        </div>

        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Transfers"
              title="Desktop downloads"
              action={<Badge tone="warning">Not implemented</Badge>}
            />
            <EmptyState
              icon="download"
              title="No transfer engine here"
              description="The Android app owns the real download queue with HTTP Range resume and SHA-256 verification. The companion cannot start or monitor those transfers yet."
              action={
                <Button size="sm" icon="download" onClick={() => onNavigate("downloads")}>
                  Open Downloads
                </Button>
              }
            />
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Network"
              title="Tunnel"
              action={
                <Badge tone="warning">
                  <StatusDot tone="warning" /> Not installed
                </Badge>
              }
            />
            <div className="tunnel-line">
              <span className="icon-tile icon-tile-accent">
                <Icon name="shield" size={18} />
              </span>
              <div className="tunnel-copy">
                <strong>No routing engine</strong>
                <span>No VpnService, WireGuard handshake, or SOCKS client</span>
              </div>
            </div>
            <div className="meta-list">
              <div className="meta-row">
                <span>Active profile</span>
                <span>None</span>
              </div>
              <div className="meta-row">
                <span>Kill switch</span>
                <span>Preference only</span>
              </div>
              <div className="meta-row">
                <span>Reachability probes</span>
                <span>Android app only</span>
              </div>
            </div>
            <Button className="btn-block" icon="network" onClick={() => onNavigate("network")}>
              View sample profiles
            </Button>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Storage"
              title="Device capacity"
              action={<Badge tone="neutral">No live reading</Badge>}
            />
            <EmptyState
              icon="storage"
              title="Not queried here"
              description="Settings can load real device properties from the bridge. This dashboard does not request storage or battery readings yet."
              action={
                <Button size="sm" icon="settings" onClick={() => onNavigate("settings")}>
                  Use Settings
                </Button>
              }
            />
          </Panel>
        </div>
      </div>
    </div>
  );
}
