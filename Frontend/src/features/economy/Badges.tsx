import { useEffect, useRef, useState } from "react";
import type { BadgeCategory, BadgeName, PlayerView } from "../world/types";
import { badgeCategoryLabel, badgeLabel, number } from "./format";

const CATEGORIES: BadgeCategory[] = ["SOCIAL", "ECONOMIA", "POLITICA", "GUERRA"];

/** Cartão de insígnias do perfil: total, divisão por categoria e a lista (Docs/05, 4.17). */
export function BadgesCard({ honors }: { honors: PlayerView["honors"] }) {
  const earned = honors.badges;
  return (
    <div className="card" aria-label="Insígnias">
      <h3>Insígnias · {earned.length}</h3>
      <p className="muted small">
        {CATEGORIES.map((category) => {
          const count = earned.filter((b) => b.category === category).length;
          return `${badgeCategoryLabel[category]} ${count}`;
        }).join(" · ")}
        {` · Vitórias ${number.format(honors.warWins)}`}
      </p>
      {earned.length === 0 ? (
        <p className="muted">Nenhuma ainda.</p>
      ) : (
        <ul className="player-card" aria-label="Insígnias ganhas">
          {earned.map((b) => (
            <li key={b.badge} title={badgeLabel[b.badge].how}>
              <span>{badgeLabel[b.badge].name}</span> {new Date(b.earnedAt).toLocaleDateString("pt-BR")}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Aviso "Nova insígnia!" quando o jogador ganha uma durante a sessão. */
export function NewBadgeNotice({ me }: { me: PlayerView }) {
  const seen = useRef<Set<BadgeName> | null>(null);
  const [fresh, setFresh] = useState<BadgeName[]>([]);

  useEffect(() => {
    const now = me.honors.badges.map((b) => b.badge);
    if (seen.current == null) {
      seen.current = new Set(now);
      return;
    }
    const known = seen.current;
    const added = now.filter((badge) => !known.has(badge));
    if (added.length > 0) {
      added.forEach((badge) => known.add(badge));
      setFresh((current) => [...current, ...added]);
    }
  }, [me.honors.badges]);

  if (fresh.length === 0) {
    return null;
  }
  return (
    <div className="card badge-notice" role="status">
      <strong>Nova insígnia!</strong> {fresh.map((badge) => badgeLabel[badge].name).join(", ")}
      <button type="button" className="link-button" onClick={() => setFresh([])}>
        Fechar
      </button>
    </div>
  );
}
