import { useEffect, useRef, useState } from "react";

/**
 * Janela "Subiu de nível" (Docs/06, T6): nível antigo → novo, parabéns e
 * Continuar. Vale para qualquer ganho de XP (trabalho, guerra, missão).
 */
export function LevelUpDialog({ from, to, onClose }: { from: number; to: number; onClose: () => void }) {
  const buttonRef = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    buttonRef.current?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);
  return (
    <div className="frame-drawer-backdrop frame-center" onClick={onClose}>
      <div
        className="frame-levelup"
        role="dialog"
        aria-modal="true"
        aria-labelledby="levelup-title"
        onClick={(event) => event.stopPropagation()}
      >
        <h2 id="levelup-title">Subiu de nível!</h2>
        <p className="frame-levelup-levels" aria-label={`Do nível ${from} para o nível ${to}`}>
          <span>{from}</span>
          <span aria-hidden>→</span>
          <strong>{to}</strong>
        </p>
        <p>Parabéns! Cada nível aumenta a sua renda no trabalho.</p>
        <button ref={buttonRef} type="button" className="frame-action accent" onClick={onClose}>
          Continuar
        </button>
      </div>
    </div>
  );
}

/**
 * Acompanha o nível do jogador: quando ele sobe depois da primeira carga,
 * devolve de que nível para qual. A primeira carga só guarda o nível.
 */
export function useLevelUp(level: number | null | undefined) {
  const seen = useRef<number | null>(null);
  const [levelUp, setLevelUp] = useState<{ from: number; to: number } | null>(null);
  useEffect(() => {
    if (level == null) {
      return;
    }
    if (seen.current != null && level > seen.current) {
      const from = seen.current;
      setLevelUp((open) => ({ from: open?.from ?? from, to: level }));
    }
    seen.current = level;
  }, [level]);
  return { levelUp, closeLevelUp: () => setLevelUp(null) };
}
