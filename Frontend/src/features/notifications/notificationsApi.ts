import type { ApiClient } from "../../lib/apiClient";

/**
 * Notificações do jogador (backend ainda por fazer; ver design/README.md,
 * "Endpoints que o frontend já usa").
 */
export type NotificationKind =
  | "GUERRA"
  | "MENSAGEM"
  | "DINHEIRO"
  | "LEI"
  | "MISSAO"
  | "LEILAO"
  | "IMPRENSA"
  | "PARTIDO";

/** Para onde o botão da notificação leva (uma tela do jogo). */
export type NotificationTarget =
  | { screen: "guerras" | "negocios" | "imprensa" | "perfil" | "inicio" }
  | { screen: "missoes" | "leiloes" | "mensagens" | "parlamento" | "partido" | "historico" | "mercado" };

export type NotificationItem = {
  id: string;
  kind: NotificationKind;
  title: string;
  body: string;
  at: string;
  read: boolean;
  /** Texto do botão de ação, se houver. */
  action?: string | null;
  target?: NotificationTarget | null;
};

export type NotificationsView = { items: NotificationItem[]; unread: number };

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me/notifications`;

export const getNotifications = (api: ApiClient, w: string) => api.get<NotificationsView>(base(w));
export const markAllRead = (api: ApiClient, w: string) => api.post<NotificationsView>(`${base(w)}/read-all`, {});
export const markRead = (api: ApiClient, w: string, id: string) =>
  api.post<NotificationsView>(`${base(w)}/${encodeURIComponent(id)}/read`, {});
