import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { MoneyHistory, type MoneyHistoryView } from "./MoneyHistory";

const view: MoneyHistoryView = {
  balance: 6_000,
  totalIn: 1_500,
  totalOut: 500,
  since: "2026-12-06T12:00:00Z",
  moves: [
    { reason: "MERCADO", amount: -500, balance: 6_000, at: "2026-12-08T11:00:00Z" },
    { reason: "TRABALHO", amount: 1_425, balance: 6_500, at: "2026-12-08T10:00:00Z" },
    { reason: "MISSAO", amount: 75, balance: 5_075, at: "2026-12-08T09:00:00Z" },
  ],
};

describe("Histórico econômico", () => {
  it("lista os movimentos com saldo e filtra por direção e motivo", async () => {
    const get = vi.fn().mockResolvedValue(view);
    render(<MoneyHistory api={{ get } as unknown as ApiClient} worldId="w1" />);

    const list = within(await screen.findByRole("list", { name: "Movimentos" }));
    expect(list.getAllByRole("listitem")).toHaveLength(3);
    expect(get).toHaveBeenCalledWith("/api/v1/worlds/w1/me/money-history");

    fireEvent.click(screen.getByRole("button", { name: "Saídas" }));
    expect(list.getAllByRole("listitem")).toHaveLength(1);
    expect(list.getByText("Mercado")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Todos" }));
    fireEvent.change(screen.getByLabelText("Motivo"), { target: { value: "MISSAO" } });
    expect(list.getAllByRole("listitem")).toHaveLength(1);
    expect(list.getByText("Missão")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Saídas" }));
    expect(screen.getByText("Nenhum movimento nas últimas 48 horas.")).toBeInTheDocument();
  });

  it("mostra o erro com Tentar de novo e carrega de novo", async () => {
    const get = vi.fn().mockRejectedValueOnce(new Error("fora do ar")).mockResolvedValue(view);
    render(<MoneyHistory api={{ get } as unknown as ApiClient} worldId="w1" />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Não deu para carregar o histórico.");
    fireEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByRole("list", { name: "Movimentos" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledTimes(2);
  });
});
