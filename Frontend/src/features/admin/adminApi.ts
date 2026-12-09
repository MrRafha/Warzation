import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { WorldCommandResult, WorldView } from "../world/types";

/** Rotas do admin (`/api/v1/admin`); todas pedem o cabeçalho `X-Admin-Token`. */
const ADMIN = "/api/v1/admin";
const STORAGE_KEY = "warzation.adminToken";

export type ScenarioSummary = { id: string; name: string; provinces: number };

export type AdminPlayer = {
  accountId: string;
  name: string;
  countryId: string;
  provinceId: string;
  level: number;
  money: number;
  diamonds: number;
  joinedAt: string;
  lastSeenAt: string | null;
  /** Preenchido quando o jogador saiu do mundo. */
  leftAt: string | null;
  /** Conta banida pelo admin: não entra em mundo nenhum. */
  banned: boolean;
};

export type EventWarInput = {
  name: string;
  attackLabel: string;
  defenseLabel: string;
  hours?: number;
  xpMultiplier?: number;
  prizeMoney?: number;
};

export type EventWarOpened = {
  warId: string;
  name: string;
  attackLabel: string;
  defenseLabel: string;
  startsAt: string;
  endsAt: string;
  xpMultiplier: number;
  prizeMoney: number;
};

/** O token fica só nesta aba (sessionStorage): fechar a aba esquece. */
export function readAdminToken(): string | null {
  try {
    return sessionStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

export function storeAdminToken(token: string | null) {
  try {
    if (token) {
      sessionStorage.setItem(STORAGE_KEY, token);
    } else {
      sessionStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // sem sessionStorage, o token vale só enquanto a tela estiver aberta
  }
}

const auth = (token: string) => ({ headers: { "X-Admin-Token": token } });
const world = (worldId: string) => `${ADMIN}/worlds/${encodeURIComponent(worldId)}`;

export function listScenarios(api: ApiClient): Promise<ScenarioSummary[]> {
  return api.get<ScenarioSummary[]>("/api/v1/scenarios");
}

/** Também serve para conferir o token: com token errado, responde 401. */
export function listAdminWorlds(api: ApiClient, token: string): Promise<WorldView[]> {
  return api.get<WorldView[]>(`${ADMIN}/worlds`, auth(token));
}

export function openWorld(api: ApiClient, token: string, scenarioId: string, name: string) {
  return api.post<WorldCommandResult>(
    `${ADMIN}/worlds`,
    { commandId: newId(), scenarioId, name: name.trim() || undefined },
    auth(token),
  );
}

export function listWorldPlayers(api: ApiClient, token: string, worldId: string): Promise<AdminPlayer[]> {
  return api.get<AdminPlayer[]>(`${world(worldId)}/players`, auth(token));
}

export function finishWorld(api: ApiClient, token: string, worldId: string): Promise<WorldView> {
  return api.post<WorldView>(`${world(worldId)}/finish`, {}, auth(token));
}

export function openEventWar(
  api: ApiClient,
  token: string,
  worldId: string,
  input: EventWarInput,
): Promise<EventWarOpened> {
  return api.post<EventWarOpened>(`${world(worldId)}/event-wars`, input, auth(token));
}

/** Parte de um todo; `percent` é nulo quando o grupo está vazio. */
export type Rate = { total: number; count: number; percent: number | null };

/** Métricas de linha de base do portão da A5 (Docs/06, seção 8, parte 2). */
export type Metrics = {
  worldId: string;
  worldName: string;
  takenAt: string;
  players: { joined: number; inWorld: number; activeToday: number; activeLast7Days: number };
  retention: { d1: Rate; d7: Rate; d30: Rate };
  newcomersWithOffice: Rate;
  damage: { fighters: number; top10Average: number; median: number; ratio: number | null };
  warXpTotal: number;
  warXpPerPlayer: number | null;
  wars: { closed: number; conquestsClosed: number; conquestsWithoutAttackers: number; revoltsWon: number };
  happiness: { allCountries: number | null; countriesAtWar: number; atWar: number | null };
  power: { countriesWithHead: number; distinctParties: number };
};

export type MetricsSnapshot = { takenOn: string; takenAt: string; data: Metrics };

export function getMetrics(api: ApiClient, token: string, worldId: string): Promise<Metrics> {
  return api.get<Metrics>(`${world(worldId)}/metrics`, auth(token));
}

export function getMetricsHistory(api: ApiClient, token: string, worldId: string): Promise<MetricsSnapshot[]> {
  return api.get<MetricsSnapshot[]>(`${world(worldId)}/metrics/history`, auth(token));
}

export function saveMetrics(api: ApiClient, token: string, worldId: string): Promise<MetricsSnapshot> {
  return api.post<MetricsSnapshot>(`${world(worldId)}/metrics/snapshot`, {}, auth(token));
}

/** Executa uma chamada do admin com o token da aba (o painel trata o 401). */
export type AdminCall = <T>(run: (token: string) => Promise<T>) => Promise<T>;

export type Ban = { accountId: string; name: string; bannedAt: string; reason: string | null };

export type ChatLine = {
  id: string;
  /** País do chat; nulo quando a mensagem é do chat de uma guerra. */
  countryId: string | null;
  authorId: string;
  authorName: string;
  body: string;
  postedAt: string;
  reports: number;
  /** Guerra do chat; nulo no chat de país. */
  warId?: string | null;
};

export type ArticleLine = {
  id: string;
  authorId: string;
  authorName: string;
  language: string;
  title: string;
  excerpt: string;
  createdAt: string;
  inNewspaper: boolean;
  comments: number;
};

const account = (accountId: string) => `${ADMIN}/accounts/${encodeURIComponent(accountId)}`;

/** Expulsa do mundo (pode voltar); devolve a lista de jogadores. */
export function kickPlayer(api: ApiClient, token: string, worldId: string, accountId: string) {
  return api.post<AdminPlayer[]>(`${world(worldId)}/players/${encodeURIComponent(accountId)}/kick`, {}, auth(token));
}

export function banAccount(api: ApiClient, token: string, accountId: string, reason: string): Promise<Ban> {
  return api.post<Ban>(`${account(accountId)}/ban`, { reason: reason.trim() || undefined }, auth(token));
}

export function unbanAccount(api: ApiClient, token: string, accountId: string): Promise<Ban[]> {
  return api.post<Ban[]>(`${account(accountId)}/unban`, {}, auth(token));
}

export function listBans(api: ApiClient, token: string): Promise<Ban[]> {
  return api.get<Ban[]>(`${ADMIN}/bans`, auth(token));
}

export function listChat(api: ApiClient, token: string, worldId: string): Promise<ChatLine[]> {
  return api.get<ChatLine[]>(`${world(worldId)}/chat`, auth(token));
}

export function removeChat(api: ApiClient, token: string, worldId: string, messageId: string) {
  return api.post<ChatLine[]>(`${world(worldId)}/chat/${encodeURIComponent(messageId)}/remove`, {}, auth(token));
}

export function listArticles(api: ApiClient, token: string, worldId: string): Promise<ArticleLine[]> {
  return api.get<ArticleLine[]>(`${world(worldId)}/articles`, auth(token));
}

export function deleteArticle(api: ApiClient, token: string, worldId: string, articleId: string) {
  return api.post<ArticleLine[]>(
    `${world(worldId)}/articles/${encodeURIComponent(articleId)}/delete`,
    {},
    auth(token),
  );
}

/** Dá (positivo) ou tira (negativo) dinheiro do jogador; devolve a linha atualizada. */
export function adjustMoney(
  api: ApiClient,
  token: string,
  worldId: string,
  accountId: string,
  amount: number,
  reason: string,
): Promise<AdminPlayer> {
  return api.post<AdminPlayer>(
    `${world(worldId)}/players/${encodeURIComponent(accountId)}/money`,
    { amount, reason: reason.trim() },
    auth(token),
  );
}

/** Dá (positivo) ou tira (negativo) diamantes do jogador; devolve a linha atualizada. */
export function adjustDiamonds(
  api: ApiClient,
  token: string,
  worldId: string,
  accountId: string,
  amount: number,
  reason: string,
): Promise<AdminPlayer> {
  return api.post<AdminPlayer>(
    `${world(worldId)}/players/${encodeURIComponent(accountId)}/diamonds`,
    { amount, reason: reason.trim() },
    auth(token),
  );
}

/** País do jogador, chefe de Estado e governadores, para o admin nomear. */
export type OfficeOptions = {
  countryId: string;
  headId: string | null;
  headName: string | null;
  provinces: { id: string; name: string; governorId: string | null; governorName: string | null }[];
};

const playerPath = (worldId: string, accountId: string) =>
  `${world(worldId)}/players/${encodeURIComponent(accountId)}`;

export function officeOptions(api: ApiClient, token: string, worldId: string, accountId: string) {
  return api.get<OfficeOptions>(`${playerPath(worldId, accountId)}/offices`, auth(token));
}

/** Põe o jogador como chefe de Estado do país dele, no lugar de quem estiver. */
export function setHead(api: ApiClient, token: string, worldId: string, accountId: string) {
  return api.post<OfficeOptions>(`${playerPath(worldId, accountId)}/head`, {}, auth(token));
}

/** Põe o jogador como governador de uma província do país dele. */
export function setGovernor(api: ApiClient, token: string, worldId: string, accountId: string, provinceId: string) {
  return api.post<OfficeOptions>(`${playerPath(worldId, accountId)}/governor`, { provinceId }, auth(token));
}

/** Aviso para todos os jogadores do mundo; texto vazio tira o aviso. */
export function postNotice(api: ApiClient, token: string, worldId: string, text: string): Promise<WorldView> {
  return api.post<WorldView>(`${world(worldId)}/notice`, { text: text.trim() }, auth(token));
}

/** Conta do jogo (login por e-mail e senha). */
export type AccountSummary = {
  id: string;
  name: string;
  email: string | null;
  hasPassword: boolean;
  banned: boolean;
  createdAt: string;
};

/** Pedido de "Esqueci minha senha" em aberto. */
export type PasswordRequest = { id: string; accountId: string; name: string; email: string; requestedAt: string };

/** Senha provisória gerada pelo admin; só aparece nesta resposta. */
export type Credentials = { accountId: string; name: string; email: string; password: string };

export function listAccounts(api: ApiClient, token: string): Promise<AccountSummary[]> {
  return api.get<AccountSummary[]>(`${ADMIN}/accounts`, auth(token));
}

export function listPasswordRequests(api: ApiClient, token: string): Promise<PasswordRequest[]> {
  return api.get<PasswordRequest[]>(`${ADMIN}/password-requests`, auth(token));
}

export function setCredentials(api: ApiClient, token: string, accountId: string, email: string | null): Promise<Credentials> {
  return api.post<Credentials>(`${account(accountId)}/credentials`, email ? { email } : {}, auth(token));
}
