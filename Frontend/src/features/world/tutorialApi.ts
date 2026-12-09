import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "./types";

/**
 * Nome e foto do jogador: POST /me/name (de graça antes da classe, depois
 * custa diamantes) e POST /me/photo (data URL já reduzida, a cada 2 dias).
 */
const me = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me`;

export const renamePlayer = (api: ApiClient, w: string, name: string) =>
  api.post<{ player: PlayerView }>(`${me(w)}/name`, { commandId: crypto.randomUUID(), name });

/** Foto em data URL, já reduzida por shrinkPhoto. */
export const uploadPhoto = (api: ApiClient, w: string, dataUrl: string) =>
  api.post<{ player: PlayerView }>(`${me(w)}/photo`, { commandId: crypto.randomUUID(), image: dataUrl });
