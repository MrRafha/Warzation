import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "./types";

/**
 * Perfil do primeiro acesso (backend ainda por fazer; ver design/README.md,
 * "Endpoints que o frontend já usa"). Se o servidor ainda não tiver a rota,
 * o tutorial segue sem salvar nome e foto.
 */
const me = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me`;

export const renamePlayer = (api: ApiClient, w: string, name: string) =>
  api.post<{ player: PlayerView }>(`${me(w)}/name`, { commandId: crypto.randomUUID(), name });

/** Foto em data URL (JPG ou PNG, até 2 MB). */
export const uploadPhoto = (api: ApiClient, w: string, dataUrl: string) =>
  api.post<{ player: PlayerView }>(`${me(w)}/photo`, { commandId: crypto.randomUUID(), image: dataUrl });
