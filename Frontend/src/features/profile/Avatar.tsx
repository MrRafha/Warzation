import "../../styles/profile.css";
/**
 * Foto do jogador (design system: "Jogadores: foto e identidade"). Enquanto
 * o backend não guarda foto, mostra as iniciais numa cor fixa por conta.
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
  photoUrl,
}: {
  id: string;
  name: string;
  size?: keyof typeof SIZES;
  photoUrl?: string | null;
}) {
  const px = SIZES[size];
  if (photoUrl) {
    return <img className={`avatar avatar-${size}`} src={photoUrl} alt="" width={px} height={px} />;
  }
  return (
    <span
      className={`avatar avatar-${size}`}
      style={{ background: `var(--avatar-${colorIndex(id)})` }}
      aria-hidden="true"
    >
      {initials(name)}
    </span>
  );
}
