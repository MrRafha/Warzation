import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import type { AutoView, WarView, WarsView } from "./types";
import { ProfileOpener } from "../profile/PlayerLink";
import { WarsPanel } from "./WarsPanel";

const WARS = "/api/v1/worlds/w1/wars";

function war(overrides: Partial<WarView> = {}): WarView {
  return {
    id: "g1",
    kind: "CONQUISTA",
    attacker: { id: "PI", name: "Piauí" },
    defender: { id: "CE", name: "Ceará" },
    attackerProvince: { id: "pi-teresina", name: "Teresina" },
    targetProvince: { id: "ce-sobral", name: "Sobral" },
    declaredAt: "2026-12-07T10:00:00Z",
    startsAt: "2026-12-07T10:30:00Z",
    endsAt: "2099-12-08T10:30:00Z",
    attackDamage: 0,
    defenseDamage: 0,
    result: null,
    mySide: null,
    myDamage: 0,
    top: [],
    ...overrides,
  };
}

function wars(overrides: Partial<WarsView> = {}): WarsView {
  return {
    active: [war()],
    recent: [],
    freeAttackReadyAt: null,
    attackHpCost: 100,
    location: { id: "pi-teresina", name: "Teresina" },
    auto: null,
    operation: null,
    pills: 30,
    country: null,
    events: [],
    ...overrides,
  };
}

describe("WarsPanel", () => {
  it("ataca da zona de guerra e manda viajar para defender", async () => {
    const me = playerView();
    const get = vi.fn((path: string) => Promise.resolve(path === WARS ? wars() : me));
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      hit: { damage: 600, xp: 60, free: true, casualties: {} },
      wars: wars({ active: [war({ attackDamage: 600, mySide: "ATAQUE", myDamage: 600 })] }),
    });
    const onPlayer = vi.fn();
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={me} onPlayer={onPlayer} />);
    expect(await screen.findByText("Ataque grátis pronto.")).toBeTruthy();
    expect(screen.getByText("Para lutar deste lado, esteja em Sobral.")).toBeTruthy();
    expect(screen.getByRole("button", { name: "Viajar para Sobral" })).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "Atacar" }));
    expect(await screen.findByText("Golpe de 600 de dano, +60 XP (ataque grátis).")).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${WARS}/g1/attack`, expect.objectContaining({ side: "ATAQUE" }));
    expect(screen.getByText("Você já luta do outro lado.")).toBeTruthy();
    expect(onPlayer).toHaveBeenCalledWith(me);
  });

  it("na guerra de evento escolhe o lado com confirmação e golpeia de qualquer lugar", async () => {
    const me = playerView();
    const event = {
      id: "e1",
      name: "Guerra das Cores",
      attackLabel: "Azul",
      defenseLabel: "Vermelho",
      endsAt: "2099-12-08T10:30:00Z",
      attackDamage: 100,
      defenseDamage: 0,
      xpMultiplier: 3,
      prizeMoney: 1000,
      result: null,
      closedAt: null,
      mySide: null,
      myDamage: 0,
      top: [],
    };
    const get = vi.fn((path: string) => Promise.resolve(path === WARS ? wars({ active: [], events: [event] }) : me));
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      hit: { damage: 600, xp: 180, free: true, casualties: {} },
      wars: wars({ active: [], events: [{ ...event, mySide: "DEFESA", myDamage: 600, defenseDamage: 600 }] }),
    });
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={me} onPlayer={vi.fn()} />);
    expect(await screen.findByText(/Azul 100 × Vermelho 0 · XP ×3/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Lutar por Vermelho" }));
    expect(screen.getByText(/O lado não muda até o fim do evento/)).toBeTruthy();
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Confirmar" }));
    expect(await screen.findByText(/Golpe de 600 de dano, \+180 XP/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${WARS}/e1/attack`, { commandId: expect.any(String), side: "DEFESA" });
    expect(screen.getByRole("button", { name: "Golpear por Vermelho" })).toBeTruthy();
  });

  it("lista a contribuição com link para o perfil", async () => {
    const me = playerView();
    const top: WarView["top"] = [{ accountId: "jogador-9", name: "Jogador 9", side: "DEFESA", damage: 1200, hits: 3 }];
    const get = vi.fn((path: string) => Promise.resolve(path === WARS ? wars({ active: [war({ top })] }) : me));
    const open = vi.fn();
    render(
      <ProfileOpener.Provider value={open}>
        <WarsPanel api={{ get } as unknown as ApiClient} worldId="w1" me={me} onPlayer={vi.fn()} />
      </ProfileOpener.Provider>,
    );
    expect(await screen.findByText("Contribuição (1)")).toBeTruthy();
    expect(screen.getByText(/\(defesa\): 1\.200 de dano em 3 golpes/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Jogador 9" }));
    expect(open).toHaveBeenCalledWith("jogador-9");
  });

  it("mostra a preparação e o resultado das últimas guerras", async () => {
    const get = vi.fn().mockResolvedValue(
      wars({
        active: [war({ startsAt: "2099-01-01T00:00:00Z" })],
        recent: [war({ id: "g0", result: "DEFESA", attackDamage: 10, defenseDamage: 20 })],
      }),
    );
    render(
      <WarsPanel
        api={{ get, post: vi.fn() } as unknown as ApiClient}
        worldId="w1"
        me={playerView()}
        onPlayer={vi.fn()}
      />,
    );
    expect((await screen.findAllByText(/Em preparação: a luta começa em/)).length).toBe(2);
    expect(screen.getByText(/a defesa resistiu/)).toBeTruthy();
  });

  it("liga o automático no modo escolhido e entra na operação", async () => {
    const me = playerView();
    const get = vi.fn((path: string) => Promise.resolve(path === WARS ? wars() : me));
    const auto: AutoView = {
      warId: "g1",
      kind: "CONQUISTA",
      side: "ATAQUE",
      mode: "FOCO_TOTAL",
      province: { id: "pi-teresina", name: "Teresina" },
      nextAt: null,
      until: "2099-01-01T00:00:00Z",
    };
    const post = vi.fn((path: string) =>
      Promise.resolve(
        path.endsWith("/operation")
          ? wars({ auto: { ...auto, kind: "OPERACAO", mode: "OPERACAO" }, operation: null })
          : wars({ auto }),
      ),
    );
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={me} onPlayer={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText("Modo do automático"), { target: { value: "FOCO_TOTAL" } });
    fireEvent.click(screen.getAllByRole("button", { name: "Automático" })[0]);
    expect(await screen.findByText(/Automático \(foco total\) no ataque em Teresina/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(
      `${WARS}/g1/auto`,
      expect.objectContaining({ side: "ATAQUE", mode: "FOCO_TOTAL" }),
    );

    fireEvent.click(screen.getByRole("button", { name: "Entrar na operação" }));
    expect(await screen.findByText(/Na operação militar de Teresina/)).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Entrar na operação" })).toBeNull();
  });

  it("mostra a felicidade, abre revolta e luta só como cidadão", async () => {
    const country = {
      id: "PI",
      name: "Piauí",
      happiness: { value: 40, taxes: 60, wars: 0, bonus: 0 },
      revoltBelow: 50,
      revoltProblem: null,
    };
    const revolt = war({
      id: "r1",
      kind: "REVOLTA",
      defender: { id: "PI", name: "Piauí" },
      startsAt: "2000-01-01T00:00:00Z",
    });
    revolt.attacker = { id: "PI", name: "Piauí" };
    const get = vi.fn().mockResolvedValue(wars({ active: [], country }));
    const post = vi
      .fn()
      .mockResolvedValue(
        wars({ active: [revolt], country: { ...country, revoltProblem: "já há uma revolta no país" } }),
      );
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={playerView()} onPlayer={vi.fn()} />);
    expect(await screen.findByText("40")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Abrir revolta" }));
    expect(await screen.findByRole("listitem", { name: "Revolta em Piauí" })).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${WARS}/revolt`, expect.objectContaining({ commandId: expect.any(String) }));
    expect(screen.getByText(/Não dá: já há uma revolta no país/)).toBeTruthy();
    expect(screen.getByRole("button", { name: "Lutar pelos rebeldes" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Viajar para/ })).toBeNull();
  });

  it("o chefe de Estado aceita o cessar-fogo proposto pelo outro lado", async () => {
    const proposed = war({ startsAt: "2000-01-01T00:00:00Z", ceasefireBy: "CE", negotiatorFor: "PI" });
    const get = vi.fn((path: string) => Promise.resolve(path === WARS ? wars({ active: [proposed] }) : playerView()));
    const post = vi.fn().mockResolvedValue(wars({ active: [], recent: [war({ id: "g1", result: "CESSAR_FOGO" })] }));
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={playerView()} onPlayer={vi.fn()} />);
    expect(await screen.findByText(/Ceará propôs/)).toBeTruthy();
    expect(screen.getByRole("button", { name: "Recusar cessar-fogo" })).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Aceitar cessar-fogo" }));
    expect(await screen.findByText(/cessar-fogo assinado/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${WARS}/g1/ceasefire`, expect.objectContaining({ action: "ACEITAR" }));
  });

  it("abre a sala da guerra com pódio, partidos, gráfico e chat", async () => {
    const me = playerView();
    const room = {
      warId: "g1",
      fighters: [
        { accountId: "a", name: "Ana", partyAcronym: "PS", side: "ATAQUE", damage: 900, hits: 3 },
        { accountId: "b", name: "Beto", partyAcronym: null, side: "DEFESA", damage: 500, hits: 2 },
      ],
      parties: [
        { partyId: "p1", name: "Partido do Sertão", acronym: "PS", side: "ATAQUE", damage: 900, fighters: 1 },
        { partyId: null, name: "Sem partido", acronym: null, side: "DEFESA", damage: 500, fighters: 1 },
      ],
      hours: [{ hour: "2026-12-07T11:00:00Z", attack: 900, defense: 500 }],
      chat: { open: true, nextPostAt: null, messages: [] },
    };
    const get = vi.fn((path: string): Promise<unknown> =>
      Promise.resolve(path === WARS ? wars({ active: [war({ attackDamage: 900, defenseDamage: 500 })] })
        : path === `${WARS}/g1/room` ? room : me),
    );
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      room: {
        ...room,
        chat: {
          ...room.chat,
          messages: [{ id: "m1", author: { accountId: me.accountId, name: "Jogador 1" }, body: "Avante!", postedAt: "2026-12-07T11:05:00Z", reportedByMe: false }],
        },
      },
    });
    render(<WarsPanel api={{ get, post } as unknown as ApiClient} worldId="w1" me={me} onPlayer={vi.fn()} />);
    fireEvent.click(await screen.findByRole("button", { name: "Abrir a guerra" }));

    const podium = within(await screen.findByRole("list", { name: "Pódio" }));
    expect(podium.getByText("1º").parentElement).toHaveTextContent("Ana");
    expect(screen.getByRole("img", { name: "Ataque com 64% do dano, defesa com 36%" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("tab", { name: "Por partido" }));
    expect(within(screen.getByRole("list", { name: "Danos por partido" })).getByText("[PS] Partido do Sertão"))
      .toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Gráfico de dano por hora" })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Mensagem para a guerra"), { target: { value: "Avante!" } });
    fireEvent.click(screen.getByRole("button", { name: "Enviar" }));
    expect(await screen.findByText("Avante!")).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(`${WARS}/g1/chat`, { commandId: expect.any(String), body: "Avante!" });

    // A própria mensagem não tem ⚑; a de outro pede confirmação antes de denunciar.
    expect(screen.queryByRole("button", { name: /Denunciar mensagem de Jogador 1/ })).not.toBeInTheDocument();
    post.mockResolvedValueOnce({
      ...room,
      chat: {
        ...room.chat,
        messages: [{ id: "m2", author: { accountId: "b", name: "Beto" }, body: "Fujam", postedAt: "2026-12-07T11:06:00Z", reportedByMe: true }],
      },
    });
    get.mockImplementation((path: string) =>
      Promise.resolve(path === `${WARS}/g1/room` ? {
        ...room,
        chat: {
          ...room.chat,
          messages: [{ id: "m2", author: { accountId: "b", name: "Beto" }, body: "Fujam", postedAt: "2026-12-07T11:06:00Z", reportedByMe: false }],
        },
      } : path === WARS ? wars({ active: [war({ attackDamage: 900, defenseDamage: 500 })] }) : me),
    );
    fireEvent.click(screen.getByRole("button", { name: "‹ Voltar às guerras" }));
    fireEvent.click(await screen.findByRole("button", { name: "Abrir a guerra" }));
    fireEvent.click(await screen.findByRole("button", { name: "Denunciar mensagem de Beto" }));
    fireEvent.click(screen.getByRole("button", { name: "Confirmar denúncia" }));
    expect(await screen.findByText(/⚑ denunciada/)).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(`${WARS}/g1/chat/m2/report`, { commandId: expect.any(String) });

    fireEvent.click(screen.getByRole("button", { name: "‹ Voltar às guerras" }));
    expect(screen.getByRole("button", { name: "Abrir a guerra" })).toBeInTheDocument();
  });
});
