import { useId } from "react";
import type { Game } from "../data";

/**
 * Procedural cover art. Every title is drawn from its palette and motif, so
 * the companion ships no third-party artwork.
 */
export function GameArt({ game, className = "" }: { game: Game; className?: string }) {
  const rawId = useId();
  const uid = rawId.replace(/[^a-zA-Z0-9_-]/g, "");
  const bgId = `bg-${uid}`;
  const glowId = `glow-${uid}`;
  const accent = game.palette[2];

  return (
    <svg
      className={`game-art ${className}`}
      viewBox="0 0 320 180"
      preserveAspectRatio="xMidYMid slice"
      role="img"
      aria-label={`${game.title} procedural cover art`}
    >
      <defs>
        <linearGradient id={bgId} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor={game.palette[0]} />
          <stop offset="100%" stopColor={game.palette[1]} />
        </linearGradient>
        <radialGradient id={glowId} cx="72%" cy="18%" r="82%">
          <stop offset="0%" stopColor={accent} stopOpacity="0.5" />
          <stop offset="100%" stopColor={accent} stopOpacity="0" />
        </radialGradient>
      </defs>

      <rect width="320" height="180" fill={`url(#${bgId})`} />
      <rect width="320" height="180" fill={`url(#${glowId})`} />
      <Motif motif={game.motif} color={accent} />
      <path
        d="M0 45h320M0 90h320M0 135h320M80 0v180M160 0v180M240 0v180"
        stroke="#ffffff"
        strokeOpacity="0.035"
      />
      <rect x="0.5" y="0.5" width="319" height="179" fill="none" stroke="#ffffff" strokeOpacity="0.06" />
    </svg>
  );
}

function Motif({ motif, color }: { motif: Game["motif"]; color: string }) {
  switch (motif) {
    case "peaks":
      return (
        <>
          <path d="M-20 150 60 70l45 50 35-35 70 65z" fill={color} opacity="0.2" />
          <path d="M-10 160 80 88l40 44 55-60 80 88z" fill={color} opacity="0.34" />
          <path d="m80 88 14 15-8 3-10 8z" fill="#ffffff" opacity="0.18" />
          <circle cx="248" cy="44" r="18" fill={color} opacity="0.45" />
        </>
      );
    case "city":
      return (
        <>
          <rect x="20" y="86" width="30" height="70" fill={color} opacity="0.16" />
          <rect x="58" y="62" width="24" height="94" fill={color} opacity="0.26" />
          <rect x="90" y="100" width="34" height="56" fill={color} opacity="0.14" />
          <rect x="132" y="48" width="28" height="108" fill={color} opacity="0.32" />
          <rect x="168" y="82" width="22" height="74" fill={color} opacity="0.18" />
          <rect x="198" y="66" width="36" height="90" fill={color} opacity="0.24" />
          <rect x="242" y="96" width="26" height="60" fill={color} opacity="0.14" />
          <rect x="276" y="72" width="24" height="84" fill={color} opacity="0.22" />
          <path d="M136 56h6v6h-6zM204 74h6v6h-6zM64 70h6v6h-6zM246 104h6v6h-6z" fill={color} opacity="0.65" />
          <path d="M0 156h320" stroke={color} strokeOpacity="0.35" />
        </>
      );
    case "orbit":
      return (
        <>
          <circle cx="160" cy="90" r="82" fill="none" stroke={color} strokeOpacity="0.16" />
          <circle cx="160" cy="90" r="56" fill="none" stroke={color} strokeOpacity="0.32" />
          <circle cx="160" cy="90" r="28" fill={color} opacity="0.22" />
          <circle cx="216" cy="58" r="6" fill={color} opacity="0.8" />
          <circle cx="104" cy="122" r="4" fill={color} opacity="0.6" />
          <path d="M160 8v18M160 154v18M78 90h18M224 90h18" stroke={color} strokeOpacity="0.4" />
        </>
      );
    case "forest":
      return (
        <>
          <path d="M40 150 64 100l24 50z" fill={color} opacity="0.22" />
          <path d="M82 150 108 84l26 66z" fill={color} opacity="0.38" />
          <path d="M130 150 150 110l20 40z" fill={color} opacity="0.18" />
          <path d="M168 150 196 92l28 58z" fill={color} opacity="0.3" />
          <path d="M228 150 252 106l24 44z" fill={color} opacity="0.2" />
          <circle cx="250" cy="44" r="14" fill={color} opacity="0.4" />
        </>
      );
    case "waves":
      return (
        <>
          <path
            d="M-20 110q40-30 80 0t80 0 80 0 80 0 80 0"
            fill="none"
            stroke={color}
            strokeOpacity="0.34"
            strokeWidth="2"
          />
          <path
            d="M-20 132q40-30 80 0t80 0 80 0 80 0 80 0"
            fill="none"
            stroke={color}
            strokeOpacity="0.22"
            strokeWidth="2"
          />
          <path
            d="M-20 154q40-30 80 0t80 0 80 0 80 0 80 0"
            fill="none"
            stroke={color}
            strokeOpacity="0.14"
            strokeWidth="2"
          />
          <circle cx="248" cy="46" r="20" fill={color} opacity="0.32" />
        </>
      );
    case "ember":
      return (
        <>
          <circle cx="160" cy="122" r="70" fill={color} opacity="0.1" />
          <circle cx="160" cy="124" r="38" fill={color} opacity="0.2" />
          <path
            d="M160 40c14 26 34 40 34 62a34 34 0 0 1-68 0c0-16 10-28 20-42 2 12 8 18 14 20z"
            fill={color}
            opacity="0.42"
          />
          <circle cx="84" cy="58" r="3" fill={color} opacity="0.7" />
          <circle cx="236" cy="72" r="2.5" fill={color} opacity="0.6" />
          <circle cx="212" cy="36" r="2" fill={color} opacity="0.5" />
        </>
      );
  }
}
