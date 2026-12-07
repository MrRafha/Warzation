import { useEffect, useState } from "react";

/** Relógio do cliente para os contadores; só anima, quem decide é o servidor. */
export function useNow(intervalMs = 1_000): number {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), intervalMs);
    return () => clearInterval(timer);
  }, [intervalMs]);
  return now;
}

/** Segundos que faltam até {@code iso}; nulo sem prazo, zero se já passou. */
export function secondsUntil(iso: string | null | undefined, now: number): number | null {
  if (!iso) {
    return null;
  }
  return Math.max(0, Math.ceil((Date.parse(iso) - now) / 1_000));
}

/** "45 s", "3 min 05 s", "2 h 05 min", "3 d 4 h". */
export function formatDuration(totalSeconds: number): string {
  const seconds = Math.max(0, Math.round(totalSeconds));
  const days = Math.floor(seconds / 86_400);
  const hours = Math.floor((seconds % 86_400) / 3_600);
  const minutes = Math.floor((seconds % 3_600) / 60);
  const rest = seconds % 60;
  if (days > 0) {
    return hours > 0 ? `${days} d ${hours} h` : `${days} d`;
  }
  if (hours > 0) {
    return `${hours} h ${String(minutes).padStart(2, "0")} min`;
  }
  if (minutes > 0) {
    return `${minutes} min ${String(rest).padStart(2, "0")} s`;
  }
  return `${rest} s`;
}

/**
 * Chama {@code onDue} uma vez quando o prazo passa, para o cliente pedir o
 * estado de novo ao servidor (Docs/05, seção 6).
 */
export function useDeadline(iso: string | null | undefined, onDue: () => void) {
  useEffect(() => {
    if (!iso) {
      return;
    }
    const wait = Math.max(0, Date.parse(iso) - Date.now()) + 250;
    const timer = setTimeout(onDue, wait);
    return () => clearTimeout(timer);
  }, [iso, onDue]);
}
