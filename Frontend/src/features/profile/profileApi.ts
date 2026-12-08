import type { ApiClient } from "../../lib/apiClient";
import type { FoundPlayer, PlayerProfileView } from "./types";

const players = (worldId: string) => `/api/v1/worlds/${encodeURIComponent(worldId)}/players`;

export const getProfile = (api: ApiClient, w: string, accountId: string) =>
  api.get<PlayerProfileView>(`${players(w)}/${encodeURIComponent(accountId)}`);
export const searchPlayers = (api: ApiClient, w: string, name: string) =>
  api.get<FoundPlayer[]>(`${players(w)}?name=${encodeURIComponent(name)}`);
