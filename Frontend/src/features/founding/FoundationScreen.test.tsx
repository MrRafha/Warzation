import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerWithClass } from "../../test/worldFixtures";
import { FoundationScreen } from "./FoundationScreen";

describe("FoundationScreen", () => {
  it("mostra requisitos e vagas de fundador", async () => {
    const view = {
      id: "f1", countryName: "República de Mossoró", province: { id: "rn-mossoro", name: "Mossoró" },
      openedBy: { accountId: "a2", name: "Rômulo" }, endsAt: new Date(Date.now() + 3600e3).toISOString(),
      requirements: [
        { label: "Província sem dono ou independente", detail: "Mossoró", done: true },
        { label: "5 fundadores com nível 10 ou mais", detail: "1 de 5", done: false },
      ],
      founders: [{ accountId: "a2", name: "Rômulo", level: 19 }], slots: 5, minLevel: 10,
      treasuryMissing: "R$ 60.000", iAmFounder: false,
    };
    const api = { get: vi.fn().mockResolvedValue(view), post: vi.fn() } as unknown as ApiClient;
    render(<FoundationScreen api={api} worldId="w1" me={playerWithClass()} />);
    expect(await screen.findByRole("heading", { name: "República de Mossoró" })).toBeInTheDocument();
    expect(screen.getByText("Requisitos · 1 de 2")).toBeInTheDocument();
    expect(screen.getAllByText("vaga")).toHaveLength(4);
  });

  it("sem projeto, oferece abrir a fundação", async () => {
    const api = { get: vi.fn().mockRejectedValue(new Error("404")), post: vi.fn() } as unknown as ApiClient;
    render(<FoundationScreen api={api} worldId="w1" me={playerWithClass()} />);
    expect(await screen.findByRole("button", { name: "Abrir fundação" })).toBeDisabled();
  });
});
