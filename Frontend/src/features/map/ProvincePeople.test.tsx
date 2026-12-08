import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { ProvincePeople } from "./ProvincePeople";

describe("Página de província", () => {
  it("mostra governador e contadores que abrem as listas e leva ao país e ao partido", async () => {
    const get = vi.fn().mockResolvedValue({
      provinceId: "ce-sobral",
      governor: { accountId: "j3", name: "Caio" },
      players: [
        { accountId: "j3", name: "Caio", level: 5, partyAcronym: "PS" },
        { accountId: "j2", name: "Bia", level: 2, partyAcronym: null },
      ],
      parties: [{ id: "p1", name: "Partido do Sertão", acronym: "PS", members: 1 }],
    });
    const onCountry = vi.fn();
    const onParty = vi.fn();
    render(
      <ProvincePeople api={{ get } as unknown as ApiClient} worldId="w1" provinceId="ce-sobral" countryId="CE"
        countryName="Ceará" onCountry={onCountry} onParty={onParty} />,
    );
    expect(await screen.findByText("Governador: Caio")).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith("/api/v1/worlds/w1/provinces/ce-sobral/people");

    fireEvent.click(screen.getByRole("button", { name: "2 jogadores" }));
    expect(within(screen.getByRole("list", { name: "Jogadores na província" })).getByText(/\[PS\] Caio/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "1 partido" }));
    expect(screen.queryByRole("list", { name: "Jogadores na província" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "[PS] Partido do Sertão" }));
    expect(onParty).toHaveBeenCalledWith("p1");

    fireEvent.click(screen.getByRole("button", { name: "Ir para o país: Ceará" }));
    expect(onCountry).toHaveBeenCalledWith("CE");
  });
});
