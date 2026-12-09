import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import type { MarketOffer, MarketView } from "./marketApi";
import { MarketTab } from "./MarketTab";

const BASE = "/api/v1/worlds/w1/market";

function offer(overrides: Partial<MarketOffer> = {}): MarketOffer {
  return {
    id: "o1",
    sellerId: "jogador-2",
    sellerName: "Jogador 2",
    resource: "COURO",
    price: 10,
    units: 500,
    unitsLeft: 500,
    status: "ABERTA",
    createdAt: "2026-12-07T10:00:00Z",
    mine: false,
    ...overrides,
  };
}

function market(overrides: Partial<MarketView> = {}): MarketView {
  return {
    resource: "COURO",
    price: 10,
    offers: [offer()],
    myOffers: [],
    myHistory: [],
    nextListingAt: {},
    money: 100_000,
    stock: { COURO: 0, TRM: 0, PETROLEO: 0, OURO: 0 },
    room: 90_000,
    minPrice: 1,
    maxPrice: 1_000_000,
    maxUnits: 40_000,
    ...overrides,
  };
}

function api(post = vi.fn()) {
  const get = vi.fn((path: string) => {
    if (path === `${BASE}/COURO`) {
      return Promise.resolve(market());
    }
    if (path.endsWith("/auctions")) {
      // Os leilões têm o próprio teste (AuctionsSection.test.tsx).
      return Promise.reject(new Error("sem leilões neste teste"));
    }
    if (path.startsWith(`${BASE}/COURO/chart`)) {
      return Promise.resolve({ resource: "COURO", minutes: 120, points: [] });
    }
    return Promise.resolve(playerView());
  });
  return { get, post } as unknown as ApiClient;
}

describe("MarketTab", () => {
  it("compra parte de um anúncio", async () => {
    const post = vi.fn().mockResolvedValue({
      status: "APPLIED",
      market: market({ offers: [offer({ unitsLeft: 300 })], money: 98_000 }),
    });
    render(<MarketTab api={api(post)} worldId="w1" me={playerView()} onPlayer={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText("Quantidade a comprar de Jogador 2"), { target: { value: "200" } });
    fireEvent.click(screen.getByRole("button", { name: "Comprar" }));
    expect(await screen.findByText(/Comprou 200 de couro/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${BASE}/offers/o1/buy`, expect.objectContaining({ units: 200 }));
    expect(screen.getByText(/300 unidades/)).toBeTruthy();
  });

  it("anuncia um recurso com quantidade e preço", async () => {
    const post = vi.fn().mockResolvedValue({
      status: "APPLIED",
      market: market({ myOffers: [offer({ id: "o2", mine: true, sellerId: "jogador-1", units: 50, unitsLeft: 50 })] }),
    });
    render(<MarketTab api={api(post)} worldId="w1" me={playerView()} onPlayer={vi.fn()} />);
    fireEvent.click(await screen.findByRole("tab", { name: "Vender" }));
    fireEvent.change(screen.getByLabelText("Quantidade"), { target: { value: "50" } });
    fireEvent.change(screen.getByLabelText("Preço por unidade"), { target: { value: "12" } });
    fireEvent.click(screen.getByRole("button", { name: "Anunciar" }));
    expect(await screen.findByText(/Anunciou 50 de couro/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(
      `${BASE}/offers`,
      expect.objectContaining({ resource: "COURO", units: 50, price: 12 }),
    );
    expect(screen.getByRole("button", { name: "Cancelar" })).toBeTruthy();
  });
});
