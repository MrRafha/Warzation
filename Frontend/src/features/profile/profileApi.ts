import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { FoundPlayer, HistoryKind, HistoryView, PlayerProfileView, ProfileResult } from "./types";

const players = (worldId: string) => `/api/v1/worlds/${encodeURIComponent(worldId)}/players`;

export const getProfile = (api: ApiClient, w: string, accountId: string) =>
  api.get<PlayerProfileView>(`${players(w)}/${encodeURIComponent(accountId)}`);
export const searchPlayers = (api: ApiClient, w: string, name: string) =>
  api.get<FoundPlayer[]>(`${players(w)}?name=${encodeURIComponent(name)}`);
export const getHistory = (api: ApiClient, w: string, accountId: string, kind: HistoryKind) =>
  api.get<HistoryView>(`${players(w)}/${encodeURIComponent(accountId)}/history/${kind}`);
export const blockPlayer = (api: ApiClient, w: string, accountId: string, blocked: boolean) =>
  api.post<ProfileResult>(`${players(w)}/${encodeURIComponent(accountId)}/block`, { commandId: newId(), blocked });
export const askTelegram = (api: ApiClient, w: string, accountId: string) =>
  api.post<unknown>(`${players(w)}/${encodeURIComponent(accountId)}/telegram`, { commandId: newId() });
export const saveProfileSettings = (
  api: ApiClient,
  w: string,
  settings: { bio: string; telegram: string; showPartyPrefix: boolean },
) =>
  api.post<ProfileResult>(`/api/v1/worlds/${encodeURIComponent(w)}/me/profile-settings`, {
    commandId: newId(),
    ...settings,
  });
