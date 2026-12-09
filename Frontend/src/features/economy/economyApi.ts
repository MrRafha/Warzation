import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { PassiveName, PlayerClassName, SkillName } from "../world/types";
import { passiveField } from "./format";
import type {
  FactoryCommandResult,
  FactoryView,
  PlayerCommandResult,
  ProvinceCommandResult,
  ProvinceView,
  RulesView,
  TravelQuote,
} from "./types";

const world = (worldId: string) => `/api/v1/worlds/${encodeURIComponent(worldId)}`;
const id = encodeURIComponent;

/** Todo comando leva um commandId novo; reenviar o mesmo id não repete o efeito no servidor. */
const command = (body: Record<string, unknown> = {}) => ({ commandId: newId(), ...body });

export const getRules = (api: ApiClient) => api.get<RulesView>("/api/v1/rules");

// Jogador
export const usePills = (api: ApiClient, w: string, amount: number) =>
  api.post<PlayerCommandResult>(`${world(w)}/me/pills`, command({ amount }));
export const quoteTravel = (api: ApiClient, w: string, to: string) =>
  api.get<TravelQuote>(`${world(w)}/me/travel?to=${id(to)}`);
export const travel = (api: ApiClient, w: string, provinceId: string) =>
  api.post<PlayerCommandResult>(`${world(w)}/me/travel`, command({ provinceId }));

// Fábricas e trabalho
export const getFactory = (api: ApiClient, w: string, factoryId: string) =>
  api.get<FactoryView>(`${world(w)}/factories/${id(factoryId)}`);
export const factoriesIn = (api: ApiClient, w: string, provinceId: string) =>
  api.get<FactoryView[]>(`${world(w)}/factories?province=${id(provinceId)}`);
export const myFactories = (api: ApiClient, w: string) => api.get<FactoryView[]>(`${world(w)}/me/factories`);
export const buildFactory = (
  api: ApiClient,
  w: string,
  type: string,
  wageMode: string,
  wageValue: number,
  name: string,
) => api.post<FactoryCommandResult>(`${world(w)}/factories`, command({ type, wageMode, wageValue, name }));
export const renameFactory = (api: ApiClient, w: string, factoryId: string, name: string) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/name`, command({ name }));
/** Ícone em data URL, já reduzido por shrinkPhoto. */
export const uploadFactoryIcon = (api: ApiClient, w: string, factoryId: string, image: string) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/icon`, command({ image }));
export const setWage = (api: ApiClient, w: string, factoryId: string, mode: string, value: number) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/wage`, command({ mode, value }));
export const deposit = (api: ApiClient, w: string, factoryId: string, amount: number) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/deposit`, command({ amount }));
export const withdraw = (api: ApiClient, w: string, factoryId: string, amount: number) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/withdraw`, command({ amount }));
export const upgradeFactory = (api: ApiClient, w: string, factoryId: string) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/upgrade`, command());
export const takeJob = (api: ApiClient, w: string, factoryId: string) =>
  api.post<FactoryCommandResult>(`${world(w)}/factories/${id(factoryId)}/job`, command());
export const leaveJob = (api: ApiClient, w: string) =>
  api.post<FactoryCommandResult>(`${world(w)}/me/job/leave`, command());
export const work = (api: ApiClient, w: string) => api.post<FactoryCommandResult>(`${world(w)}/me/work`, command());

/** Trabalho automático (Docs/06, T3). */
export type AutoWorkView = {
  active: boolean;
  until: string | null;
  nextAt: string | null;
  turns: number;
  stoppedBy: string | null;
  everyMinutes: number;
};
export const getAutoWork = (api: ApiClient, w: string) => api.get<AutoWorkView>(`${world(w)}/me/work/auto`);
export const startAutoWork = (api: ApiClient, w: string) =>
  api.post<AutoWorkView>(`${world(w)}/me/work/auto`, command());
export const stopAutoWork = (api: ApiClient, w: string) =>
  api.post<AutoWorkView>(`${world(w)}/me/work/auto/stop`, command());

// Habilidades
export const upgradeSkill = (api: ApiClient, w: string, skill: SkillName) =>
  api.post<PlayerCommandResult>(`${world(w)}/me/skills/upgrade`, command({ skill }));
export function setPassives(api: ApiClient, w: string, values: Record<PassiveName, number>) {
  const body: Record<string, number> = {};
  (Object.keys(values) as PassiveName[]).forEach((passive) => {
    body[passiveField[passive]] = values[passive];
  });
  return api.post<PlayerCommandResult>(`${world(w)}/me/passives`, command(body));
}
export const chooseClass = (api: ApiClient, w: string, playerClass: PlayerClassName) =>
  api.post<PlayerCommandResult>(`${world(w)}/me/class`, command({ playerClass }));
export const setAcademic = (api: ApiClient, w: string, provinceId: string | null) =>
  api.post<PlayerCommandResult>(`${world(w)}/me/academic`, command({ provinceId }));

// Província
export const getProvince = (api: ApiClient, w: string, provinceId: string) =>
  api.get<ProvinceView>(`${world(w)}/provinces/${id(provinceId)}`);
export const donate = (api: ApiClient, w: string, provinceId: string, gift: Record<string, number>) =>
  api.post<ProvinceCommandResult>(`${world(w)}/provinces/${id(provinceId)}/donate`, command(gift));
export const build = (api: ApiClient, w: string, provinceId: string, type: string, count: number) =>
  api.post<ProvinceCommandResult>(`${world(w)}/provinces/${id(provinceId)}/build`, command({ type, count }));
