import { useState } from "react";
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
import { driverPacks } from "../data";
import type { DriverPack } from "../data";
import type { PageProps } from "../page-types";

export function Drivers({ notify }: PageProps) {
  const [notesId, setNotesId] = useState<string | null>(null);

  return (
    <div className="page">
      <PrototypeNotice>
        The driver rows below are sample catalog entries. The Android app resolves live
        Turnip releases from K11MCH1/AdrenoToolsDrivers and extracts verified packs into
        private staging. No emulator can import them yet, and nothing is mounted.
      </PrototypeNotice>

      <Panel className="gpu-hero">
        <div className="gpu-main">
          <span className="icon-tile icon-tile-accent icon-tile-lg">
            <Icon name="driver" size={24} />
          </span>
          <div>
            <span className="kicker">Graphics</span>
            <h2>Driver staging</h2>
            <p>
              AdrenoTools-format Turnip packs for Adreno 6xx–8xx. This companion has no
              GPU reading and no install path.
            </p>
          </div>
        </div>
        <div className="gpu-side">
          <Badge tone="warning">
            <StatusDot tone="warning" /> No active pack
          </Badge>
          <span className="muted">
            Packs stay in the Android app&apos;s private storage. No emulator import or
            Wine prefix mount exists in 0.2.0.
          </span>
        </div>
      </Panel>

      <div className="stat-row">
        <Stat
          label="Installed here"
          value="None"
          hint="No desktop pack store"
          icon="driver"
          tone="warning"
        />
        <Stat
          label="Import path"
          value="Not built"
          hint="No export or SAF handoff"
          icon="folder"
          tone="warning"
        />
        <Stat label="GPU families" value="6xx–8xx" hint="Adreno only" icon="spark" />
        <Stat label="Rollback" value="Not built" hint="No active pack to roll back" icon="refresh" />
      </div>

      <Panel>
        <SectionTitle
          kicker="Installed"
          title="Packs on this companion"
          description="The companion does not download, extract, or mount drivers."
          action={<Badge tone="neutral">0 installed</Badge>}
        />
        <EmptyState
          icon="driver"
          title="No driver packs here"
          description="Driver downloads and private staging live in the Android app. This desktop page cannot inspect the device's staging directory."
        />
      </Panel>

      <Panel>
        <SectionTitle
          kicker="Catalog preview"
          title="Sample packs"
          description="Layout samples only. The live catalog is fetched by the Android app; no download button here reaches a device."
          action={<Badge tone="warning">{driverPacks.length} samples</Badge>}
        />
        <div className="driver-grid">
          {driverPacks.map((pack) => (
            <DriverCard
              key={pack.id}
              pack={pack}
              notesOpen={notesId === pack.id}
              onNotes={() => {
                setNotesId(notesId === pack.id ? null : pack.id);
                notify(
                  notesId === pack.id
                    ? "Sample notes hidden"
                    : "Sample notes · not a live catalog entry",
                );
              }}
            />
          ))}
        </div>
        <div className="note-inline">
          <Icon name="info" size={15} />
          <span>
            The Android catalog requires <code>meta.json</code> and a declared Vulkan{" "}
            <code>.so</code>, verifies SHA-256 when the release publishes a digest, and
            extracts the pack under app-private storage.
          </span>
        </div>
      </Panel>

      <div className="split-grid">
        <Panel>
          <SectionTitle
            kicker="Boundary"
            title="Why nothing is mounted"
            action={<Badge tone="warning">No handoff</Badge>}
          />
          <ul className="bullet-list">
            <li>No export or SAF handoff exists, so emulators cannot read a staged pack.</li>
            <li>No Wine prefix exists, so there is no container mount path.</li>
            <li>Native Android apps keep the system graphics driver.</li>
            <li>The desktop companion has no driver download or install action.</li>
            <li>On Android, active-pack and per-game choices are stored preferences only.</li>
          </ul>
        </Panel>

        <Panel className="note-panel">
          <div className="note-head">
            <Icon name="shield" size={16} />
            <strong>Staging boundary</strong>
          </div>
          <p>
            AdrenoTools packs are Android bionic libraries. They cannot run inside a glibc
            Wine container, and supplying one to an emulator requires that emulator&apos;s
            own import flow. AstraDeck never injects a driver into another process or
            loads one system-wide.
          </p>
        </Panel>
      </div>
    </div>
  );
}

function DriverCard({
  pack,
  notesOpen,
  onNotes,
}: {
  pack: DriverPack;
  notesOpen: boolean;
  onNotes: () => void;
}) {
  const variantTone = pack.variant === "Container" ? "accent" : "violet";
  const statusTone = pack.status === "Verified" ? "success" : "warning";

  return (
    <article className="driver-card">
      <div className="driver-head">
        <span className={`icon-tile icon-tile-${variantTone}`}>
          <Icon name="driver" size={18} />
        </span>
        <div className="driver-title">
          <div className="driver-name">{pack.name}</div>
          <span className="muted">
            Mesa {pack.mesa} · Vulkan {pack.vulkan} · {pack.size}
          </span>
        </div>
        <Badge tone="neutral">Sample</Badge>
      </div>

      <div className="badge-row">
        <Badge tone={variantTone}>{pack.variant}</Badge>
        <Badge tone={statusTone}>{pack.status}</Badge>
        <Badge tone="neutral">{pack.gpuFamilies}</Badge>
      </div>

      {notesOpen && <p className="driver-notes">{pack.notes}</p>}

      <div className="driver-actions">
        <Button size="sm" variant="ghost" onClick={onNotes}>
          {notesOpen ? "Hide notes" : "Notes"}
        </Button>
        <Badge tone="neutral">Read-only preview</Badge>
      </div>
    </article>
  );
}
