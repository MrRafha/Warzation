import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import { IndependenceCard, type IndependenceView } from "./IndependenceCard";

const PATH = "/api/v1/worlds/w1/provinces/pi-floriano/independence";

function view(overrides: Partial<IndependenceView> = {}): IndependenceView {
  return {
    provinceId: "pi-floriano",
    provinceName: "Floriano",
    countryId: "PI",
    countryName: "Piauí",
    indexSum: 4,
    indexBelow: 15,
    provinceProblem: null,
    declaration: null,
    myProblem: null,
    diamonds: 250,
    mottoMax: 100,
    ...overrides,
  };
}

describe("IndependenceCard", () => {
  it("abre a declaração com um lema e mostra quem assinou", async () => {
    const me = playerView();
    const get = vi.fn((path: string) => Promise.resolve(path === PATH ? view() : me));
    const post = vi.fn().mockResolvedValue({
      independence: view({
        myProblem: "você já assinou",
        declaration: {
          id: "d1",
          openedAt: "2026-12-07T10:00:00Z",
          expiresAt: "2099-01-01T00:00:00Z",
          status: "ABERTA",
          signers: [{ accountId: "jogador-1", name: "Jogador 1", motto: "Floriano livre", signedAt: "x" }],
          needed: 3,
          warId: null,
        },
      }),
    });
    const onPlayer = vi.fn();
    render(
      <IndependenceCard
        api={{ get, post } as unknown as ApiClient}
        worldId="w1"
        provinceId="pi-floriano"
        onPlayer={onPlayer}
      />,
    );
    fireEvent.change(await screen.findByLabelText("Lema"), { target: { value: "Floriano livre" } });
    fireEvent.click(screen.getByRole("button", { name: "Abrir a declaração" }));
    expect(await screen.findByText(/Assinaturas: 1 de 3/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${PATH}/sign`, expect.objectContaining({ motto: "Floriano livre" }));
    expect(screen.getByText(/Não dá: você já assinou/)).toBeTruthy();
    expect(onPlayer).toHaveBeenCalledWith(me);
  });

  it("explica por que a província não pode declarar", async () => {
    const get = vi.fn().mockResolvedValue(view({ indexSum: 20, provinceProblem: "os quatro índices somam 20" }));
    render(
      <IndependenceCard
        api={{ get, post: vi.fn() } as unknown as ApiClient}
        worldId="w1"
        provinceId="pi-floriano"
        onPlayer={vi.fn()}
      />,
    );
    expect(await screen.findByText(/Não dá para declarar: os quatro índices somam 20/)).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Abrir a declaração" })).toBeNull();
  });
});
