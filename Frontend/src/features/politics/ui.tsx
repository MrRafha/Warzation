import { useEffect, useState, type ReactNode } from "react";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";

/** Relógio de traço que acompanha os prazos. */
function ClockIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" strokeLinecap="round" />
    </svg>
  );
}

/**
 * Tempo que falta até {@code at} ("5 h 40 min"), em âmbar; depois do prazo
 * mostra {@code doneLabel} em cinza. O servidor é quem decide: isto só anima.
 */
export function Deadline({ at, prefix, doneLabel = "encerrado" }: { at: string; prefix?: string; doneLabel?: string }) {
  const now = useNow();
  const left = secondsUntil(at, now) ?? 0;
  if (left <= 0) {
    return <span className="pol-deadline done">{doneLabel}</span>;
  }
  return (
    <span className="pol-deadline">
      <ClockIcon />
      {prefix ? `${prefix} ` : ""}
      {formatDuration(left)}
    </span>
  );
}

/** Quadradinho da cor do partido seguido do nome ou sigla. */
export function PartyTag({ color, children }: { color: string | undefined; children: ReactNode }) {
  return (
    <span className="pol-party-tag">
      <span className="pol-swatch" style={{ background: color ?? "var(--line-strong)" }} aria-hidden="true" />
      {children}
    </span>
  );
}

/** Nível de 0 a {@code max} em segmentos; a obra em curso aparece contornada. */
export function LevelSegments({ level, max, building }: { level: number; max: number; building: boolean }) {
  return (
    <span className="pol-segments" aria-hidden="true">
      {Array.from({ length: max }, (_, index) => (
        <span
          key={index}
          className={index < level ? "built" : building && index === level ? "building" : undefined}
        />
      ))}
    </span>
  );
}

/** Data e hora curtas, no fuso de quem joga: "07/12, 21:00". */
export function shortTime(iso: string): string {
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(iso));
}

/** Largura de desktop (a partir de 1024 px, como o .pol-layout); falso onde não há matchMedia, como no jsdom. */
export function useIsDesktop(): boolean {
  const query = "(min-width: 1024px)";
  const supported = typeof window !== "undefined" && typeof window.matchMedia === "function";
  const [desktop, setDesktop] = useState(() => supported && window.matchMedia(query).matches);
  useEffect(() => {
    if (!supported) {
      return;
    }
    const list = window.matchMedia(query);
    const onChange = () => setDesktop(list.matches);
    list.addEventListener("change", onChange);
    return () => list.removeEventListener("change", onChange);
  }, [supported]);
  return desktop;
}

/** Andamento de algo que vai de {@code startedAt} a {@code endsAt}: trilho em âmbar e a porcentagem escrita. */
export function TimeProgress({ startedAt, endsAt, label }: { startedAt: string; endsAt: string; label: string }) {
  const now = useNow();
  const start = Date.parse(startedAt);
  const total = Date.parse(endsAt) - start;
  const percent = total <= 0 ? 100 : Math.min(100, Math.max(0, Math.floor(((now - start) / total) * 100)));
  return (
    <div className="pol-actions">
      <div
        className="pol-track pol-grow"
        role="progressbar"
        aria-label={label}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={percent}
      >
        <span style={{ width: `${percent}%`, background: "var(--pol-warn)" }} />
      </div>
      <span className="pol-small">{percent}%</span>
    </div>
  );
}
