import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";

export type MarketResource = "COURO" | "TRM" | "PETROLEO" | "OURO";

export type MarketOffer = {
  id: string;
  sellerId: string;
  sellerName: string | null;
  resource: MarketResource;
  price: number;
  units: number;
  unitsLeft: number;
  status: "ABERTA" | "VENDIDA" | "CANCELADA";
  createdAt: string;
  mine: boolean;
};

export type MarketView = {
  resource: MarketResource;
  price: number | null;
  offers: MarketOffer[];
  myOffers: MarketOffer[];
  myHistory: MarketOffer[];
  nextListingAt: Partial<Record<MarketResource, string>>;
  money: number;
  stock: Record<MarketResource, number>;
  room: number;
  minPrice: number;
  maxPrice: number;
  maxUnits: number;
};

export type MarketPoint = {
  at: string;
  price: number | null;
  saleAverage: number | null;
  volume: number;
  trades: number;
};
export type ChartView = { resource: MarketResource; minutes: number; points: MarketPoint[] };
export type MarketResult = { status: "APPLIED" | "DUPLICATE"; market: MarketView };

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/market`;

export const getMarket = (api: ApiClient, w: string, resource: MarketResource) =>
  api.get<MarketView>(`${base(w)}/${resource}`);
export const getChart = (api: ApiClient, w: string, resource: MarketResource, days: number) =>
  api.get<ChartView>(`${base(w)}/${resource}/chart?days=${days}`);
export const sellOffer = (api: ApiClient, w: string, resource: MarketResource, units: number, price: number) =>
  api.post<MarketResult>(`${base(w)}/offers`, { commandId: newId(), resource, units, price });
export const buyOffer = (api: ApiClient, w: string, offerId: string, units: number) =>
  api.post<MarketResult>(`${base(w)}/offers/${encodeURIComponent(offerId)}/buy`, { commandId: newId(), units });
export const cancelOffer = (api: ApiClient, w: string, offerId: string) =>
  api.post<MarketResult>(`${base(w)}/offers/${encodeURIComponent(offerId)}/cancel`, { commandId: newId() });
