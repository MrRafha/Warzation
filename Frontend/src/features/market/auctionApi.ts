import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";

export type DiamondLot = {
  id: string | null;
  startsAt: string;
  endsAt: string;
  diamonds: number;
  topBid: number;
  topId: string | null;
  topName: string | null;
  nextBid: number;
  mine: boolean;
};

export type FactoryLot = {
  id: string;
  factoryId: string;
  factoryName: string | null;
  level: number;
  cash: number;
  sellerId: string;
  sellerName: string | null;
  status: "FILA" | "ABERTO" | "VENDIDO" | "DEVOLVIDO";
  queuedAt: string;
  startsAt: string | null;
  endsAt: string | null;
  minBid: number;
  topBid: number;
  topId: string | null;
  topName: string | null;
  nextBid: number;
  mine: boolean;
};

export type AuctionsView = {
  lot: DiamondLot;
  last: { price: number; winnerId: string; winnerName: string | null; endedAt: string } | null;
  lotProblem: string | null;
  open: FactoryLot[];
  queue: FactoryLot[];
  factoryBidProblem: string | null;
  listable: { factoryId: string; name: string; level: number }[];
  nextOpening: string;
  lotMinLevel: number;
  factoryBidLevel: number;
  factoryMinLevel: number;
  raisePercent: number;
  feePercent: number;
  resaleDays: number;
  extendMinutes: number;
  perDay: number;
  money: number;
  diamonds: number;
};

export type AuctionResult = { status: "APPLIED" | "DUPLICATE"; auctions: AuctionsView };

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}/auctions`;

export const getAuctions = (api: ApiClient, w: string) => api.get<AuctionsView>(base(w));
export const bidDiamondLot = (api: ApiClient, w: string, amount: number) =>
  api.post<AuctionResult>(`${base(w)}/diamonds/bid`, { commandId: newId(), amount });
export const listFactory = (api: ApiClient, w: string, factoryId: string) =>
  api.post<AuctionResult>(`${base(w)}/factories`, { commandId: newId(), factoryId });
export const bidFactory = (api: ApiClient, w: string, auctionId: string, amount: number) =>
  api.post<AuctionResult>(`${base(w)}/factories/${encodeURIComponent(auctionId)}/bid`, { commandId: newId(), amount });
