import { useState } from "react";
import { photoUrl, usePhotoVersion } from "../../lib/photos";
import "../../styles/profile.css";
/**
 * Foto do jogador (design system: "Jogadores: foto e identidade"). Mostra as
 * iniciais numa cor fixa por conta e, por cima, a foto do servidor quando ela
 * existe e carrega.
 */
const SIZES = { sm: 24, md: 32, lg: 64, xl: 96 } as const;

function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "?";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function colorIndex(id: string): number {
  let hash = 0;
  for (const char of id) {
    hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  }
  return (hash % 8) + 1;
}

export function Avatar({
  id,
  name,
  size = "md",
  photoUrl: given,
}: {
  id: string;
  name: string;
  size?: keyof typeof SIZES;
  /** Foto já conhecida (ex.: prévia local); sem ela, busca a do servidor. */
  photoUrl?: string | null;
}) {
  const px = SIZES[size];
  const version = usePhotoVersion(id);
  const src = given ?? photoUrl(id, version);
  const [state, setState] = useState<{ src: string; ok: boolean | null }>({ src, ok: null });
  const current = state.src === src ? state.ok : null;
  return (
    <span
      className={`avatar avatar-${size}`}
      style={{ background: `var(--avatar-${colorIndex(id)})` }}
      aria-hidden="true"
    >
      {current ? null : initials(name)}
      {current !== false && (
        <img
          className={`avatar-photo${current ? " on" : ""}`}
          src={src}
          alt=""
          width={px}
          height={px}
          onLoad={() => setState({ src, ok: true })}
          onError={() => setState({ src, ok: false })}
        />
      )}
    </span>
  );
}
