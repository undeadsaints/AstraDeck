import { storage } from "../data";

const segments = [
  { label: "Games", value: storage.gamesGb, color: "var(--accent)" },
  { label: "Runtime", value: storage.runtimeGb, color: "var(--secondary)" },
  { label: "Drivers", value: storage.driversGb, color: "var(--warning)" },
  { label: "Other", value: storage.otherGb, color: "var(--surface-3)" },
];

export function StorageMeter({ showLegend = true }: { showLegend?: boolean }) {
  const free = storage.totalGb - storage.usedGb;
  return (
    <div>
      <div
        className="storage-bar"
        role="img"
        aria-label={`${storage.usedGb} of ${storage.totalGb} gigabytes used`}
      >
        {segments.map((segment) => (
          <span
            key={segment.label}
            style={{
              width: `${(segment.value / storage.totalGb) * 100}%`,
              background: segment.color,
            }}
          />
        ))}
      </div>
      <div className="storage-caption">
        <span>{storage.usedGb.toFixed(1)} GB used</span>
        <span>{free.toFixed(1)} GB free</span>
      </div>
      {showLegend && (
        <div className="legend">
          {segments.map((segment) => (
            <span key={segment.label}>
              <i style={{ background: segment.color }} />
              {segment.label} · {segment.value.toFixed(1)} GB
            </span>
          ))}
        </div>
      )}
    </div>
  );
}
