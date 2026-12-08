import { ApiError } from "../../lib/apiClient";
import type { WorldView } from "../world/types";

export const isLive = (world: WorldView) => world.status === "OPEN" || world.status === "RUNNING";
export const when = (iso: string | null) => (iso ? new Date(iso).toLocaleString("pt-BR") : "—");
export const messageOf = (caught: unknown) => (caught instanceof ApiError ? caught.message : "Erro inesperado");
