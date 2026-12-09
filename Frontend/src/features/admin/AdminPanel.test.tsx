import { fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { isAdminPath } from "../../App";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { worldView } from "../../test/worldFixtures";
import { AdminPanel } from "./AdminPanel";
import { toCsv } from "./AdminMetrics";
import type { AdminPlayer, Metrics } from "./adminApi";

const rate = (total: number, count: number, percent: number | null) => ({ total, count, percent });
const metrics: Metrics = {
  worldId: "w1",
  worldName: "Mundo de teste",
  takenAt: "2026-12-08T12:00:00Z",
  players: { joined: 3, inWorld: 3, activeToday: 2, activeLast7Days: 2 },
  retention: { d1: rate(3, 1, 33.3), d7: rate(3, 2, 66.7), d30: rate(0, 0, null) },
  newcomersWithOffice: rate(3, 1, 33.3),
  damage: { fighters: 3, top10Average: 1000, median: 100, ratio: 10 },
  warXpTotal: 30,
  warXpPerPlayer: 10,
  wars: { closed: 2, conquestsClosed: 1, conquestsWithoutAttackers: 1, revoltsWon: 1 },
  happiness: { allCountries: 75, countriesAtWar: 2, atWar: 60 },
  power: { countriesWithHead: 1, distinctParties: 0 },
};

const TOKEN = { headers: { "X-Admin-Token": "segredo" } };

const players: AdminPlayer[] = [
  {
    accountId: "jogador-1",
    name: "Ana",
    countryId: "MA",
    provinceId: "ma-sao-luis",
    level: 3,
    money: 1500,
    diamonds: 20,
    joinedAt: "2026-12-08T10:00:00Z",
    lastSeenAt: "2026-12-08T11:00:00Z",
    leftAt: null,
    banned: false,
  },
  {
    accountId: "jogador-2",
    name: "Bia",
    countryId: "PI",
    provinceId: "pi-teresina",
    level: 1,
    money: 500,
    diamonds: 0,
    joinedAt: "2026-12-08T10:30:00Z",
    lastSeenAt: null,
    leftAt: "2026-12-08T12:00:00Z",
    banned: false,
  },
];

function fakeApi({ get, post }: { get?: ReturnType<typeof vi.fn>; post?: ReturnType<typeof vi.fn> } = {}) {
  const getMock =
    get ??
    vi.fn((path: string) => {
      if (path === "/api/v1/scenarios") {
        return Promise.resolve([{ id: "nordeste-teste", name: "Nordeste", provinces: 20 }]);
      }
      if (path.endsWith("/players")) {
        return Promise.resolve(players);
      }
      if (path.endsWith("/chat")) {
        return Promise.resolve([
          {
            id: "m1",
            countryId: "PI",
            authorId: "jogador-2",
            authorName: "Bia",
            body: "mensagem ofensiva",
            postedAt: "2026-12-08T10:00:00Z",
            reports: 2,
          },
          {
            id: "m2",
            countryId: null,
            warId: "g1",
            authorId: "jogador-3",
            authorName: "Caio",
            body: "provocação na guerra",
            postedAt: "2026-12-08T09:00:00Z",
            reports: 1,
          },
        ]);
      }
      if (path.endsWith("/articles")) {
        return Promise.resolve([
          {
            id: "a1",
            authorId: "jogador-2",
            authorName: "Bia",
            language: "PT",
            title: "Texto ruim",
            excerpt: "Um texto",
            createdAt: "2026-12-08T10:00:00Z",
            inNewspaper: false,
            comments: 0,
          },
        ]);
      }
      if (path.endsWith("/bans")) {
        return Promise.resolve([
          { accountId: "jogador-3", name: "Caio", bannedAt: "2026-12-08T09:00:00Z", reason: "spam" },
        ]);
      }
      if (path.endsWith("/metrics")) {
        return Promise.resolve(metrics);
      }
      if (path.endsWith("/metrics/history")) {
        return Promise.resolve([{ takenOn: "2026-12-08", takenAt: metrics.takenAt, data: metrics }]);
      }
      return Promise.resolve([worldView()]);
    });
  const postMock = post ?? vi.fn().mockResolvedValue({ status: "APPLIED", world: worldView() });
  return { api: { get: getMock, post: postMock } as unknown as ApiClient, get: getMock, post: postMock };
}

async function signIn() {
  fireEvent.change(screen.getByLabelText("Token do admin"), { target: { value: " segredo " } });
  fireEvent.click(screen.getByRole("button", { name: "Entrar" }));
  await screen.findByRole("table", { name: "Mundos" });
}

afterEach(() => sessionStorage.clear());

describe("AdminPanel (Docs/06, seção 8, partes 1 a 4)", () => {
  it("só responde na rota /admin", () => {
    expect(isAdminPath("/admin")).toBe(true);
    expect(isAdminPath("/admin/")).toBe(true);
    expect(isAdminPath("/")).toBe(false);
    expect(isAdminPath("/administrar")).toBe(false);
  });

  it("pede o token, guarda só na aba e manda no cabeçalho", async () => {
    const { api, get } = fakeApi();
    render(<AdminPanel api={api} />);
    await signIn();
    expect(sessionStorage.getItem("warzation.adminToken")).toBe("segredo");
    expect(get).toHaveBeenCalledWith("/api/v1/admin/worlds", TOKEN);
    expect(screen.getByRole("cell", { name: worldView().name })).toBeInTheDocument();
  });

  it("com token errado, volta ao login e esquece o token", async () => {
    const get = vi.fn().mockRejectedValue(new ApiError("http", "Token de admin inválido", 401));
    render(<AdminPanel api={fakeApi({ get }).api} />);
    fireEvent.change(screen.getByLabelText("Token do admin"), { target: { value: "errado" } });
    fireEvent.click(screen.getByRole("button", { name: "Entrar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Token de admin inválido");
    expect(sessionStorage.getItem("warzation.adminToken")).toBeNull();
  });

  it("abre mundo com o mapa escolhido", async () => {
    const { api, post } = fakeApi();
    render(<AdminPanel api={api} />);
    await signIn();
    await screen.findByRole("option", { name: /Nordeste/ });
    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: "Mundo do teste" } });
    fireEvent.click(screen.getByRole("button", { name: "Abrir mundo" }));
    expect(await screen.findByRole("status")).toHaveTextContent("aberto");
    expect(post).toHaveBeenCalledWith(
      "/api/v1/admin/worlds",
      { commandId: expect.any(String), scenarioId: "nordeste-teste", name: "Mundo do teste" },
      TOKEN,
    );
  });

  it("lista os jogadores do mundo e encerra só depois de confirmar", async () => {
    const post = vi.fn().mockResolvedValue({ ...worldView(), status: "FINISHED" });
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("button", { name: `Ver jogadores de ${worldView().name}` }));
    const table = await screen.findByRole("table", { name: `Jogadores de ${worldView().name}` });
    expect(within(table).getByText("Ana")).toBeInTheDocument();
    expect(within(table).getByText(/^Saiu em/)).toBeInTheDocument();
    expect(screen.getByText("1 no mundo, 1 saíram")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Encerrar mundo" }));
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: `Confirmar: encerrar ${worldView().name}` }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/finish`, {}, TOKEN),
    );
  });

  it("abre guerra de evento; campos vazios ficam com o padrão das regras", async () => {
    const post = vi.fn().mockResolvedValue({
      warId: "g1",
      name: "Guerra das Cores",
      attackLabel: "Azul",
      defenseLabel: "Vermelho",
      startsAt: "2026-12-08T10:00:00Z",
      endsAt: "2026-12-09T10:00:00Z",
      xpMultiplier: 2,
      prizeMoney: 0,
    });
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("tab", { name: "Guerra de evento" }));
    fireEvent.change(screen.getByLabelText("Nome da guerra"), { target: { value: "Guerra das Cores" } });
    fireEvent.change(screen.getByLabelText("Lado de ataque"), { target: { value: "Azul" } });
    fireEvent.change(screen.getByLabelText("Lado de defesa"), { target: { value: "Vermelho" } });
    fireEvent.change(screen.getByLabelText("Multiplicador de XP"), { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Abrir guerra" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Azul contra Vermelho");
    expect(post).toHaveBeenCalledWith(
      `/api/v1/admin/worlds/${worldView().id}/event-wars`,
      {
        name: "Guerra das Cores",
        attackLabel: "Azul",
        defenseLabel: "Vermelho",
        hours: undefined,
        xpMultiplier: 2,
        prizeMoney: undefined,
      },
      TOKEN,
    );
  });

  it("mostra as métricas do mundo e guarda a foto de hoje", async () => {
    const post = vi.fn().mockResolvedValue({ takenOn: "2026-12-08", takenAt: metrics.takenAt, data: metrics });
    const { api, get } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("tab", { name: "Métricas" }));
    expect(await screen.findByText("66,7% (2 de 3)", { selector: "dd" })).toBeInTheDocument();
    expect(screen.getByText("sem grupo ainda")).toBeInTheDocument();
    expect(screen.getByText("10×", { selector: "dd" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/metrics`, TOKEN);
    expect(screen.getByRole("table", { name: "Fotos diárias" })).toHaveTextContent("2026-12-08");

    fireEvent.click(screen.getByRole("button", { name: "Guardar foto agora" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/metrics/snapshot`, {}, TOKEN),
    );
  });

  it("o CSV tem uma linha por dia e deixa vazio o que não dá para medir", () => {
    const csv = toCsv([{ takenOn: "2026-12-08", takenAt: metrics.takenAt, data: metrics }]).split("\n");
    expect(csv[0]).toMatch(/^dia,entraram,no_mundo,/);
    expect(csv[1]).toMatch(/^2026-12-08,3,3,2,2,33\.3,66\.7,,33\.3,1000,100,10,/);
  });

  it("expulsa e bane da lista de jogadores, só depois de confirmar", async () => {
    const post = vi.fn((path: string) =>
      Promise.resolve(path.endsWith("/kick") ? players : { accountId: "jogador-1", name: "Ana", bannedAt: "x", reason: "spam" }),
    );
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("button", { name: `Ver jogadores de ${worldView().name}` }));
    await screen.findByRole("table", { name: `Jogadores de ${worldView().name}` });
    // Quem já saiu não tem Expulsar.
    expect(screen.queryByRole("button", { name: "Expulsar Bia" })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Expulsar Ana" }));
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Confirmar expulsão" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/players/jogador-1/kick`, {}, TOKEN),
    );
    expect(await screen.findByRole("status")).toHaveTextContent("Ana foi expulso");

    fireEvent.click(screen.getByRole("button", { name: "Banir Ana" }));
    fireEvent.change(screen.getByLabelText(/Motivo/), { target: { value: "spam" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirmar banimento" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/admin/accounts/jogador-1/ban", { reason: "spam" }, TOKEN),
    );
  });

  it("apaga mensagem do chat e artigo e libera conta banida", async () => {
    const post = vi.fn().mockResolvedValue([]);
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("tab", { name: "Moderação" }));
    expect(await screen.findByText("mensagem ofensiva")).toBeInTheDocument();
    expect(screen.getByText("2 denúncias")).toBeInTheDocument();
    expect(screen.getByText("provocação na guerra").closest("li")).toHaveTextContent("chat da guerra");

    fireEvent.click(screen.getByRole("button", { name: "Apagar mensagem de Bia" }));
    fireEvent.click(screen.getByRole("button", { name: "Confirmar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/chat/m1/remove`, {}, TOKEN),
    );
    expect(await screen.findByText("Nenhuma mensagem.")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Apagar artigo Texto ruim" }));
    fireEvent.click(screen.getByRole("button", { name: "Confirmar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`/api/v1/admin/worlds/${worldView().id}/articles/a1/delete`, {}, TOKEN),
    );
    expect(await screen.findByText("Nenhum artigo.")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Liberar Caio" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith("/api/v1/admin/accounts/jogador-3/unban", {}, TOKEN));
  });

  it("dá dinheiro com motivo e mostra o saldo novo", async () => {
    const post = vi.fn().mockResolvedValue({ ...players[0], money: 4000 });
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("button", { name: `Ver jogadores de ${worldView().name}` }));
    await screen.findByRole("table", { name: `Jogadores de ${worldView().name}` });
    fireEvent.click(screen.getByRole("button", { name: "Ajustar dinheiro de Ana" }));
    const confirm = screen.getByRole("button", { name: "Confirmar ajuste" });
    expect(confirm).toBeDisabled();
    fireEvent.change(screen.getByLabelText("Valor (R$)"), { target: { value: "2500" } });
    expect(confirm).toBeDisabled(); // sem motivo
    fireEvent.change(screen.getByLabelText(/Motivo \(fica/), { target: { value: "compensação" } });
    fireEvent.click(confirm);
    expect(await screen.findByRole("status")).toHaveTextContent("Saldo:");
    expect(post).toHaveBeenCalledWith(
      `/api/v1/admin/worlds/${worldView().id}/players/jogador-1/money`,
      { amount: 2500, reason: "compensação" },
      TOKEN,
    );
  });

  it("dá diamantes com motivo e mostra quantos o jogador tem", async () => {
    const post = vi.fn().mockResolvedValue({ ...players[0], diamonds: 300 });
    const { api } = fakeApi({ post });
    render(<AdminPanel api={api} />);
    await signIn();
    fireEvent.click(screen.getByRole("button", { name: `Ver jogadores de ${worldView().name}` }));
    await screen.findByRole("table", { name: `Jogadores de ${worldView().name}` });
    fireEvent.click(screen.getByRole("button", { name: "Ajustar diamantes de Ana" }));
    fireEvent.change(screen.getByLabelText("Diamantes"), { target: { value: "300" } });
    fireEvent.change(screen.getByLabelText(/Motivo \(fica/), { target: { value: "prêmio do evento" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirmar ajuste" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Deu 300 diamantes para Ana. Agora tem 300.");
    expect(post).toHaveBeenCalledWith(
      `/api/v1/admin/worlds/${worldView().id}/players/jogador-1/diamonds`,
      { amount: 300, reason: "prêmio do evento" },
      TOKEN,
    );
  });

  it("publica e tira o aviso para todos", async () => {
    const withNotice = { ...worldView(), notice: { text: "Manutenção às 22h", at: "2026-12-08T20:00:00Z" } };
    let current = worldView();
    const get = vi.fn((path: string) =>
      Promise.resolve(path === "/api/v1/scenarios" ? [] : [current]),
    );
    const post = vi.fn((_path: string, body: { text: string }) => {
      current = body.text ? withNotice : worldView();
      return Promise.resolve(current);
    });
    render(<AdminPanel api={fakeApi({ get, post }).api} />);
    await signIn();
    fireEvent.click(screen.getByRole("tab", { name: "Aviso" }));
    expect(screen.getByText("Nenhum aviso no ar neste mundo.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Texto do aviso"), { target: { value: " Manutenção às 22h " } });
    fireEvent.click(screen.getByRole("button", { name: "Publicar aviso" }));
    expect(await screen.findByText(/No ar desde/)).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(
      `/api/v1/admin/worlds/${worldView().id}/notice`,
      { text: "Manutenção às 22h" },
      TOKEN,
    );
    fireEvent.click(screen.getByRole("button", { name: "Tirar aviso" }));
    expect(await screen.findByText("Nenhum aviso no ar neste mundo.")).toBeInTheDocument();
  });
});
