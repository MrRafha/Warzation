import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import { PlayerLink, ProfileOpener } from "./PlayerLink";
import { PlayerProfile } from "./PlayerProfile";
import { PlayerSearch } from "./PlayerSearch";
import type { PlayerProfileView } from "./types";

const W = "/api/v1/worlds/w1";

function profileView(overrides: Partial<PlayerProfileView> = {}): PlayerProfileView {
  return {
    accountId: "jogador-2",
    name: "Jogador 2",
    self: false,
    playerClass: "MILITAR",
    citizenship: { id: "CE", name: "Ceará" },
    location: { id: "ce-fortaleza", name: "Fortaleza" },
    rank: 3,
    level: 12,
    xp: 40,
    xpToNextLevel: 500,
    totalXp: 4_000,
    offices: [{ kind: "CHEFE_DE_ESTADO", role: null, country: { id: "CE", name: "Ceará" }, province: null }],
    party: { id: "p1", name: "Partido do Sertão", acronym: "PS", leader: true },
    skills: { QUARTEL: 1, TECNICAS_DE_GUERRA: 51, CIENTISTA: 30, SUPRIMENTO: 1 },
    passives: { PROPAGANDA: 0, IMPOSTOS: 0, VOO_RAPIDO: 4, ARMAZEM_GRANDE: 0 },
    academic: null,
    factories: 2,
    reputation: 15,
    joinedAt: "2026-12-06T12:05:00Z",
    war: { wins: 3, losses: 1, wars: 5 },
    badges: [{ badge: "PRIMEIRO_PASSO", category: "SOCIAL", earnedAt: "2026-12-06T12:05:00Z" }],
    ...overrides,
  };
}

const transfers = { money: 50_000, minLevel: 20, min: 100, max: 1_000_000_000, hours: 48, problem: null, history: [] };

function fakeApi(profile: PlayerProfileView) {
  const get = vi.fn(async (path: string) => {
    if (path.includes("/me/transfers")) return transfers;
    if (path.endsWith("/me")) return playerView();
    if (path.includes("/players?name=")) return [{ accountId: "jogador-2", name: "Jogador 2", level: 12, citizenship: { id: "CE", name: "Ceará" } }];
    return profile;
  });
  const post = vi.fn(async (path: string) => (path.includes("transfers") ? { status: "APPLIED", transfers } : {}));
  return { api: { get, post } as unknown as ApiClient, get, post };
}

describe("Perfil de outro jogador", () => {
  it("mostra os cartões da wiki sem saldo e confirma o envio de dinheiro", async () => {
    const { api, post } = fakeApi(profileView());
    render(<PlayerProfile api={api} worldId="w1" accountId="jogador-2" onClose={vi.fn()} onPlayer={vi.fn()} />);

    expect(await screen.findByRole("heading", { name: "[PS] Jogador 2" })).toBeInTheDocument();
    expect(screen.getByText(/Militar · 3º no ranking · Ceará · em Fortaleza/)).toBeInTheDocument();
    expect(screen.getByText("Chefe de Estado de Ceará")).toBeInTheDocument();
    expect(screen.getByText(/Partido do Sertão ★ líder/)).toBeInTheDocument();
    expect(screen.getByText(/3 vitórias, 1 derrotas \(75%\), 5 guerras/)).toBeInTheDocument();
    expect(screen.queryByText(/Diamantes/)).not.toBeInTheDocument();

    const actions = within(screen.getByLabelText("Ações"));
    fireEvent.change(await actions.findByLabelText("Valor"), { target: { value: "1000" } });
    fireEvent.click(actions.getByRole("button", { name: "Continuar" }));
    expect(actions.getByText(/Enviar R\$\s?1\.000(,00)? para Jogador 2\?/)).toBeInTheDocument();
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(actions.getByRole("button", { name: "Confirmar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/transfers`, {
        commandId: expect.any(String),
        toAccountId: "jogador-2",
        amount: 1000,
      }),
    );

    fireEvent.change(actions.getByLabelText("Para Jogador 2"), { target: { value: "Oi" } });
    fireEvent.click(actions.getByRole("button", { name: "Enviar mensagem" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/messages`, expect.objectContaining({ body: "Oi" })));
  });

  it("no próprio perfil não há ações", async () => {
    const { api } = fakeApi(profileView({ self: true }));
    render(<PlayerProfile api={api} worldId="w1" accountId="jogador-2" onClose={vi.fn()} onPlayer={vi.fn()} />);
    await screen.findByRole("heading", { name: "[PS] Jogador 2" });
    expect(screen.queryByLabelText("Ações")).not.toBeInTheDocument();
  });

  it("o nome vira link que abre o perfil, e a busca acha pelo nome", async () => {
    const open = vi.fn();
    const { api, get } = fakeApi(profileView());
    render(
      <ProfileOpener.Provider value={open}>
        <PlayerLink accountId="jogador-3">Jogador 3</PlayerLink>
        <PlayerSearch api={api} worldId="w1" />
      </ProfileOpener.Provider>,
    );
    fireEvent.click(screen.getByRole("button", { name: "Jogador 3" }));
    expect(open).toHaveBeenCalledWith("jogador-3");

    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: "jog" } });
    fireEvent.click(screen.getByRole("button", { name: "Buscar" }));
    fireEvent.click(await screen.findByRole("button", { name: "Jogador 2" }));
    expect(get).toHaveBeenCalledWith(`${W}/players?name=jog`);
    expect(open).toHaveBeenCalledWith("jogador-2");
  });
});
