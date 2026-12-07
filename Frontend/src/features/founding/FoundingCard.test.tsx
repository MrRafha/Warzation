import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import { FoundingCard, type FoundingView } from "./FoundingCard";

const P = "/api/v1/worlds/w1/provinces/pi-teresina/founding";

function founding(overrides: Partial<FoundingView> = {}): FoundingView {
  return {
    provinceId: "pi-teresina",
    countryId: "IABC",
    countryName: "Teresina (Independente)",
    votingStartsAt: "2026-12-07T10:00:00Z",
    votingEndsAt: "2099-12-08T10:00:00Z",
    voting: true,
    canVote: true,
    myVote: null,
    candidates: [{ accountId: "jogador-2", name: "Jogador 2", partyName: "Frente", votes: 0 }],
    ...overrides,
  };
}

describe("FoundingCard", () => {
  it("vota no líder escolhido", async () => {
    const get = vi.fn().mockResolvedValue(founding());
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      founding: founding({ myVote: "jogador-2", canVote: false }),
    });
    render(<FoundingCard api={{ get, post } as unknown as ApiClient} worldId="w1" me={playerView()} />);
    expect(await screen.findByText("Eleição de fundação: Teresina (Independente)")).toBeTruthy();
    expect(screen.getByText("Escolha um candidato.")).toBeTruthy();
    fireEvent.click(screen.getByRole("radio"));
    fireEvent.click(screen.getByRole("button", { name: "Votar" }));
    expect(await screen.findByText("Você já votou; o voto não muda.")).toBeTruthy();
    expect(get).toHaveBeenCalledWith(P);
    expect(post).toHaveBeenCalledWith(`${P}/vote`, expect.objectContaining({ candidateAccountId: "jogador-2" }));
  });

  it("some sem eleição na província", async () => {
    const get = vi.fn().mockRejectedValue(new ApiError("http", "Sem eleição", 404));
    const { container } = render(
      <FoundingCard api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" me={playerView()} />,
    );
    await Promise.resolve();
    expect(container.textContent).toBe("");
  });
});
