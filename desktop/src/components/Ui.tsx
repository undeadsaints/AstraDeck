import type { ReactNode } from "react";
import { Icon, type IconName } from "./Icon";

export type Tone = "accent" | "success" | "warning" | "danger" | "violet" | "neutral";

export function Panel({
  children,
  className = "",
  padded = true,
}: {
  children: ReactNode;
  className?: string;
  padded?: boolean;
}) {
  return <section className={`panel${padded ? " panel-pad" : ""}${className ? ` ${className}` : ""}`}>{children}</section>;
}

export function SectionTitle({
  kicker,
  title,
  description,
  action,
}: {
  kicker?: string;
  title: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <div className="section-head">
      <div>
        {kicker && <span className="kicker">{kicker}</span>}
        <h3>{title}</h3>
        {description && <p>{description}</p>}
      </div>
      {action && <div className="section-action">{action}</div>}
    </div>
  );
}

export function Badge({
  children,
  tone = "neutral",
  className = "",
}: {
  children: ReactNode;
  tone?: Tone;
  className?: string;
}) {
  return <span className={`badge badge-${tone}${className ? ` ${className}` : ""}`}>{children}</span>;
}

export function Button({
  children,
  icon,
  trailingIcon,
  variant = "default",
  size = "md",
  onClick,
  disabled,
  title,
  className = "",
}: {
  children?: ReactNode;
  icon?: IconName;
  trailingIcon?: IconName;
  variant?: "default" | "primary" | "ghost" | "danger";
  size?: "sm" | "md";
  onClick?: () => void;
  disabled?: boolean;
  title?: string;
  className?: string;
}) {
  return (
    <button
      type="button"
      className={`btn btn-${variant}${size === "sm" ? " btn-sm" : ""}${className ? ` ${className}` : ""}`}
      onClick={onClick}
      disabled={disabled}
      title={title}
    >
      {icon && <Icon name={icon} size={size === "sm" ? 14 : 16} />}
      {children}
      {trailingIcon && <Icon name={trailingIcon} size={size === "sm" ? 14 : 16} />}
    </button>
  );
}

export function IconButton({
  icon,
  label,
  onClick,
  variant = "ghost",
  className = "",
}: {
  icon: IconName;
  label: string;
  onClick?: () => void;
  variant?: "default" | "ghost" | "danger";
  className?: string;
}) {
  return (
    <button
      type="button"
      className={`btn btn-icon btn-${variant}${className ? ` ${className}` : ""}`}
      onClick={onClick}
      aria-label={label}
      title={label}
    >
      <Icon name={icon} size={17} />
    </button>
  );
}

export function Toggle({
  checked,
  onChange,
  label,
  disabled = false,
}: {
  checked: boolean;
  onChange: (value: boolean) => void;
  label: string;
  disabled?: boolean;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      className="toggle"
      onClick={() => onChange(!checked)}
      disabled={disabled}
    />
  );
}

export function Progress({
  value,
  tone = "accent",
  height,
}: {
  value: number;
  tone?: "accent" | "success" | "warning";
  height?: number;
}) {
  const pct = Math.max(0, Math.min(1, value)) * 100;
  return (
    <div className={`progress progress-${tone}`} style={height ? { height } : undefined}>
      <span style={{ width: `${pct}%` }} />
    </div>
  );
}

export function Stat({
  label,
  value,
  hint,
  icon,
  tone,
}: {
  label: string;
  value: ReactNode;
  hint?: ReactNode;
  icon?: IconName;
  tone?: Tone;
}) {
  return (
    <div className="stat">
      <div className="stat-label">
        {icon && <Icon name={icon} size={13} />}
        {label}
      </div>
      <div className={`stat-value${tone ? ` text-${tone}` : ""}`}>{value}</div>
      {hint && <div className="stat-hint">{hint}</div>}
    </div>
  );
}

export function Select<T extends string>({
  value,
  onChange,
  options,
  ariaLabel,
  className = "",
}: {
  value: T;
  onChange: (value: T) => void;
  options: readonly T[] | readonly { value: T; label: string }[];
  ariaLabel: string;
  className?: string;
}) {
  const normalized = (options as readonly (T | { value: T; label: string })[]).map((option) =>
    typeof option === "string" ? { value: option, label: option } : option,
  );
  return (
    <span className={`select${className ? ` ${className}` : ""}`}>
      <select value={value} onChange={(event) => onChange(event.target.value as T)} aria-label={ariaLabel}>
        {normalized.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <Icon name="chevronDown" size={14} />
    </span>
  );
}

export function SettingRow({
  title,
  summary,
  control,
}: {
  title: string;
  summary?: string;
  control: ReactNode;
}) {
  return (
    <div className="setting-row">
      <div className="setting-copy">
        <div className="setting-title">{title}</div>
        {summary && <div className="setting-summary">{summary}</div>}
      </div>
      <div className="setting-control">{control}</div>
    </div>
  );
}

export function StatusDot({ tone = "neutral" }: { tone?: Tone }) {
  return <span className={`dot dot-${tone}`} aria-hidden="true" />;
}

export function PrototypeNotice({ children }: { children?: ReactNode }) {
  return (
    <div className="prototype-notice" role="note">
      <Icon name="info" size={17} />
      <div>
        <strong>Prototype page · sample data, not device state</strong>
        <p>
          {children ??
            "This page is a layout preview backed by desktop/src/data.ts. It does not query a device. Runtime execution and packet routing are not implemented in 0.2.0; only Settings and Logs use the loopback ADB bridge."}
        </p>
      </div>
    </div>
  );
}

export function EmptyState({
  icon,
  title,
  description,
  action,
}: {
  icon: IconName;
  title: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <div className="empty-state">
      <div className="empty-icon">
        <Icon name={icon} size={24} />
      </div>
      <h4>{title}</h4>
      <p>{description}</p>
      {action}
    </div>
  );
}
