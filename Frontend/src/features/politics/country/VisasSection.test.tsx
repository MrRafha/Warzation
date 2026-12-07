import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../../lib/apiClient";
import type { VisasView } from "../types";
import { VisasSection } from "./VisasSection";

const V = "/api/v1/worlds/w1/countries/PI/visas";

function visas(overrides: Partial<VisasView> = {}): VisasView {
  return {
    countryId: "PI",
    countryName: "Piauí",
    bordersClosed: true,
    myVisa: null,
    canRequest: false,
    canDecide: true,
    pending: [{ accountId: "jogador-3", name: "Jogador 3", citizenship: "Ceará", at: "2026-12-07T10:00:00Z" }],
    approved: [],
    ...overrides,
  };
}

describe("VisasSection", () => {
  it("o governo aprova o pedido", async () => {
    const get = vi.fn().mockResolvedValue(visas());
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      visas: visas({ pending: [], approved: [{ ...visas().pending[0], at: "2026-12-07T11:00:00Z" }] }),
    });
    render(<VisasSection api={{ get, post } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText(/Fechadas: estrangeiros só entram com visto/)).toBeTruthy();
    expect(screen.getByText(/Jogador 3 \(Ceará\)/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Aprovar" }));
    expect(await screen.findByRole("button", { name: "Revogar" })).toBeTruthy();
    expect(post).toHaveBeenCalledWith(
      `${V}/jogador-3/approve`,
      expect.objectContaining({ commandId: expect.any(String) }),
    );
    expect(screen.getByText("Nenhum pedido em análise.")).toBeTruthy();
  });

  it("quem não decide só vê se as fronteiras estão abertas", async () => {
    const get = vi.fn().mockResolvedValue(visas({ bordersClosed: false, canDecide: false, pending: [] }));
    render(<VisasSection api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText(/Abertas: qualquer um entra sem visto/)).toBeTruthy();
    expect(screen.queryByText("Pedidos de visto")).toBeNull();
  });
});
