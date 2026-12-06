import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { AccountView, PlayerView, WorldCommandResult, WorldMapView, WorldView } from "./types";

const world = (worldId: string) => `/api/v1/worlds/${encodeURIComponent(worldId)}`;

export function getAccount(api: ApiClient): Promise<AccountView> {
  return api.get<AccountView>("/api/v1/accounts/me");
}

export function listWorlds(api: ApiClient): Promise<WorldView[]> {
  return api.get<WorldView[]>("/api/v1/worlds");
}

export function getWorld(api: ApiClient, worldId: string): Promise<WorldView> {
  return api.get<WorldView>(world(worldId));
}

export function getWorldMap(api: ApiClient, worldId: string): Promise<WorldMapView> {
  return api.get<WorldMapView>(`${world(worldId)}/map`);
}

export function getMe(api: ApiClient, worldId: string): Promise<PlayerView> {
  return api.get<PlayerView>(`${world(worldId)}/me`);
}

/** Cada ação gera um commandId novo; reenviar o mesmo id não repete o efeito no servidor. */
export function createWorld(api: ApiClient, scenarioId: string, name?: string): Promise<WorldCommandResult> {
  return api.post<WorldCommandResult>("/api/v1/worlds", {
    commandId: newId(),
    scenarioId,
    ...(name?.trim() ? { name: name.trim() } : {}),
  });
}

export function joinWorld(api: ApiClient, worldId: string, countryId: string): Promise<WorldCommandResult> {
  return api.post<WorldCommandResult>(`${world(worldId)}/join`, { commandId: newId(), countryId });
}

export function leaveWorld(api: ApiClient, worldId: string): Promise<WorldCommandResult> {
  return api.post<WorldCommandResult>(`${world(worldId)}/leave`, { commandId: newId() });
}
