import { useCallback, useEffect, useState } from "react";
import { Icon, type IconName } from "./components/Icon";
import { Button, IconButton, StatusDot } from "./components/Ui";
import type { Page } from "./data";
import { Dashboard } from "./pages/Dashboard";
import { Downloads } from "./pages/Downloads";
import { Drivers } from "./pages/Drivers";
import { Library } from "./pages/Library";
import { Logs } from "./pages/Logs";
import { Network } from "./pages/Network";
import { Runtime } from "./pages/Runtime";
import { Settings } from "./pages/Settings";

interface NavItem {
  id: Page;
  label: string;
  icon: IconName;
}

const navItems: NavItem[] = [
  { id: "dashboard", label: "Dashboard", icon: "dashboard" },
  { id: "library", label: "Library", icon: "library" },
  { id: "downloads", label: "Downloads", icon: "download" },
  { id: "runtime", label: "Runtime", icon: "runtime" },
  { id: "drivers", label: "Drivers", icon: "driver" },
  { id: "network", label: "Network", icon: "network" },
  { id: "logs", label: "Logs", icon: "logs" },
  { id: "settings", label: "Settings", icon: "settings" },
];

const titles: Record<Page, { kicker: string; title: string }> = {
  dashboard: { kicker: "Overview", title: "Companion overview" },
  library: { kicker: "Collection", title: "Sample library" },
  downloads: { kicker: "Transfers", title: "Downloads" },
  runtime: { kicker: "Wine stack", title: "Runtime staging" },
  drivers: { kicker: "Adreno", title: "Driver staging" },
  network: { kicker: "Tunnels", title: "Network profiles" },
  logs: { kicker: "Diagnostics", title: "Logs" },
  settings: { kicker: "Companion", title: "Settings" },
};

export function App() {
  const [page, setPage] = useState<Page>("dashboard");
  const [toast, setToast] = useState<{ id: number; message: string } | null>(null);

  const notify = useCallback((message: string) => {
    setToast({ id: Date.now(), message });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), 2800);
    return () => window.clearTimeout(timer);
  }, [toast]);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (!event.altKey || event.ctrlKey || event.metaKey) return;
      const index = Number.parseInt(event.key, 10);
      if (Number.isNaN(index) || index < 1 || index > navItems.length) return;
      event.preventDefault();
      setPage(navItems[index - 1].id);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);

  const meta = titles[page];

  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <BrandMark />
          <div className="brand-text">
            <strong>AstraDeck</strong>
            <span>Companion</span>
          </div>
        </div>

        <button type="button" className="device-chip" onClick={() => setPage("settings")}>
          <span className="device-chip-icon">
            <Icon name="device" size={17} />
            <StatusDot tone="neutral" />
          </span>
          <span className="device-chip-copy">
            <strong>No device linked</strong>
            <span>Check Settings for ADB</span>
          </span>
        </button>

        <nav className="nav" aria-label="Sections">
          <span className="nav-label">Workspace</span>
          {navItems.map((item, index) => (
            <button
              key={item.id}
              type="button"
              className={`nav-item${page === item.id ? " is-active" : ""}`}
              onClick={() => setPage(item.id)}
              aria-current={page === item.id ? "page" : undefined}
              title={`${item.label} (Alt+${index + 1})`}
            >
              <Icon name={item.icon} size={18} />
              <span className="nav-text">{item.label}</span>
            </button>
          ))}
        </nav>

        <div className="sidebar-foot">
          <div className="sidebar-storage">
            <div className="sidebar-storage-head">
              <span>Bridge scope</span>
              <span>Settings · Logs</span>
            </div>
            <p className="small-note">Every other section is a labelled prototype.</p>
          </div>
          <span className="version">v0.2.0 · GPL-3.0</span>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <div className="topbar-title">
            <span className="kicker">{meta.kicker}</span>
            <h1>{meta.title}</h1>
          </div>
          <div className="topbar-actions">
            <span className="connection-pill">
              <StatusDot tone="neutral" />
              ADB via Settings
            </span>
            <Button icon="refresh" onClick={() => setPage("settings")}>
              Check device
            </Button>
            <IconButton icon="settings" label="Open settings" onClick={() => setPage("settings")} />
          </div>
        </header>

        <main className="content">
          {page === "dashboard" && <Dashboard notify={notify} onNavigate={setPage} />}
          {page === "library" && <Library notify={notify} onNavigate={setPage} />}
          {page === "downloads" && <Downloads notify={notify} onNavigate={setPage} />}
          {page === "runtime" && <Runtime notify={notify} onNavigate={setPage} />}
          {page === "drivers" && <Drivers notify={notify} onNavigate={setPage} />}
          {page === "network" && <Network notify={notify} onNavigate={setPage} />}
          {page === "logs" && <Logs notify={notify} onNavigate={setPage} />}
          {page === "settings" && <Settings notify={notify} onNavigate={setPage} />}
        </main>

        <footer className="statusbar">
          <span>Prototype shell · sample data outside Settings and Logs</span>
          <span>Alt+1…8 switches sections · UI shell 0.2.0</span>
        </footer>
      </div>

      <div className={`toast${toast ? " is-visible" : ""}`} role="status" aria-live="polite">
        <Icon name="check" size={16} />
        <span>{toast?.message ?? ""}</span>
      </div>
    </div>
  );
}

function BrandMark() {
  return (
    <span className="brand-mark">
      <svg viewBox="0 0 32 32" width="26" height="26" aria-hidden="true">
        <defs>
          <linearGradient id="brand-gradient" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#8addff" />
            <stop offset="100%" stopColor="#4cc2ff" />
          </linearGradient>
        </defs>
        <path
          d="M16 3.5 26.5 10v12L16 28.5 5.5 22V10z"
          fill="url(#brand-gradient)"
          fillOpacity="0.14"
          stroke="url(#brand-gradient)"
          strokeWidth="1.5"
          strokeLinejoin="round"
        />
        <path
          d="M16 9v14M10.5 13.5 16 18l5.5-4.5"
          fill="none"
          stroke="url(#brand-gradient)"
          strokeWidth="1.7"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    </span>
  );
}
