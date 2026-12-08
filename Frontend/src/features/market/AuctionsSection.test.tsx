import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import type { AuctionsView } from "./auctionApi";
import { AuctionsSection } from "./AuctionsSection";

const BASE = "/api/v1/worlds/w1/auctions";

function auctions(overrides: Partial<AuctionsView> = {}): AuctionsView {
  return {
    lot: {
      id: null,
      startsAt: "2026-11-16T12:00:00Z",
      endsAt: "2099-01-01T00:00:00Z",
      diamonds: 500,
      topBid: 0,
      topId: null,
      topName: null,
      nextBid: 1_000_000,
      mine: false,
    },
    last: null,
    lotProblem: null,
    open: [],
    queue: [],
    factoryBidProblem: null,
    listable: [{ factoryId: "f1", name: "Fábrica de ouro nível 100 em Teresina", level: 100 }],
    nextOpening: "2026-11-16T15:00:00Z",
    lotMinLevel: 30,
    factoryBidLevel: 60,
    factoryMinLevel: 100,
    raisePercent: 10,
    feePercent: 5,
    resaleDays: 30,
    extendMinutes: 5,
    perDay: 2,
    money: 5_000_000,
    diamonds: 0,
    ...overrides,
  };
}

describe("AuctionsSection", () => {
  it("dá lance no lote com o mínimo sugerido", async () => {
    const get = vi.fn().mockResolvedValue(auctions());
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", auctions: auctions() });
    render(<AuctionsSection api={{ get, post } as unknown as ApiClient} worldId="w1" />);
    fireEvent.click(await screen.findByRole("button", { name: /Dar lance \(R\$/ }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${BASE}/diamonds/bid`, expect.objectContaining({ amount: 1_000_000 })),
    );
  });

  it("só anuncia a fábrica depois de avisar que é irreversível", async () => {
    const get = vi.fn().mockResolvedValue(auctions());
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", auctions: auctions({ listable: [] }) });
    render(<AuctionsSection api={{ get, post } as unknown as ApiClient} worldId="w1" />);
    fireEvent.change(await screen.findByLabelText(/Anunciar uma fábrica/), { target: { value: "f1" } });
    fireEvent.click(screen.getByRole("button", { name: "Anunciar no leilão" }));
    expect(screen.getByText("irreversível")).toBeTruthy();
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Anunciar sem volta" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${BASE}/factories`, expect.objectContaining({ factoryId: "f1" })),
    );
  });
});
