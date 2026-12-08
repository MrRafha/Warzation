import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { WorldCommandResult, WorldView } from "../world/types";

/** Rotas do admin (`/api/v1/admin`); todas pedem o cabeçalho `X-Admin-Token`. */
const ADMIN = "/api/v1/admin";
const STORAGE_KEY = "warzation.adminToken";

export type ScenarioSummary = { id: string; name: string; provinces: number };

export type AdminPlayer = {
  accountId: string;
  name: string;
  countryId: string;
  provinceId: string;
  level: number;
  money: number;
  diamonds: number;
  joinedAt: string;
  lastSeenAt: string | null;
  /** Preenchido quando o jogador saiu do mundo. */
  leftAt: string | null;
};

export type EventWarInput = {
  name: string;
  attackLabel: string;
  defenseLabel: string;
  hours?: number;
  xpMultiplier?: number;
  prizeMoney?: number;
};

export type EventWarOpened = {
  warId: string;
  name: string;
  attackLabel: string;
  defenseLabel: string;
  startsAt: string;
  endsAt: string;
  xpMultiplier: number;
  prizeMoney: number;
};

/** O token fica só nesta aba (sessionStorage): fechar a aba esquece. */
export function readAdminToken(): string | null {
  try {
    return sessionStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

export function storeAdminToken(token: string | null) {
  try {
    if (token) {
      sessionStorage.setItem(STORAGE_KEY, token);
    } else {
      sessionStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // sem sessionStorage, o token vale só enquanto a tela estiver aberta
  }
}

const auth = (token: string) => ({ headers: { "X-Admin-Token": token } });
const world = (worldId: string) => `${ADMIN}/worlds/${encodeURIComponent(worldId)}`;

export function listScenarios(api: ApiClient): Promise<ScenarioSummary[]> {
  return api.get<ScenarioSummary[]>("/api/v1/scenarios");
}

/** Também serve para conferir o token: com token errado, responde 401. */
export function listAdminWorlds(api: ApiClient, token: string): Promise<WorldView[]> {
  return api.get<WorldView[]>(`${ADMIN}/worlds`, auth(token));
}

export function openWorld(api: ApiClient, token: string, scenarioId: string, name: string) {
  return api.post<WorldCommandResult>(
    `${ADMIN}/worlds`,
    { commandId: newId(), scenarioId, name: name.trim() || undefined },
    auth(token),
  );
}

export function listWorldPlayers(api: ApiClient, token: string, worldId: string): Promise<AdminPlayer[]> {
  return api.get<AdminPlayer[]>(`${world(worldId)}/players`, auth(token));
}

export function finishWorld(api: ApiClient, token: string, worldId: string): Promise<WorldView> {
  return api.post<WorldView>(`${world(worldId)}/finish`, {}, auth(token));
}

export function openEventWar(
  api: ApiClient,
  token: string,
  worldId: string,
  input: EventWarInput,
): Promise<EventWarOpened> {
  return api.post<EventWarOpened>(`${world(worldId)}/event-wars`, input, auth(token));
}
