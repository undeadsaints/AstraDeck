import { useState } from "react";
import { GameArt } from "../components/Art";
import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  EmptyState,
  Panel,
  PrototypeNotice,
  Select,
} from "../components/Ui";
import { games } from "../data";
import type { Game, Source } from "../data";
import type { PageProps } from "../page-types";

const sourceFilters = ["All", "Windows", "Android", "Emulator"] as const;
type SourceFilter = (typeof sourceFilters)[number];

const sortOptions = [
  { value: "title", label: "Title A–Z" },
  { value: "size", label: "Largest first" },
  { value: "source", label: "Source" },
] as const;
type SortKey = (typeof sortOptions)[number]["value"];

export function Library({ onNavigate }: PageProps) {
  const [query, setQuery] = useState("");
  const [source, setSource] = useState<SourceFilter>("All");
  const [sort, setSort] = useState<SortKey>("title");
  const [selectedId, setSelectedId] = useState(games[0].id);

  const filtered = games
    .filter((game) => source === "All" || game.source === source)
    .filter((game) => {
      const haystack = `${game.title} ${game.developer} ${game.genre}`.toLowerCase();
      return haystack.includes(query.trim().toLowerCase());
    })
    .sort((a, b) => {
      if (sort === "size") return b.sizeGb - a.sizeGb;
      if (sort === "source") return a.source.localeCompare(b.source);
      return a.title.localeCompare(b.title);
    });

  const selected = games.find((game) => game.id === selectedId) ?? games[0];

  return (
    <div className="page">
      <PrototypeNotice>
        Titles below are fictional sample entries used to exercise the grid and detail
        layout. The real library is a PackageManager scan inside the Android app. This
        companion cannot push, install, verify, or launch a game.
      </PrototypeNotice>

      <div className="toolbar">
        <div className="search">
          <Icon name="search" size={16} />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search sample titles, studios, genres"
            aria-label="Search sample library"
          />
        </div>
        <div className="segmented" role="group" aria-label="Filter sample library by source">
          {sourceFilters.map((filter) => (
            <button
              key={filter}
              type="button"
              className={filter === source ? "is-active" : ""}
              onClick={() => setSource(filter)}
            >
              {filter}
            </button>
          ))}
        </div>
        <div className="toolbar-spacer" />
        <Badge tone="warning">Sample library</Badge>
        <span className="muted">
          {filtered.length} {filtered.length === 1 ? "title" : "titles"}
        </span>
        <Select value={sort} onChange={setSort} options={sortOptions} ariaLabel="Sort sample library" />
      </div>

      <div className="library">
        <div className="library-main">
          {filtered.length === 0 ? (
            <Panel>
              <EmptyState
                icon="search"
                title="No matching sample entries"
                description="Try a different search term or source filter."
                action={
                  <Button
                    onClick={() => {
                      setQuery("");
                      setSource("All");
                    }}
                  >
                    Clear filters
                  </Button>
                }
              />
            </Panel>
          ) : (
            <div className="game-grid">
              {filtered.map((game) => (
                <GameCard
                  key={game.id}
                  game={game}
                  selected={game.id === selected.id}
                  onSelect={() => setSelectedId(game.id)}
                />
              ))}
            </div>
          )}
        </div>

        <Panel className="detail-panel" padded={false}>
          <div className="detail-art">
            <GameArt game={selected} />
          </div>
          <div className="detail-body">
            <div>
              <div className="detail-kicker">
                {selected.source} · {selected.genre}
              </div>
              <h2 className="detail-title">{selected.title}</h2>
              <div className="detail-sub">
                {selected.developer} · {selected.year}
              </div>
            </div>

            <div className="badge-row">
              <Badge tone={sourceTone(selected.source)}>{selected.source}</Badge>
              <Badge tone="warning">Sample entry</Badge>
              <Badge tone="neutral">{selected.sizeGb} GB</Badge>
            </div>

            <p className="detail-blurb">
              A fictional {selected.genre.toLowerCase()} entry from {selected.developer}.
              It exists only to preview the library layout; no game file is present on
              this machine or the device.
            </p>

            <dl className="meta-list">
              <div className="meta-row">
                <dt>Developer</dt>
                <dd>{selected.developer}</dd>
              </div>
              <div className="meta-row">
                <dt>Released</dt>
                <dd>{selected.year}</dd>
              </div>
              <div className="meta-row">
                <dt>Genre</dt>
                <dd>{selected.genre}</dd>
              </div>
              <div className="meta-row">
                <dt>Library owner</dt>
                <dd>Android app · PackageManager scan</dd>
              </div>
            </dl>

            <div className="note-inline inline-note-warning">
              <Icon name="warning" size={15} />
              <span>
                Driver and tunnel assignments are stored on Android as preferences. They
                are not applied to native games, and no routing engine exists. This
                companion cannot launch or modify this entry.
              </span>
            </div>

            <div className="detail-actions">
              <Button
                variant="primary"
                icon="usb"
                onClick={() => onNavigate("settings")}
              >
                Open device tools
              </Button>
              <Button icon="logs" onClick={() => onNavigate("logs")}>
                Open logcat
              </Button>
            </div>
            <p className="small-note">
              Settings can install an APK or launch an installed package through the
              bridge. Real game entries are surfaced by the Android app itself.
            </p>
          </div>
        </Panel>
      </div>
    </div>
  );
}

function GameCard({
  game,
  selected,
  onSelect,
}: {
  game: Game;
  selected: boolean;
  onSelect: () => void;
}) {
  return (
    <button
      type="button"
      className={`game-card${selected ? " is-selected" : ""}`}
      onClick={onSelect}
      aria-pressed={selected}
    >
      <div className="game-card-art">
        <GameArt game={game} />
      </div>
      <div className="game-card-body">
        <span className="game-card-title">{game.title}</span>
        <span className="game-card-meta">
          <span>{game.genre}</span>
          <span>{game.sizeGb} GB</span>
        </span>
        <div className="game-card-badges">
          <Badge tone={sourceTone(game.source)}>{game.source}</Badge>
          <Badge tone="neutral">Sample</Badge>
        </div>
      </div>
    </button>
  );
}

function sourceTone(source: Source) {
  if (source === "Windows") return "accent" as const;
  if (source === "Android") return "success" as const;
  return "violet" as const;
}
