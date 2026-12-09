import { useEffect, useRef, useState } from "react";
import type { BadgeCategory, BadgeName, PlayerView } from "../world/types";
import { badgeCategoryLabel, badgeLabel, number } from "./format";

const CATEGORIES: BadgeCategory[] = ["SOCIAL", "ECONOMIA", "POLITICA", "GUERRA"];

/** Cartão de insígnias do perfil: total, divisão por categoria e a lista (Docs/05, 4.17). */
export function BadgesCard({ honors }: { honors: PlayerView["honors"] }) {
  const earned = honors.badges;
  return (
    <section className="prof-badges" aria-label="Insígnias">
      <h3 className="lbl">Insígnias · {earned.length}</h3>
      <p className="sm mut">
        {CATEGORIES.map((category) => {
          const count = earned.filter((b) => b.category === category).length;
          return `${badgeCategoryLabel[category]} ${count}`;
        }).join(" · ")}
        {` · Vitórias ${number.format(honors.warWins)}`}
      </p>
      {earned.length === 0 ? (
        <p className="sm mut">Nenhuma ainda.</p>
      ) : (
        <ul className="prof-badge-list" aria-label="Insígnias ganhas">
          {earned.map((b) => (
            <li key={b.badge} title={badgeLabel[b.badge].how} className={`badge-${b.category.toLowerCase()}`}>
              <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" focusable="false">
                <path d="M12 3l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.4 6.8 19.1l1-5.8L3.5 9.2l5.9-.9z" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinejoin="round" />
              </svg>
              <span>
                <span>{badgeLabel[b.badge].name}</span>{" "}
                <span className="sm mut">{new Date(b.earnedAt).toLocaleDateString("pt-BR")}</span>
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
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
