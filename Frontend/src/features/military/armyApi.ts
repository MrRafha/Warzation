import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { ArmyResult, ArmyTarget, ArmyView, UnitType } from "./types";

const army = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me/army`;

export const getArmy = (api: ApiClient, w: string) => api.get<ArmyView>(army(w));
export const trainUnits = (api: ApiClient, w: string, unit: UnitType, amount: number, target: ArmyTarget) =>
  api.post<ArmyResult>(`${army(w)}/train`, { commandId: newId(), unit, amount, target });
export const dismissUnits = (api: ApiClient, w: string, unit: UnitType, amount: number) =>
  api.post<ArmyResult>(`${army(w)}/dismiss`, { commandId: newId(), unit, amount });
export const moveUnits = (api: ApiClient, w: string, unit: UnitType, amount: number, to: ArmyTarget) =>
  api.post<ArmyResult>(`${army(w)}/move`, { commandId: newId(), unit, amount, to });
