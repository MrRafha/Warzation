import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type {
  ArmyResult,
  ArmyTarget,
  ArmyView,
  AttackResult,
  AutoMode,
  CeasefireAction,
  UnitType,
  WarRoomResult,
  WarRoomView,
  WarSide,
  WarsView,
} from "./types";

const army = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/me/army`;
const wars = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/wars`;

export const getWars = (api: ApiClient, w: string) => api.get<WarsView>(wars(w));
export const getWarRoom = (api: ApiClient, w: string, warId: string) =>
  api.get<WarRoomView>(`${wars(w)}/${encodeURIComponent(warId)}/room`);
export const reportWarChat = (api: ApiClient, w: string, warId: string, messageId: string) =>
  api.post<WarRoomView>(
    `${wars(w)}/${encodeURIComponent(warId)}/chat/${encodeURIComponent(messageId)}/report`,
    { commandId: newId() },
  );
export const postWarChat = (api: ApiClient, w: string, warId: string, body: string) =>
  api.post<WarRoomResult>(`${wars(w)}/${encodeURIComponent(warId)}/chat`, { commandId: newId(), body });
export const attackWar = (api: ApiClient, w: string, warId: string, side: WarSide) =>
  api.post<AttackResult>(`${wars(w)}/${encodeURIComponent(warId)}/attack`, { commandId: newId(), side });
export const startAuto = (api: ApiClient, w: string, warId: string, side: WarSide, mode: AutoMode) =>
  api.post<WarsView>(`${wars(w)}/${encodeURIComponent(warId)}/auto`, { commandId: newId(), side, mode });
export const stopAuto = (api: ApiClient, w: string) =>
  api.post<WarsView>(`${wars(w)}/auto/stop`, { commandId: newId() });
export const ceasefire = (api: ApiClient, w: string, warId: string, action: CeasefireAction) =>
  api.post<WarsView>(`${wars(w)}/${encodeURIComponent(warId)}/ceasefire`, { commandId: newId(), action });
export const startRevolt = (api: ApiClient, w: string) =>
  api.post<WarsView>(`${wars(w)}/revolt`, { commandId: newId() });
export const joinOperation = (api: ApiClient, w: string) =>
  api.post<WarsView>(`${wars(w)}/operation`, { commandId: newId() });

export const getArmy = (api: ApiClient, w: string) => api.get<ArmyView>(army(w));
export const trainUnits = (api: ApiClient, w: string, unit: UnitType, amount: number, target: ArmyTarget) =>
  api.post<ArmyResult>(`${army(w)}/train`, { commandId: newId(), unit, amount, target });
export const dismissUnits = (api: ApiClient, w: string, unit: UnitType, amount: number) =>
  api.post<ArmyResult>(`${army(w)}/dismiss`, { commandId: newId(), unit, amount });
export const moveUnits = (api: ApiClient, w: string, unit: UnitType, amount: number, to: ArmyTarget) =>
  api.post<ArmyResult>(`${army(w)}/move`, { commandId: newId(), unit, amount, to });
