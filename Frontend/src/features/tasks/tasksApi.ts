import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";

export type DailyTask = {
  key: string;
  kind: "TRABALHO" | "GUERRA" | "IMPRENSA";
  goal: number;
  progress: number;
  money: number;
  xp: number;
  diamonds: number;
  minLevel: number;
  done: boolean;
  claimed: boolean;
  problem: string | null;
};

export type StarterTask = {
  step: number;
  total: number;
  key: "TRABALHAR" | "OPERACAO" | "PARTIDO" | "EXPLORAR" | "ARTIGO" | "HABILIDADE";
  money: number;
  diamonds: number;
  explored: string[];
};

export type TasksView = {
  daily: DailyTask[];
  resetsAt: string;
  starter: StarterTask | null;
  starterJustDone: string[];
  xp24h: number;
  xpHistory: { source: string; amount: number; at: string }[];
};

export type ExplorePage = "MAPA" | "PARLAMENTO" | "ELEICOES";

export const DAILY_NAMES: Record<string, string> = {
  TRABALHAR_1: "Trabalhar numa fábrica",
  TRABALHAR_3: "Trabalhador dedicado",
  TRABALHAR_5: "Máquina de produção",
  GUERRA: "Entrar numa guerra",
  LEITOR: "Leitor de imprensa",
};

export const STARTER_TEXT: Record<StarterTask["key"], string> = {
  TRABALHAR: "Trabalhe numa fábrica da sua província (Negócios).",
  OPERACAO: "Entre na operação militar da sua província (Guerras).",
  PARTIDO: "Entre num partido ou funde o seu (menu ☰ › Partido).",
  EXPLORAR: "Abra o mapa, o parlamento e as eleições (menu ☰).",
  ARTIGO: "Publique o seu primeiro artigo (Imprensa).",
  HABILIDADE: "Comece a subir uma habilidade (menu ☰ › Habilidades).",
};

export const XP_SOURCES: Record<string, string> = { TRABALHO: "trabalho", GUERRA: "guerra", MISSAO: "missão" };

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/tasks`;

export const getTasks = (api: ApiClient, w: string) => api.get<TasksView>(base(w));
export const claimTask = (api: ApiClient, w: string, key: string) =>
  api.post<{ status: "APPLIED" | "DUPLICATE"; tasks: TasksView }>(`${base(w)}/claim`, { commandId: newId(), key });

/** Marca a tela como vista para a tarefa de explorar; erro não importa. */
export function markExplored(api: ApiClient, w: string, page: ExplorePage) {
  try {
    void api.post<TasksView>(`${base(w)}/explore`, { page }).catch(() => undefined);
  } catch {
    // Sem post (testes antigos) ou sem rede: a tarefa só não avança agora.
  }
}
