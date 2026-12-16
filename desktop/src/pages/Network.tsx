import { useState } from "react";
import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  Panel,
  PrototypeNotice,
  SectionTitle,
  SettingRow,
  Stat,
  StatusDot,
  Toggle,
} from "../components/Ui";
import { tunnelProfiles } from "../data";
import type { PageProps } from "../page-types";

export function Network({ notify }: PageProps) {
  const [previewId, setPreviewId] = useState<string | null>(null);

  return (
    <div className="page">
      <PrototypeNotice>
        The profile rows below are sample data. 0.2.0 stores WireGuard/SOCKS5/HTTP
        profiles and runs DNS/TCP reachability probes inside the Android app. It does
        not open a tunnel, route packets, or enforce a kill switch.
      </PrototypeNotice>

      <Panel className="network-hero">
        <div className="network-status">
          <span className="status-orb">
            <Icon name="power" size={24} />
          </span>
          <div>
            <span className="kicker">Routing engine</span>
            <h2>Not installed</h2>
            <p>
              No VpnService, WireGuard handshake, SOCKS client, split tunneling, or
              kill-switch enforcement exists in this build. Every profile here is a
              sample.
            </p>
          </div>
        </div>
        <div className="network-metrics">
          <Stat
            label="Tunnel"
            value="None"
            hint="Nothing is routed"
            icon="shield"
            tone="warning"
          />
          <Stat label="Latency" value="—" hint="No probe runs on this page" icon="bolt" />
          <Stat
            label="Kill switch"
            value="Off"
            hint="Preference only · not enforced"
            icon="lock"
            tone="warning"
          />
        </div>
        <div className="network-actions">
          <Button
            variant="primary"
            icon="power"
            disabled
            title="The routing engine is not implemented in 0.2.0"
          >
            Connect
          </Button>
          <Button
            icon="bolt"
            disabled
            title="Reachability probes run in the Android app, not in this companion"
          >
            Test
          </Button>
        </div>
      </Panel>

      <div className="split-grid">
        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Profiles"
              title="Sample per-game profiles"
              description="Profile import, per-game assignment, and reachability probes are Android features. Selecting a row here only previews the layout."
              action={<Badge tone="warning">{tunnelProfiles.length} samples</Badge>}
            />
            <div className="profile-list" role="group" aria-label="Sample tunnel profiles">
              {tunnelProfiles.map((profile) => {
                const isPreview = profile.id === previewId;
                return (
                  <button
                    key={profile.id}
                    type="button"
                    className={`profile-row${isPreview ? " is-active" : ""}`}
                    onClick={() => {
                      setPreviewId(profile.id);
                      notify(`${profile.name} · sample profile, no routing`);
                    }}
                    aria-pressed={isPreview}
                  >
                    <span className={`radio-dot${isPreview ? " is-on" : ""}`} />
                    <span className="profile-copy">
                      <strong>{profile.name}</strong>
                      <span>{profile.endpoint}</span>
                    </span>
                    <Badge tone="violet">{profile.protocol}</Badge>
                    <span className="profile-auto">Auto-connect: sample</span>
                    <Badge tone="neutral">Sample</Badge>
                  </button>
                );
              })}
            </div>
            <div className="note-inline">
              <Icon name="info" size={15} />
              <span>
                The Android app discards WireGuard <code>PrivateKey</code> and{" "}
                <code>PresharedKey</code> at import. Reachability probes report DNS/TCP
                results with &quot;no tunnel&quot; appended because no traffic is routed.
              </span>
            </div>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Relay"
              title="Desktop SOCKS5 relay"
              description="Planned, not implemented. This build starts no listener and forwards no traffic."
              action={
                <Badge tone="warning">
                  <StatusDot tone="warning" /> Stopped
                </Badge>
              }
            />
            <dl className="meta-list">
              <div className="meta-row">
                <dt>Protocol</dt>
                <dd>SOCKS5 · planned</dd>
              </div>
              <div className="meta-row">
                <dt>Bind</dt>
                <dd>Not started</dd>
              </div>
              <div className="meta-row">
                <dt>Connections</dt>
                <dd>0</dd>
              </div>
              <div className="meta-row">
                <dt>Authentication</dt>
                <dd>Not implemented</dd>
              </div>
            </dl>
            <div className="row-gap">
              <Button
                size="sm"
                icon="copy"
                disabled
                title="No relay endpoint exists in this build"
              >
                Copy endpoint
              </Button>
              <Button
                size="sm"
                variant="ghost"
                icon="key"
                disabled
                title="No relay credentials exist in this build"
              >
                Rotate password
              </Button>
            </div>
          </Panel>
        </div>

        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Protection"
              title="Leak prevention"
              description="These controls have no effect in the companion."
              action={<Badge tone="warning">Disabled</Badge>}
            />
            <SettingRow
              title="Kill switch"
              summary="The Android app stores a kill-switch preference, but no VpnService exists to enforce it."
              control={
                <Toggle
                  checked={false}
                  onChange={() => undefined}
                  label="Kill switch, not enforced"
                  disabled
                />
              }
            />
            <SettingRow
              title="DNS leak protection"
              summary="Not implemented: no tunnel DNS path exists."
              control={
                <Toggle
                  checked={false}
                  onChange={() => undefined}
                  label="DNS leak protection, not implemented"
                  disabled
                />
              }
            />
            <SettingRow
              title="IPv6 leak protection"
              summary="Not implemented: no IPv6 route control exists."
              control={
                <Toggle
                  checked={false}
                  onChange={() => undefined}
                  label="IPv6 leak protection, not implemented"
                  disabled
                />
              }
            />
            <div className="note-inline inline-note-warning">
              <Icon name="warning" size={15} />
              <span>
                No packet is blocked, dropped, or redirected by this page. Do not use it
                expecting privacy or leak protection.
              </span>
            </div>
          </Panel>

          <Panel>
            <SectionTitle
              kicker="WireGuard"
              title="Import boundary"
              action={<Badge tone="neutral">Android only</Badge>}
            />
            <p className="muted">
              The Android app accepts WireGuard configuration text, parses the endpoint,
              and replaces <code>PrivateKey</code> and <code>PresharedKey</code> with a
              discarded marker before storing the redacted configuration. The companion
              does not generate, import, or store key material.
            </p>
            <div className="note-inline">
              <Icon name="key" size={15} />
              <span>
                No desktop key generation or QR pairing exists. The earlier pairing
                preview was a mock and has been removed.
              </span>
            </div>
          </Panel>

          <Panel className="note-panel">
            <div className="note-head">
              <Icon name="shield" size={16} />
              <strong>What 0.2.0 actually does</strong>
            </div>
            <ul className="bullet-list">
              <li>Imports WireGuard configs and discards private/preshared keys.</li>
              <li>Stores SOCKS5 and HTTP endpoint metadata.</li>
              <li>Runs DNS + HTTPS/TCP reachability probes on Android.</li>
              <li>Stores per-game assignment and the kill-switch preference.</li>
              <li>Routes no traffic and enforces no kill switch.</li>
            </ul>
          </Panel>
        </div>
      </div>
    </div>
  );
}
