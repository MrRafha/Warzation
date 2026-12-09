import type { ApiClient } from "../../lib/apiClient";

/**
 * Fundação de país (design/telas/escuro/FundacaoPais, FundacaoPC). Backend
 * ainda por fazer; ver design/README.md, "Endpoints que o frontend já usa".
 */
export type FoundationRequirement = { label: string; detail: string; done: boolean };
export type Founder = { accountId: string; name: string; level: number };

export type FoundationView = {
  id: string;
  countryName: string;
  province: { id: string; name: string };
  openedBy: { accountId: string; name: string };
  endsAt: string;
  requirements: FoundationRequirement[];
  founders: Founder[];
  slots: number;
  minLevel: number;
  /** O que falta no tesouro, em texto ("R$ 60.000 e 200 couro"); nulo quando completo. */
  treasuryMissing: string | null;
  iAmFounder: boolean;
};

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/foundations`;
const id = () => crypto.randomUUID();

/** Projeto de fundação na província onde o jogador está (204/404 quando não há). */
export const getFoundationHere = (api: ApiClient, w: string) => api.get<FoundationView | null>(`${base(w)}/here`);
export const openFoundation = (api: ApiClient, w: string, countryName: string) =>
  api.post<FoundationView>(base(w), { commandId: id(), countryName });
export const joinFoundation = (api: ApiClient, w: string, f: string) =>
  api.post<FoundationView>(`${base(w)}/${encodeURIComponent(f)}/join`, { commandId: id() });
export const donateFoundation = (api: ApiClient, w: string, f: string, money: number) =>
  api.post<FoundationView>(`${base(w)}/${encodeURIComponent(f)}/donate`, { commandId: id(), money });
export const inviteFounder = (api: ApiClient, w: string, f: string, accountId: string) =>
  api.post<FoundationView>(`${base(w)}/${encodeURIComponent(f)}/invite`, { commandId: id(), accountId });
