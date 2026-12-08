import { render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { partyView } from "../../test/politicsFixtures";
import { PartyPage } from "./PublicPages";

describe("Página de outro partido", () => {
  it("mostra dados, sede e membros com cargo, sem ações", async () => {
    const get = vi.fn().mockResolvedValue(partyView());
    render(<PartyPage api={{ get } as unknown as ApiClient} worldId="w1" partyId="p1" />);
    const members = within(await screen.findByRole("list", { name: "Membros do partido" }));
    expect(members.getAllByRole("listitem").length).toBeGreaterThan(0);
    expect(screen.getByText(/sede em/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Sair|Doar|Sacar|Expulsar/ })).not.toBeInTheDocument();
    expect(get).toHaveBeenCalledWith("/api/v1/worlds/w1/parties/p1");
  });
});
