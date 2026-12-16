import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  EmptyState,
  Panel,
  PrototypeNotice,
  SectionTitle,
  Stat,
  StatusDot,
} from "../components/Ui";
import type { PageProps } from "../page-types";

const missingComponents = [
  { name: "PRoot rootfs", blocker: "No extraction or container exists" },
  { name: "Wine", blocker: "No Windows PE loader" },
  { name: "Box64 / FEX", blocker: "No x86_64 translation" },
  { name: "DXVK / VKD3D", blocker: "No Direct3D to Vulkan layer" },
  { name: "Display server", blocker: "No X11 or Surface presentation" },
  { name: "Audio bridge", blocker: "No PulseAudio or AudioTrack path" },
];

export function Runtime({ onNavigate }: PageProps) {
  return (
    <div className="page">
      <PrototypeNotice>
        Earlier prototypes showed an installed Wine 11.2 / Box64 stack. That was
        fictional. 0.2.0 can download and SHA-256 verify a Hangover ARM64 tarball into
        private storage on Android; nothing extracts or executes it.
      </PrototypeNotice>

      <Panel className="runtime-hero">
        <div className="runtime-copy">
          <span className="kicker">Windows runtime</span>
          <h2>Not installed</h2>
          <p>
            No PRoot rootfs, Wine loader, Box64/FEX translation, DXVK/VKD3D layer,
            display server, or audio bridge exists in this build. Windows games cannot
            appear in the library or launch.
          </p>
          <div className="badge-row">
            <Badge tone="warning">
              <StatusDot tone="warning" /> Execution unavailable
            </Badge>
            <Badge tone="neutral">Staging only</Badge>
            <Badge tone="neutral">No installed size</Badge>
          </div>
          <div className="hero-actions">
            <Button
              variant="primary"
              icon="download"
              onClick={() => onNavigate("downloads")}
            >
              Open Downloads
            </Button>
            <Button
              icon="folder"
              disabled
              title="No runtime folder exists on the desktop"
            >
              Open folder
            </Button>
            <Button
              icon="shield"
              disabled
              title="There is no installed runtime to verify"
            >
              Verify install
            </Button>
          </div>
        </div>
        <div className="runtime-side">
          <div className="version-block is-muted">
            <span className="version-label">Installed engine</span>
            <strong>None</strong>
            <span>PRoot + Wine not built</span>
          </div>
          <div className="version-block is-muted">
            <span className="version-label">Staged payload</span>
            <strong>None here</strong>
            <span>Hangover tarballs stay on Android</span>
          </div>
        </div>
      </Panel>

      <div className="stat-row">
        <Stat
          label="Runtime engine"
          value="Absent"
          hint="No PRoot, Wine, or Box64"
          icon="runtime"
          tone="warning"
        />
        <Stat
          label="Payload staging"
          value="Android"
          hint="Hangover ARM64 tarball"
          icon="download"
        />
        <Stat
          label="Verification"
          value="SHA-256"
          hint="When upstream publishes a digest"
          icon="shield"
        />
        <Stat
          label="Windows games"
          value="None"
          hint="No translation or launch path"
          icon="gamepad"
          tone="warning"
        />
      </div>

      <div className="split-grid">
        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Execution"
              title="Windows games cannot launch"
              action={<Badge tone="warning">Blocked</Badge>}
            />
            <EmptyState
              icon="runtime"
              title="No runtime engine"
              description="The library scanner only emits installed Android packages and emulators. GameSource.WINDOWS exists in the model, but no Windows entry is ever generated without an execution engine."
            />
            <div className="note-inline inline-note-warning">
              <Icon name="warning" size={15} />
              <span>
                A staged Hangover tarball is not a launcher. Downloading it does not
                install Wine, create a prefix, or make a Windows executable runnable.
              </span>
            </div>
          </Panel>

          <Panel padded={false}>
            <div className="panel-pad">
              <SectionTitle
                kicker="Required pieces"
                title="What is still missing"
                description="Each layer below needs its own implementation and device testing."
                action={<Badge tone="warning">6 blockers</Badge>}
              />
            </div>
            <table className="table">
              <thead>
                <tr>
                  <th>Component</th>
                  <th>Blocker</th>
                  <th>State</th>
                </tr>
              </thead>
              <tbody>
                {missingComponents.map((component) => (
                  <tr key={component.name}>
                    <td>
                      <div className="cell-title">
                        <span className="cell-icon">
                          <Icon name="runtime" size={14} />
                        </span>
                        {component.name}
                      </div>
                    </td>
                    <td className="muted">{component.blocker}</td>
                    <td>
                      <Badge tone="warning">Not built</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Panel>
        </div>

        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Staging"
              title="What the Android app does"
              action={<Badge tone="neutral">Verify only</Badge>}
            />
            <dl className="meta-list">
              <div className="meta-row">
                <dt>Source</dt>
                <dd className="mono-sm">AndreRH/hangover latest release</dd>
              </div>
              <div className="meta-row">
                <dt>Asset</dt>
                <dd>Debian 12 ARM64 tarball</dd>
              </div>
              <div className="meta-row">
                <dt>Destination</dt>
                <dd className="mono-sm">app-private files/downloads</dd>
              </div>
              <div className="meta-row">
                <dt>Verification</dt>
                <dd>SHA-256 when a digest is published</dd>
              </div>
              <div className="meta-row">
                <dt>Execution</dt>
                <dd>None</dd>
              </div>
            </dl>
            <Button
              className="btn-block"
              icon="download"
              onClick={() => onNavigate("downloads")}
            >
              Open Downloads
            </Button>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Updates"
              title="Release channel"
              action={<Badge tone="neutral">No updater</Badge>}
            />
            <p className="muted">
              No runtime update check, automatic install, rollback slot, or signed
              manifest verification runs on the desktop. Those controls were removed
              because there is no installed runtime to update or roll back.
            </p>
          </Panel>

          <Panel className="note-panel">
            <div className="note-head">
              <Icon name="info" size={16} />
              <strong>Why staging stops here</strong>
            </div>
            <p>
              Turning the Hangover payload into a playable runtime still requires rootfs
              extraction, PRoot, Wine, x86_64 translation, graphics translation, display,
              audio, and input. None of that ships in 0.2.0.
            </p>
          </Panel>
        </div>
      </div>
    </div>
  );
}
