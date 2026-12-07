import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type {
  BillCommandResult,
  BillsView,
  CabinetRole,
  Citizen,
  ElectionKind,
  NobleRank,
  PartyBuilding,
  PartyCommandResult,
  PartyRole,
  PartySummary,
  PartyView,
  PoliticsView,
  Proposal,
  VisaResult,
  VisasView,
  VoteResult,
} from "./types";

const world = (worldId: string) => `/api/v1/worlds/${encodeURIComponent(worldId)}`;
const country = (w: string, c: string) => `${world(w)}/countries/${encodeURIComponent(c)}`;
const party = (w: string, p: string) => `${world(w)}/parties/${encodeURIComponent(p)}`;

/** Todo comando leva um commandId novo; reenviar o mesmo id não repete o efeito no servidor. */
const command = (body: Record<string, unknown> = {}) => ({ commandId: newId(), ...body });

// Vistos (Docs/01, seção 8.8)
export const getVisas = (api: ApiClient, w: string, c: string) => api.get<VisasView>(`${country(w, c)}/visas`);
export const requestVisa = (api: ApiClient, w: string, c: string) =>
  api.post<VisaResult>(`${country(w, c)}/visas`, command());
export const decideVisa = (
  api: ApiClient,
  w: string,
  c: string,
  accountId: string,
  decision: "approve" | "refuse" | "revoke",
) => api.post<VisaResult>(`${country(w, c)}/visas/${encodeURIComponent(accountId)}/${decision}`, command());

// País, eleição e gabinete
export const getPolitics = (api: ApiClient, w: string, c: string) => api.get<PoliticsView>(`${country(w, c)}/politics`);
export const getCitizens = (api: ApiClient, w: string, c: string) => api.get<Citizen[]>(`${country(w, c)}/citizens`);
export const vote = (api: ApiClient, w: string, c: string, kind: ElectionKind, partyId: string) =>
  api.post<VoteResult>(`${country(w, c)}/vote`, command({ kind, partyId }));
export const appointMinister = (api: ApiClient, w: string, c: string, role: CabinetRole, accountId: string | null) =>
  api.post<VoteResult>(`${country(w, c)}/cabinet/${role}`, command({ accountId }));
export const resignCabinet = (api: ApiClient, w: string, c: string) =>
  api.post<VoteResult>(`${country(w, c)}/cabinet/resign`, command());
export const appointGovernor = (api: ApiClient, w: string, c: string, provinceId: string, accountId: string | null) =>
  api.post<VoteResult>(`${country(w, c)}/governors/${encodeURIComponent(provinceId)}`, command({ accountId }));
export const answerAcademic = (api: ApiClient, w: string, c: string, accountId: string, approve: boolean) =>
  api.post<VoteResult>(`${country(w, c)}/academic/${encodeURIComponent(accountId)}`, command({ approve }));

// Leis
export const getBills = (api: ApiClient, w: string, c: string) => api.get<BillsView>(`${country(w, c)}/bills`);
export const proposeBill = (api: ApiClient, w: string, c: string, proposal: Proposal) =>
  api.post<BillCommandResult>(`${country(w, c)}/bills`, command(proposal));
export const voteBill = (api: ApiClient, w: string, c: string, billId: string, approve: boolean) =>
  api.post<BillCommandResult>(`${country(w, c)}/bills/${encodeURIComponent(billId)}/vote`, command({ approve }));
export const appointPrimeMinister = (api: ApiClient, w: string, c: string, accountId: string) =>
  api.post<VoteResult>(`${country(w, c)}/prime-minister`, command({ accountId }));

export const grantTitle = (api: ApiClient, w: string, c: string, accountId: string, rank: NobleRank | null) =>
  api.post<VoteResult>(`${country(w, c)}/titles`, command({ accountId, rank }));

export const returnBill = (api: ApiClient, w: string, c: string, billId: string) =>
  api.post<BillCommandResult>(`${country(w, c)}/bills/${encodeURIComponent(billId)}/return`, command());

export const vetoBill = (api: ApiClient, w: string, c: string, billId: string) =>
  api.post<BillCommandResult>(`${country(w, c)}/bills/${encodeURIComponent(billId)}/veto`, command());
export const withdrawBill = (api: ApiClient, w: string, c: string, billId: string) =>
  api.post<BillCommandResult>(`${country(w, c)}/bills/${encodeURIComponent(billId)}/withdraw`, command());

// Partidos
export const listParties = (api: ApiClient, w: string, countryId?: string) =>
  api.get<PartySummary[]>(`${world(w)}/parties${countryId ? `?country=${encodeURIComponent(countryId)}` : ""}`);
export const getParty = (api: ApiClient, w: string, p: string) => api.get<PartyView>(party(w, p));
export const foundParty = (api: ApiClient, w: string, name: string) =>
  api.post<PartyCommandResult>(`${world(w)}/parties`, command({ name }));
export const joinParty = (api: ApiClient, w: string, p: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/join`, command());
export const leaveParty = (api: ApiClient, w: string, p: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/leave`, command());
export const answerRequest = (api: ApiClient, w: string, p: string, accountId: string, approve: boolean) =>
  api.post<PartyCommandResult>(`${party(w, p)}/requests`, command({ accountId, approve }));
export const kickMember = (api: ApiClient, w: string, p: string, accountId: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/kick`, command({ accountId }));
export const setRole = (api: ApiClient, w: string, p: string, accountId: string, role: PartyRole) =>
  api.post<PartyCommandResult>(`${party(w, p)}/roles`, command({ accountId, role }));
export const transferLeadership = (api: ApiClient, w: string, p: string, accountId: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/leader`, command({ accountId }));
export const configureParty = (
  api: ApiClient,
  w: string,
  p: string,
  settings: { openAccess: boolean; acronym?: string | null; manifesto?: string | null; ideology?: string | null },
) => api.post<PartyCommandResult>(`${party(w, p)}/settings`, command(settings));
export const setSalaries = (api: ApiClient, w: string, p: string, salaries: Partial<Record<PartyRole, number>>) =>
  api.post<PartyCommandResult>(`${party(w, p)}/salaries`, command({ salaries }));
export const buildParty = (api: ApiClient, w: string, p: string, building: PartyBuilding) =>
  api.post<PartyCommandResult>(`${party(w, p)}/buildings`, command({ building }));
export const moveHq = (api: ApiClient, w: string, p: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/hq`, command());
export const donateParty = (api: ApiClient, w: string, p: string, amount: number) =>
  api.post<PartyCommandResult>(`${party(w, p)}/donate`, command({ amount }));
export const withdrawParty = (api: ApiClient, w: string, p: string, amount: number) =>
  api.post<PartyCommandResult>(`${party(w, p)}/withdraw`, command({ amount }));
export const dissolveParty = (api: ApiClient, w: string, p: string) =>
  api.post<PartyCommandResult>(`${party(w, p)}/dissolve`, command());
