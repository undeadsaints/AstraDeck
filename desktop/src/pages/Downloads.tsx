import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  EmptyState,
  Panel,
  PrototypeNotice,
  SectionTitle,
  Stat,
} from "../components/Ui";
import type { PageProps } from "../page-types";

export function Downloads({ onNavigate }: PageProps) {
  return (
    <div className="page">
      <PrototypeNotice>
        No desktop transfer engine exists. The Android app owns the real download queue
        with HTTP Range resume, SHA-256 verification when a digest exists, and a
        foreground service. This page previews the layout only.
      </PrototypeNotice>

      <div className="stat-row">
        <Stat
          label="Active transfers"
          value="0"
          hint="Nothing runs on the desktop"
          icon="download"
        />
        <Stat label="Current speed" value="—" hint="No socket is open" icon="wifi" />
        <Stat label="Queued" value="0" hint="Desktop cannot enqueue" icon="runtime" />
        <Stat
          label="Completed"
          value="Android only"
          hint="Queue state stays on device"
          icon="check"
          tone="neutral"
        />
      </div>

      <div className="split-grid">
        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="In progress"
              title="Desktop transfers"
              action={<Badge tone="warning">Not implemented</Badge>}
            />
            <EmptyState
              icon="download"
              title="No transfer queue here"
              description="The companion cannot download, pause, resume, verify, or push runtime packs, driver packs, emulator APKs, or games. Those actions live in the Android app."
              action={
                <Button size="sm" icon="settings" onClick={() => onNavigate("settings")}>
                  Open device tools
                </Button>
              }
            />
            <div className="note-inline">
              <Icon name="info" size={15} />
              <span>
                The previous prototype showed active downloads, speeds, and completed
                history. Those rows were fictional and have been removed.
              </span>
            </div>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Android queue"
              title="What the app actually does"
              action={<Badge tone="neutral">On device</Badge>}
            />
            <ul className="bullet-list">
              <li>HTTPS GET with HTTP Range resume from a partial file.</li>
              <li>Pause, resume, and cancel per task and for the whole queue.</li>
              <li>Queue state persisted as JSON in SharedPreferences.</li>
              <li>SHA-256 compared only when a 64-hex upstream digest exists.</li>
              <li>A <code>dataSync</code> foreground service owns progress notifications.</li>
              <li>In-flight tasks return to queued after process restart.</li>
            </ul>
          </Panel>
        </div>

        <div className="stack">
          <Panel>
            <SectionTitle kicker="Boundary" title="What a transfer can be" />
            <dl className="meta-list">
              <div className="meta-row">
                <dt>Emulator APKs</dt>
                <dd>Handed to Android&apos;s package installer</dd>
              </div>
              <div className="meta-row">
                <dt>Turnip packs</dt>
                <dd>Extracted into private driver staging</dd>
              </div>
              <div className="meta-row">
                <dt>Runtime payloads</dt>
                <dd>Hangover ARM64 tarball · not extracted</dd>
              </div>
              <div className="meta-row">
                <dt>Games</dt>
                <dd>Not a download source in 0.2.0</dd>
              </div>
              <div className="meta-row">
                <dt>Destination</dt>
                <dd className="mono-sm">app-private files/downloads</dd>
              </div>
            </dl>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Verification"
              title="Hash coverage is partial"
              action={<Badge tone="warning">Known gap</Badge>}
            />
            <p className="muted">
              RetroArch, PPSSPP, and Dolphin publish no digest that the app can compare,
              so those APKs cannot be hash-verified. Azahar and some GitHub release assets
              include a digest and are checked.
            </p>
            <div className="note-inline inline-note-warning">
              <Icon name="warning" size={15} />
              <span>
                A completed download does not imply a verified file. The task detail
                states whether SHA-256 was checked.
              </span>
            </div>
          </Panel>

          <Panel className="note-panel">
            <div className="note-head">
              <Icon name="info" size={16} />
              <strong>No fake progress</strong>
            </div>
            <p>
              This page does not simulate progress, speed, or completion. When a desktop
              transfer API exists, it should read the Android task list through the bridge
              rather than inventing local rows.
            </p>
          </Panel>
        </div>
      </div>
    </div>
  );
}
