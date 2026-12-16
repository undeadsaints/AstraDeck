import { useEffect, useState } from "react";
import { Icon } from "../components/Icon";
import {
  Badge,
  Button,
  Panel,
  SectionTitle,
  Select,
  SettingRow,
  Toggle,
} from "../components/Ui";
import { bridge } from "../bridge";
import type {
  AdbDevice,
  BridgeHealth,
  DeviceProps,
  PackageList,
} from "../bridge";
import type { PageProps } from "../page-types";

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Unknown bridge error";
}

export function Settings({ notify, onNavigate }: PageProps) {
  const [wifiOnly, setWifiOnly] = useState(true);
  const [concurrency, setConcurrency] = useState("2");
  const [reduceMotion, setReduceMotion] = useState(false);
  const [density, setDensity] = useState("Comfortable");
  const [redact, setRedact] = useState(true);

  const [health, setHealth] = useState<BridgeHealth | null>(null);
  const [devices, setDevices] = useState<AdbDevice[]>([]);
  const [selectedSerial, setSelectedSerial] = useState("");
  const [bridgeError, setBridgeError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const [apkPath, setApkPath] = useState("");
  const [launchPackage, setLaunchPackage] = useState("");
  const [uninstallPackage, setUninstallPackage] = useState("");
  const [pushLocal, setPushLocal] = useState("");
  const [pushRemote, setPushRemote] = useState("/sdcard/AstraDeck/");
  const [props, setProps] = useState<DeviceProps | null>(null);
  const [packages, setPackages] = useState<PackageList | null>(null);

  const selectedDevice = devices.find((device) => device.serial === selectedSerial) ?? null;

  async function refreshBridge(): Promise<void> {
    setBusy(true);
    try {
      const nextHealth = await bridge.health();
      const nextDevices = await bridge.devices();
      setHealth(nextHealth);
      setDevices(nextDevices.devices);
      setBridgeError(null);
      setSelectedSerial((current) => {
        if (current && nextDevices.devices.some((device) => device.serial === current)) {
          return current;
        }
        const online = nextDevices.devices.find((device) => device.state === "device");
        return online?.serial ?? nextDevices.devices[0]?.serial ?? "";
      });
    } catch (error) {
      setHealth(null);
      setDevices([]);
      setSelectedSerial("");
      setBridgeError(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    void refreshBridge();
  }, []);

  useEffect(() => {
    document.documentElement.classList.toggle("reduce-motion", reduceMotion);
    return () => document.documentElement.classList.remove("reduce-motion");
  }, [reduceMotion]);

  async function runAction(
    label: string,
    action: () => Promise<{ output?: string }>,
    successMessage: string,
  ): Promise<void> {
    setBusy(true);
    try {
      const result = await action();
      const output = result.output?.split(/\r?\n/).filter(Boolean).slice(-2).join(" · ");
      notify(output ? `${successMessage} · ${output}` : successMessage);
    } catch (error) {
      notify(`${label} failed · ${errorMessage(error)}`);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page">
      <div className="settings-grid">
        <div className="stack">
          <Panel>
            <SectionTitle
              kicker="Device"
              title="ADB bridge"
              description="The companion talks to adb through a loopback-only helper on 127.0.0.1:19444. Start it with `node bridge/server.mjs`."
              action={
                <Badge tone={health ? "success" : "warning"}>
                  {health ? "Bridge online" : "Bridge offline"}
                </Badge>
              }
            />
            {bridgeError && (
              <div className="inline-note inline-note-warning">
                <Icon name="warning" size={15} />
                <span>{bridgeError}</span>
              </div>
            )}
            <dl className="meta-list">
              <div className="meta-row">
                <dt>ADB executable</dt>
                <dd>{health?.adbPath ?? "Not detected"}</dd>
              </div>
              <div className="meta-row">
                <dt>ADB version</dt>
                <dd>{health?.adbVersion ?? "—"}</dd>
              </div>
              <div className="meta-row">
                <dt>Devices</dt>
                <dd>
                  {health ? `${health.online} online · ${health.devices} attached` : "—"}
                </dd>
              </div>
            </dl>
            <div className="row-gap">
              <Button icon="refresh" onClick={() => void refreshBridge()} disabled={busy}>
                Test connection
              </Button>
              <Button
                variant="ghost"
                icon="logs"
                onClick={() => onNavigate("logs")}
              >
                Open logcat
              </Button>
            </div>

            {devices.length > 0 && (
              <>
                <SettingRow
                  title="Target device"
                  summary={
                    selectedDevice
                      ? `${selectedDevice.state} · ${selectedDevice.details ?? "no transport details"}`
                      : "Choose the device that receives installs and pushes."
                  }
                  control={
                    <Select
                      value={selectedSerial}
                      onChange={setSelectedSerial}
                      options={devices.map((device) => ({
                        value: device.serial,
                        label: `${device.model ?? device.serial} · ${device.state}`,
                      }))}
                      ariaLabel="Target Android device"
                    />
                  }
                />
                <div className="row-gap">
                  <Button
                    size="sm"
                    variant="ghost"
                    icon="info"
                    disabled={!selectedSerial || busy}
                    onClick={() => {
                      setBusy(true);
                      bridge
                        .props(selectedSerial)
                        .then((result) => {
                          setProps(result);
                          notify(`Properties loaded · ${result.summary.model ?? result.serial}`);
                        })
                        .catch((error) => notify(`Properties failed · ${errorMessage(error)}`))
                        .finally(() => setBusy(false));
                    }}
                  >
                    Load properties
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    icon="library"
                    disabled={!selectedSerial || busy}
                    onClick={() => {
                      setBusy(true);
                      bridge
                        .packages(selectedSerial)
                        .then((result) => {
                          setPackages(result);
                          notify(`${result.count} third-party packages reported by pm`);
                        })
                        .catch((error) => notify(`Package list failed · ${errorMessage(error)}`))
                        .finally(() => setBusy(false));
                    }}
                  >
                    List packages
                  </Button>
                </div>
                {props && (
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
                  </dl>
                )}
                {packages && (
                  <div className="inline-note">
                    <Icon name="library" size={15} />
                    <span>
                      {packages.count} third-party packages. First:{" "}
                      {packages.packages
                        .slice(0, 4)
                        .map((entry) => entry.packageName)
                        .join(", ") || "none"}
                    </span>
                  </div>
                )}
              </>
            )}
          </Panel>

          <Panel>
            <SectionTitle
              kicker="Device tools"
              title="Install and transfer"
              description="These actions use the selected device. Android still owns its own permission prompts on the handheld."
            />
            <div className="field">
              <label className="field-label" htmlFor="apk-path">
                APK path on this computer
              </label>
              <div className="input-row">
                <input
                  id="apk-path"
                  className="text-input"
                  value={apkPath}
                  onChange={(event) => setApkPath(event.target.value)}
                  placeholder="C:\path\to\app.apk"
                  spellCheck={false}
                />
                <Button
                  size="sm"
                  variant="ghost"
                  icon="download"
                  disabled={!selectedSerial || !apkPath.trim() || busy}
                  onClick={() =>
                    void runAction(
                      "Install",
                      () => bridge.install(selectedSerial, apkPath.trim()),
                      "APK install finished",
                    )
                  }
                >
                  Install
                </Button>
              </div>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="launch-package">
                Launch package
              </label>
              <div className="input-row">
                <input
                  id="launch-package"
                  className="text-input"
                  value={launchPackage}
                  onChange={(event) => setLaunchPackage(event.target.value)}
                  placeholder="com.example.game"
                  spellCheck={false}
                />
                <Button
                  size="sm"
                  variant="ghost"
                  icon="play"
                  disabled={!selectedSerial || !launchPackage.trim() || busy}
                  onClick={() =>
                    void runAction(
                      "Launch",
                      () => bridge.launch(selectedSerial, launchPackage.trim()),
                      "Launch intent sent",
                    )
                  }
                >
                  Launch
                </Button>
              </div>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="push-local">
                Push ROM or pack
              </label>
              <div className="input-row">
                <input
                  id="push-local"
                  className="text-input"
                  value={pushLocal}
                  onChange={(event) => setPushLocal(event.target.value)}
                  placeholder="C:\path\to\game.iso"
                  spellCheck={false}
                />
              </div>
              <div className="input-row">
                <input
                  className="text-input"
                  value={pushRemote}
                  onChange={(event) => setPushRemote(event.target.value)}
                  placeholder="/sdcard/AstraDeck/"
                  spellCheck={false}
                  aria-label="Remote destination path"
                />
                <Button
                  size="sm"
                  variant="ghost"
                  icon="folder"
                  disabled={
                    !selectedSerial || !pushLocal.trim() || !pushRemote.trim() || busy
                  }
                  onClick={() =>
                    void runAction(
                      "Push",
                      () =>
                        bridge.push(
                          selectedSerial,
                          pushLocal.trim(),
                          pushRemote.trim(),
                        ),
                      "Transfer finished",
                    )
                  }
                >
                  Push
                </Button>
              </div>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="uninstall-package">
                Uninstall package
              </label>
              <div className="input-row">
                <input
                  id="uninstall-package"
                  className="text-input"
                  value={uninstallPackage}
                  onChange={(event) => setUninstallPackage(event.target.value)}
                  placeholder="com.example.game"
                  spellCheck={false}
                />
                <Button
                  size="sm"
                  variant="danger"
                  icon="trash"
                  disabled={!selectedSerial || !uninstallPackage.trim() || busy}
                  onClick={() =>
                    void runAction(
                      "Uninstall",
                      () => bridge.uninstall(selectedSerial, uninstallPackage.trim()),
                      "Uninstall finished",
                    )
                  }
                >
                  Uninstall
                </Button>
              </div>
            </div>
          </Panel>

          <Panel>
            <SectionTitle kicker="Downloads" title="Transfer preferences" />
            <SettingRow
              title="Wi-Fi only"
              summary="The Android download service respects this preference for its own queue."
              control={<Toggle checked={wifiOnly} onChange={setWifiOnly} label="Wi-Fi only transfers" />}
            />
            <SettingRow
              title="Concurrent downloads"
              summary="How many transfers the Android queue may run at once."
              control={
                <Select
                  value={concurrency}
                  onChange={setConcurrency}
                  options={["1", "2", "3"]}
                  ariaLabel="Concurrent downloads"
                />
              }
            />
            <SettingRow
              title="Storage"
              summary="AstraDeck keeps downloads in app-private storage on the handheld. The desktop bridge does not mirror them."
              control={<Badge tone="neutral">On device</Badge>}
            />
          </Panel>

          <Panel>
            <SectionTitle kicker="Updates" title="Release channels" />
            <SettingRow
              title="Android distribution"
              summary="AstraDeck is published through GitHub Releases and F-Droid. It is not distributed through the Play Store for v1."
              control={<Badge tone="accent">GitHub + F-Droid</Badge>}
            />
            <SettingRow
              title="Companion updates"
              summary="This companion has no auto-updater yet. Build it from source until the Tauri bundle ships."
              control={<Badge tone="warning">Manual</Badge>}
            />
            <Button
              className="btn-block"
              icon="refresh"
              onClick={() =>
                notify("Check GitHub Releases or F-Droid for the latest AstraDeck APK")
              }
            >
              Where to get updates
            </Button>
          </Panel>
        </div>

        <div className="stack">
          <Panel>
            <SectionTitle kicker="Appearance" title="Companion look" />
            <SettingRow
              title="Theme"
              summary="AstraDeck is designed dark-first."
              control={<Badge tone="accent">Dark</Badge>}
            />
            <SettingRow
              title="Density"
              summary="Comfortable spacing for 10-foot and desk use."
              control={
                <Select
                  value={density}
                  onChange={setDensity}
                  options={["Comfortable", "Compact"]}
                  ariaLabel="Interface density"
                />
              }
            />
            <SettingRow
              title="Reduce motion"
              summary="Disable page and hover transitions."
              control={<Toggle checked={reduceMotion} onChange={setReduceMotion} label="Reduce motion" />}
            />
          </Panel>

          <Panel>
            <SectionTitle kicker="Privacy" title="Data handling" />
            <SettingRow
              title="Telemetry"
              summary="No account, no analytics, no remote logging."
              control={<Badge tone="neutral">Off</Badge>}
            />
            <SettingRow
              title="Redact diagnostics"
              summary="Strip usernames, file paths, tokens, and tunnel keys from exports."
              control={<Toggle checked={redact} onChange={setRedact} label="Redact diagnostics" />}
            />
            <SettingRow
              title="Tunnel keys"
              summary="WireGuard PrivateKey and PresharedKey are discarded at import on the handheld. Only endpoint metadata is stored."
              control={<Badge tone="success">Discarded</Badge>}
            />
          </Panel>

          <Panel>
            <SectionTitle kicker="About" title="AstraDeck Companion" />
            <div className="about-brand">
              <span className="brand-mark brand-mark-sm">
                <BrandGlyph />
              </span>
              <div>
                <strong>Companion 0.2.0</strong>
                <span>Local ADB bridge · no Rust build required</span>
              </div>
            </div>
            <dl className="meta-list">
              <div className="meta-row">
                <dt>License</dt>
                <dd>GPL-3.0-or-later</dd>
              </div>
              <div className="meta-row">
                <dt>Desktop stack</dt>
                <dd>Tauri 2 · React 19 · Node bridge</dd>
              </div>
              <div className="meta-row">
                <dt>Android target</dt>
                <dd>AstraDeck 0.2.0 · API 31+</dd>
              </div>
              <div className="meta-row">
                <dt>Device</dt>
                <dd>{selectedDevice ? `${selectedDevice.model ?? selectedDevice.serial} · ${selectedDevice.state}` : "Not connected"}</dd>
              </div>
            </dl>
          </Panel>

          <Panel className="note-panel">
            <div className="note-head">
              <Icon name="info" size={16} />
              <strong>Local only</strong>
            </div>
            <p>
              The bridge listens on 127.0.0.1:19444 and accepts requests only from the
              companion's development and Tauri origins. It exposes fixed adb commands,
              not an arbitrary shell. Close it with Ctrl+C when you are done.
            </p>
          </Panel>
        </div>
      </div>
    </div>
  );
}

function BrandGlyph() {
  return (
    <svg viewBox="0 0 32 32" width="22" height="22" aria-hidden="true">
      <path d="M16 3 27 10v12L16 29 5 22V10z" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinejoin="round" />
      <path d="M16 9v14M10 13.5l6 4.5 6-4.5" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
