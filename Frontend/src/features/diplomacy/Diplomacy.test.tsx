import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import type { EmbargoesView, TransfersView } from "./diplomacyApi";
import { EmbargoSection } from "./EmbargoSection";
import { TransferCard } from "./TransferCard";

function embargoes(overrides: Partial<EmbargoesView> = {}): EmbargoesView {
  return {
    countryId: "PI",
    countryName: "Piauí",
    imposed: [],
    received: [{ countryId: "MA", countryName: "Maranhão", since: "2026-12-07T10:00:00Z" }],
    canManage: true,
    targets: [{ countryId: "CE", countryName: "Ceará" }],
    ...overrides,
  };
}

function transfers(overrides: Partial<TransfersView> = {}): TransfersView {
  return {
    money: 5000,
    minLevel: 20,
    min: 100,
    max: 1_000_000_000,
    hours: 48,
    problem: null,
    history: [],
    ...overrides,
  };
}

describe("EmbargoSection", () => {
  it("o chefe de Estado embarga um país e depois tira", async () => {
    const get = vi.fn().mockResolvedValue(embargoes());
    const post = vi
      .fn()
      .mockResolvedValueOnce({
        status: "APPLIED",
        embargoes: embargoes({
          imposed: [{ countryId: "CE", countryName: "Ceará", since: "2026-12-07T11:00:00Z" }],
          targets: [],
        }),
      })
      .mockResolvedValueOnce({ status: "APPLIED", embargoes: embargoes() });
    render(<EmbargoSection api={{ get, post } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText("Maranhão")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Embargar"), { target: { value: "CE" } });
    fireEvent.click(screen.getByRole("button", { name: "Impor embargo" }));
    fireEvent.click(await screen.findByRole("button", { name: "Tirar embargo" }));
    expect(post).toHaveBeenLastCalledWith(
      "/api/v1/worlds/w1/countries/PI/embargoes",
      expect.objectContaining({ targetCountryId: "CE", action: "TIRAR" }),
    );
  });

  it("quem não decide só vê", async () => {
    const get = vi.fn().mockResolvedValue(embargoes({ canManage: false, targets: [] }));
    render(<EmbargoSection api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText("Maranhão")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Impor embargo" })).toBeNull();
  });
});

describe("TransferCard", () => {
  it("envia dinheiro a um contato", async () => {
    const me = playerView();
    const get = vi.fn((path: string) => {
      if (path.endsWith("/me/transfers")) {
        return Promise.resolve(transfers());
      }
      if (path.endsWith("/messages")) {
        return Promise.resolve({ contacts: [{ accountId: "jogador-3", name: "Jogador 3", countryName: "Ceará" }] });
      }
      return Promise.resolve(me);
    });
    const post = vi.fn().mockResolvedValue({
      status: "APPLIED",
      transfers: transfers({
        money: 4000,
        history: [
          {
            id: "t1",
            fromId: "jogador-1",
            fromName: "Jogador 1",
            toId: "jogador-3",
            toName: "Jogador 3",
            amount: 1000,
            at: "x",
            sent: true,
          },
        ],
      }),
    });
    const onPlayer = vi.fn();
    render(<TransferCard api={{ get, post } as unknown as ApiClient} worldId="w1" onPlayer={onPlayer} />);
    fireEvent.change(await screen.findByLabelText("Para"), { target: { value: "jogador-3" } });
    fireEvent.change(screen.getByLabelText("Valor"), { target: { value: "1000" } });
    fireEvent.click(screen.getByRole("button", { name: "Enviar" }));
    expect(await screen.findByText(/Enviou R\$\s?1\.000 para Jogador 3\./)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(
      "/api/v1/worlds/w1/me/transfers",
      expect.objectContaining({ toAccountId: "jogador-3", amount: 1000 }),
    );
    expect(onPlayer).toHaveBeenCalledWith(me);
  });

  it("abaixo do nível 20 explica por que não envia", async () => {
    const get = vi.fn((path: string) =>
      Promise.resolve(
        path.endsWith("/me/transfers")
          ? transfers({ problem: "envia dinheiro quem tem nível 20 ou mais" })
          : { contacts: [] },
      ),
    );
    render(<TransferCard api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" onPlayer={vi.fn()} />);
    expect(await screen.findByText(/Não dá: envia dinheiro quem tem nível 20 ou mais/)).toBeTruthy();
  });
});
