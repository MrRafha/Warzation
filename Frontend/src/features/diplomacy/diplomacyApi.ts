import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";

export type EmbargoItem = { countryId: string; countryName: string; since: string };
export type EmbargoesView = {
  countryId: string;
  countryName: string;
  imposed: EmbargoItem[];
  received: EmbargoItem[];
  canManage: boolean;
  targets: { countryId: string; countryName: string }[];
};
export type EmbargoAction = "IMPOR" | "TIRAR";

export type TransferLine = {
  id: string;
  fromId: string;
  fromName: string | null;
  toId: string;
  toName: string | null;
  amount: number;
  at: string;
  sent: boolean;
};
export type TransfersView = {
  money: number;
  minLevel: number;
  min: number;
  max: number;
  hours: number;
  problem: string | null;
  history: TransferLine[];
};

const country = (w: string, c: string) =>
  `/api/v1/worlds/${encodeURIComponent(w)}/countries/${encodeURIComponent(c)}/embargoes`;
const transfers = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me/transfers`;

export const getEmbargoes = (api: ApiClient, w: string, c: string) => api.get<EmbargoesView>(country(w, c));
export const actEmbargo = (api: ApiClient, w: string, c: string, targetCountryId: string, action: EmbargoAction) =>
  api.post<{ status: string; embargoes: EmbargoesView }>(country(w, c), {
    commandId: newId(),
    targetCountryId,
    action,
  });
export const getTransfers = (api: ApiClient, w: string) => api.get<TransfersView>(transfers(w));
export const sendMoney = (api: ApiClient, w: string, toAccountId: string, amount: number) =>
  api.post<{ status: string; transfers: TransfersView }>(transfers(w), { commandId: newId(), toAccountId, amount });
