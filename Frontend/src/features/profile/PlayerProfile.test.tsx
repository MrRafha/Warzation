import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import { PlayerLink, ProfileOpener } from "./PlayerLink";
import { PlayerProfile } from "./PlayerProfile";
import { PlayerSearch } from "./PlayerSearch";
import { ProfileSettings } from "./ProfileSettings";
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
    bio: null,
    telegram: null,
    partyPrefix: "PS",
    showPartyPrefix: true,
    king: null,
    blockedByMe: false,
    articles: 0,
    donated: 0,
    recentDamage: 0,
    ...overrides,
  };
}

const transfers = { money: 50_000, minLevel: 20, min: 100, max: 1_000_000_000, hours: 48, problem: null, history: [] };

function fakeApi(profile: PlayerProfileView) {
  const get = vi.fn(async (path: string) => {
    if (path.includes("/me/transfers")) return transfers;
    if (path.endsWith("/me")) return playerView();
    if (path.includes("/history/DOACOES")) {
      return { kind: "DOACOES", total: 500, lines: [{ province: { id: "ce-fortaleza", name: "Fortaleza" }, money: 500, resources: {}, at: "2026-12-07T10:00:00Z" }] };
    }
    if (path.includes("/players?name=")) return [{ accountId: "jogador-2", name: "Jogador 2", level: 12, citizenship: { id: "CE", name: "Ceará" } }];
    return profile;
  });
  const post = vi.fn(async (path: string, body?: { blocked?: boolean }) => {
    if (path.includes("transfers")) return { status: "APPLIED", transfers };
    if (path.endsWith("/block")) return { status: "APPLIED", profile: { ...profile, blockedByMe: body?.blocked ?? false } };
    return {};
  });
  return { api: { get, post } as unknown as ApiClient, get, post };
}

describe("Perfil de outro jogador", () => {
  it("mostra os cartões da wiki sem saldo e confirma o envio de dinheiro", async () => {
    const { api, post } = fakeApi(profileView());
    render(<PlayerProfile api={api} worldId="w1" accountId="jogador-2" onClose={vi.fn()} onPlayer={vi.fn()} />);

    expect(await screen.findByRole("heading", { name: "[PS] Jogador 2" })).toBeInTheDocument();
    expect(screen.getByText(/3º no ranking/)).toBeInTheDocument();
    expect(screen.getByText("Chefe de Estado de Ceará")).toBeInTheDocument();
    expect(screen.getByText(/Partido do Sertão · líder/)).toBeInTheDocument();
    expect(screen.getByText(/3 vitórias, 1 derrotas \(75%\), 5 guerras/)).toBeInTheDocument();
    expect(screen.queryByText(/Diamantes/)).not.toBeInTheDocument();

    const actions = within(screen.getByLabelText("Ações"));
    fireEvent.change(await actions.findByLabelText("Valor"), { target: { value: "1000" } });
    fireEvent.click(actions.getByRole("button", { name: "Continuar" }));
    expect(actions.getByRole("group", { name: "Confirmar envio" })).toHaveTextContent(
      /Enviar R\$\s?1\.000(,00)? para Jogador 2\?/,
    );
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(actions.getByRole("button", { name: "Confirmar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/transfers`, {
        commandId: expect.any(String),
        toAccountId: "jogador-2",
        amount: 1000,
      }),
    );

    fireEvent.change(actions.getByLabelText("Mensagem para Jogador 2"), { target: { value: "Oi" } });
    fireEvent.click(actions.getByRole("button", { name: "Enviar mensagem" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/messages`, expect.objectContaining({ body: "Oi" })));
  });

  it("mostra coroa, biografia e históricos; pede Telegram e bloqueia", async () => {
    const { api, post } = fakeApi(
      profileView({ king: { country: { id: "CE", name: "Ceará" }, days: 3 }, bio: "Piauiense de fé", partyPrefix: null }),
    );
    render(<PlayerProfile api={api} worldId="w1" accountId="jogador-2" onClose={vi.fn()} onPlayer={vi.fn()} />);

    expect(await screen.findByRole("heading", { name: /^Jogador 2\s*♛$/ })).toBeInTheDocument();
    expect(screen.getByTitle("Rei de Ceará")).toBeInTheDocument();
    expect(screen.getByText(/Rei de Ceará há 3 dias/)).toBeInTheDocument();
    expect(screen.getByText("Piauiense de fé")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Doações" }));
    expect(await screen.findByText(/Total doado: R\$\s?500/)).toBeInTheDocument();
    expect(screen.getByText(/para Fortaleza/)).toBeInTheDocument();

    const actions = within(screen.getByLabelText("Ações"));
    fireEvent.click(actions.getByRole("button", { name: "Pedir Telegram" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/players/jogador-2/telegram`, { commandId: expect.any(String) }));
    expect(await actions.findByText(/Pedimos o Telegram a Jogador 2/)).toBeInTheDocument();
    fireEvent.click(actions.getByRole("button", { name: "Bloquear" }));
    expect(await actions.findByRole("button", { name: "Desbloquear" })).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(`${W}/players/jogador-2/block`, { commandId: expect.any(String), blocked: true });
  });

  it("com Telegram cadastrado o botão abre o contato", async () => {
    const { api } = fakeApi(profileView({ telegram: "meu_nome" }));
    render(<PlayerProfile api={api} worldId="w1" accountId="jogador-2" onClose={vi.fn()} onPlayer={vi.fn()} />);
    const link = await screen.findByRole("link", { name: "Telegram (@meu_nome)" });
    expect(link).toHaveAttribute("href", "https://t.me/meu_nome");
  });

  it("as configurações salvam biografia, Telegram e a sigla", async () => {
    const { api, post } = fakeApi(profileView({ self: true, bio: "Antiga", showPartyPrefix: false }));
    post.mockResolvedValueOnce({ status: "APPLIED", profile: profileView({ self: true, bio: "Nova", telegram: "meu_nome" }) });
    render(<ProfileSettings api={api} worldId="w1" accountId="jogador-2" />);
    const bio = await screen.findByDisplayValue("Antiga");
    fireEvent.change(bio, { target: { value: "Nova" } });
    fireEvent.change(screen.getByLabelText("Telegram"), { target: { value: "@meu_nome" } });
    fireEvent.click(screen.getByLabelText(/Mostrar a sigla do partido/));
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(await screen.findByText("Salvo.")).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(`${W}/me/profile-settings`, {
      commandId: expect.any(String),
      bio: "Nova",
      telegram: "@meu_nome",
      showPartyPrefix: true,
    });
    expect(screen.getByLabelText("Telegram")).toHaveValue("meu_nome");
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
