import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { getHome, type HomeView } from "./homeApi";

/** "agora", "há 5 min", "há 3 h", "há 2 dias". */
export function ago(iso: string, now = Date.now()): string {
  const minutes = Math.floor((now - new Date(iso).getTime()) / 60_000);
  if (minutes < 1) {
    return "agora";
  }
  if (minutes < 60) {
    return `há ${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return `há ${hours} h`;
  }
  const days = Math.floor(hours / 24);
  return days === 1 ? "há 1 dia" : `há ${days} dias`;
}

/** Carrega os dados do Início uma vez por abertura da tela. */
export function useHome(api: ApiClient, worldId: string): HomeView | null {
  const [home, setHome] = useState<HomeView | null>(null);
  useEffect(() => {
    getHome(api, worldId).then(
      (view) => setHome(view && view.rank && view.stats && Array.isArray(view.news) ? view : null),
      () => setHome(null),
    );
  }, [api, worldId]);
  return home;
}
