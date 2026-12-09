import { fireEvent, render, screen, within } from "@testing-library/react";
import { act } from "react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { RealtimeClient } from "../../lib/realtimeClient";
import { FakeSocket, fakeSocketFactory } from "../../test/fakeSocket";
import { loadFixtureScenario } from "../../test/scenarioFixture";
import { provinceView, rulesView } from "../../test/economyFixtures";
import { playerView, playerWithClass, worldMap, worldView } from "../../test/worldFixtures";
import { politicsView } from "../../test/politicsFixtures";
import { WorldScreen } from "./WorldScreen";

const homeView = {
  rank: { countryId: "PI", countryName: "Piauí", position: 2, of: 5 },
  stats: { wars: 1, provinces: 9, countries: 9, parties: 3, players: 20, factories: 7, activeToday: 4 },
  news: Array.from({ length: 10 }, (_, i) => ({
    seq: 20 - i,
    kind: i === 0 ? "GUERRA" : "PARTIDO",
    at: new Date().toISOString(),
    text: i === 0 ? "Piauí declarou guerra a Ceará por Fortaleza." : `Fundado o partido P${i}.`,
  })),
};

function fakeApi() {
  const get = vi.fn(async (path: string): Promise<unknown> =>
    path.endsWith("/home")
      ? homeView
      : path.includes("/news?")
        ? [...homeView.news, { seq: 1, kind: "ELEICAO", at: new Date().toISOString(), text: "Notícia antiga." }]
        : path.endsWith("/rules")
      ? rulesView()
      : path.endsWith("/map")
        ? worldMap()
        : path.endsWith("/me")
          ? playerWithClass()
          : path.includes("/provinces/")
            ? provinceView()
            : path.includes("/factories")
              ? []
              : worldView(),
  );
  const post = vi.fn().mockResolvedValue({});
  return { api: { get, post } as unknown as ApiClient, get, post };
}

async function renderScreen(realtime: RealtimeClient | null = null) {
  const fake = fakeApi();
  const onBack = vi.fn();
  const onLeft = vi.fn();
  render(
    <WorldScreen
      api={fake.api}
      worldId="w1"
      loadScenario={loadFixtureScenario}
      onBack={onBack}
      onLeft={onLeft}
      realtime={realtime}
    />,
  );
  await screen.findByRole("region", { name: "Seu jogador" });
  return { ...fake, onBack, onLeft };
}

function panel() {
  return within(screen.getByRole("dialog", { name: "Província selecionada" }));
}

describe("WorldScreen", () => {
  it("no primeiro acesso pede a classe antes do resto do jogo", async () => {
    const fake = fakeApi();
    const me = playerView();
    fake.get.mockImplementation(async (path: string) =>
      path.endsWith("/me") ? me : path.endsWith("/rules") ? rulesView() : path.endsWith("/map") ? worldMap() : worldView(),
    );
    fake.post.mockResolvedValue({ status: "APPLIED", player: playerWithClass() });
    render(<WorldScreen api={fake.api} worldId="w1" loadScenario={loadFixtureScenario} onBack={vi.fn()}
      onLeft={vi.fn()} realtime={null} />);
    expect(await screen.findByRole("heading", { name: "Bem-vindo" })).toBeInTheDocument();
    expect(screen.getByText(/Você começa em/)).toBeInTheDocument();
    const card = within(screen.getByLabelText("Classe"));
    fireEvent.click(card.getByRole("radio", { name: /Militar/ }));
    fireEvent.click(card.getByRole("button", { name: "Escolher classe" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith("/api/v1/worlds/w1/me/class", { commandId: expect.any(String), playerClass: "MILITAR" }),
    );
    expect(await screen.findByRole("region", { name: "Seu jogador" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Bem-vindo" })).not.toBeInTheDocument();
  });

  it("mostra o cartão do jogador e o emprego no Início", async () => {
    await renderScreen();

    expect(screen.getByRole("heading", { name: "Início" })).toBeInTheDocument();
    const card = within(screen.getByRole("region", { name: "Seu jogador" }));
    expect(card.getByRole("heading", { name: "Jogador 1" })).toBeInTheDocument();
    expect(card.getByText(/R\$\s?5\.000/)).toBeInTheDocument();
    expect(card.getByRole("button", { name: "Cidadania Piauí" })).toBeInTheDocument();
    const job = within(screen.getByRole("region", { name: "Emprego" }));
    expect(job.getByText("Sem emprego")).toBeInTheDocument();
    fireEvent.click(job.getByRole("button", { name: "Procurar trabalho" }));
    expect(screen.getByRole("button", { name: "Fábricas da região" })).toHaveAttribute("aria-current", "page");
  });

  async function openMap() {
    fireEvent.click(screen.getByRole("button", { name: "Mapa" }));
    await screen.findByRole("group", { name: /Mapa/ });
  }

  it("colore o mapa por país e destaca onde o jogador está", async () => {
    await renderScreen();
    await openMap();

    const teresina = document.querySelector('[data-province-id="pi-teresina"]')!;
    const salvador = document.querySelector('[data-province-id="ba-salvador"]')!;
    expect(teresina.getAttribute("fill")).not.toBe(salvador.getAttribute("fill"));
    expect(teresina).toHaveClass("marked");
    const legend = within(screen.getByRole("list", { name: "Legenda de donos" }));
    expect(legend.getByText("Bahia")).toBeInTheDocument();

    fireEvent.click(teresina);
    expect(panel().getByText("Piauí", { selector: "dd" })).toBeInTheDocument();
    expect(panel().getByText("Você está aqui")).toBeInTheDocument();

    fireEvent.click(salvador);
    expect(panel().getByText("Bahia", { selector: "dd" })).toBeInTheDocument();
    expect(panel().queryByText("Você está aqui")).not.toBeInTheDocument();
  });

  it("sai do mundo e avisa quem abriu a tela", async () => {
    const { post, onLeft } = await renderScreen();

    fireEvent.click(screen.getByRole("button", { name: "Menu" }));
    fireEvent.click(within(screen.getByRole("dialog", { name: "Menu" })).getByRole("button", { name: "Sair do mundo" }));

    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/worlds/w1/leave", { commandId: expect.any(String) }),
    );
    await vi.waitFor(() => expect(onLeft).toHaveBeenCalled());
  });

  it("entra no canal do mundo e aplica o WORLD_STATE recebido", async () => {
    FakeSocket.reset();
    const realtime = new RealtimeClient("ws://test/ws", fakeSocketFactory, "meu-token");
    await renderScreen(realtime);

    const socket = FakeSocket.latest();
    act(() => socket.serverOpen());
    expect(socket.sent.map((m) => m.type)).toEqual(["AUTHENTICATE", "JOIN_WORLD"]);

    act(() =>
      socket.serverSend({
        type: "WORLD_STATE",
        id: "s1",
        roomId: "w1",
        payload: {
          world: worldView({ players: 3 }),
          map: worldMap({ provinces: [{ id: "pi-teresina", countryId: "BA" }] }),
        },
      }),
    );
    await openMap();
    fireEvent.click(document.querySelector('[data-province-id="pi-teresina"]')!);
    expect(panel().getByText("Bahia", { selector: "dd" })).toBeInTheDocument();
  });

  it("moldura: 6 abas embaixo, barra de cima por tela e menu lateral", async () => {
    await renderScreen();
    const tabs = within(screen.getByRole("navigation", { name: "Telas do mundo" }));
    expect(tabs.getAllByRole("button").map((b) => b.textContent)).toEqual([
      "Início",
      "Guerras",
      "Mapa",
      "Negócios",
      "Imprensa",
      "Perfil",
    ]);
    expect(tabs.getByRole("button", { name: "Início" })).toHaveAttribute("aria-current", "page");

    // Negócios mostra dinheiro e diamantes na barra de cima.
    fireEvent.click(tabs.getByRole("button", { name: "Negócios" }));
    expect(screen.getByText("Negócios", { selector: ".frame-title" })).toBeInTheDocument();
    expect(screen.getByText(/diamantes/, { selector: ".frame-wallet" })).toBeInTheDocument();

    // O menu abre as telas que saíram das abas, com Voltar.
    fireEvent.click(tabs.getByRole("button", { name: "Início" }));
    fireEvent.click(screen.getByRole("button", { name: "Menu" }));
    const menu = within(screen.getByRole("dialog", { name: "Menu" }));
    expect(menu.getByText("Gestão")).toBeInTheDocument();
    fireEvent.click(menu.getByRole("button", { name: /Mercado/ }));
    expect(screen.queryByRole("dialog", { name: "Menu" })).not.toBeInTheDocument();
    expect(screen.getByText("Mercado", { selector: ".frame-title" })).toBeInTheDocument();
    expect(tabs.getByRole("button", { name: "Início" })).not.toHaveAttribute("aria-current");
    fireEvent.click(screen.getByRole("button", { name: "‹ Voltar" }));
    expect(screen.getByRole("heading", { name: "Início" })).toBeInTheDocument();

    // Esc fecha o menu.
    fireEvent.click(screen.getByRole("button", { name: "Menu" }));
    fireEvent.keyDown(window, { key: "Escape" });
    expect(screen.queryByRole("dialog", { name: "Menu" })).not.toBeInTheDocument();
  });

  it("chat flutuante: conta as novas do país e abre país e mensagens", async () => {
    FakeSocket.reset();
    const realtime = new RealtimeClient("ws://test/ws", fakeSocketFactory, "meu-token");
    await renderScreen(realtime);
    const socket = FakeSocket.latest();
    act(() => socket.serverOpen());
    act(() => socket.serverSend({ type: "COUNTRY_CHAT", id: "c1", roomId: "w1", payload: { countryId: "PI" } }));
    fireEvent.click(screen.getByRole("button", { name: "Chat (1 não lidas)" }));

    const chat = within(screen.getByRole("dialog", { name: "Chat" }));
    expect(chat.getByRole("tab", { name: "País" })).toHaveAttribute("aria-selected", "true");
    // Com a sala do país aberta, as novas foram vistas.
    expect(screen.getByRole("button", { name: "Chat" })).toBeInTheDocument();
    fireEvent.click(chat.getByRole("tab", { name: "Mensagens" }));
    expect(chat.getByRole("tab", { name: "Mensagens" })).toHaveAttribute("aria-selected", "true");
    fireEvent.keyDown(window, { key: "Escape" });
    expect(screen.queryByRole("dialog", { name: "Chat" })).not.toBeInTheDocument();
  });

  it("busca global: província abre no mapa, país e partido abrem a página", async () => {
    const { get } = await renderScreen();
    const search = async (term: string) => {
      fireEvent.click(screen.getByRole("button", { name: "Buscar" }));
      const dialog = within(screen.getByRole("dialog", { name: "Busca" }));
      fireEvent.change(dialog.getByRole("searchbox"), { target: { value: term } });
      fireEvent.click(dialog.getByRole("button", { name: "Buscar" }));
      return dialog;
    };

    // O próprio país abre a página do país com as ações.
    let dialog = await search("piaui");
    fireEvent.click(within(await dialog.findByRole("region", { name: "Países" })).getByRole("button", { name: /Piauí/ }));
    expect(screen.queryByRole("dialog", { name: "Busca" })).not.toBeInTheDocument();
    expect(screen.getByText("Meu país", { selector: ".frame-title" })).toBeInTheDocument();

    // Outro país abre a página só de leitura.
    fireEvent.click(within(screen.getByRole("navigation", { name: "Telas do mundo" })).getByRole("button", { name: "Início" }));
    get.mockImplementation(async (path: string) =>
      path.endsWith("/countries/PE/politics") ? politicsView({ countryId: "PE", countryName: "Pernambuco" })
        : path.includes("/parties") ? [] : path.endsWith("/me") ? playerWithClass() : path.endsWith("/map") ? worldMap()
        : path.endsWith("/rules") ? rulesView() : worldView(),
    );
    dialog = await search("pernambuco");
    fireEvent.click(within(await dialog.findByRole("region", { name: "Países" })).getByRole("button", { name: /Pernambuco/ }));
    expect(screen.getByText("País", { selector: ".frame-title" })).toBeInTheDocument();
    expect(await screen.findByRole("region", { name: "País Pernambuco" })).toBeInTheDocument();
    expect(screen.getByText("Nenhum partido com sede neste país.")).toBeInTheDocument();
  });

  it("lugares: habilidades no perfil, atalhos em Negócios e Declarar guerra", async () => {
    await renderScreen();
    const tabs = within(screen.getByRole("navigation", { name: "Telas do mundo" }));

    fireEvent.click(tabs.getByRole("button", { name: "Perfil" }));
    expect(await screen.findByText("Habilidades", { selector: "h2" })).toBeInTheDocument();

    fireEvent.click(tabs.getByRole("button", { name: "Negócios" }));
    expect(screen.getByRole("button", { name: "Fábricas da região" })).toHaveAttribute("aria-current", "page");
    fireEvent.click(screen.getByRole("button", { name: "Leilões" }));
    expect(screen.getByText("Leilões", { selector: ".frame-title" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "‹ Voltar" }));
    fireEvent.click(screen.getByRole("button", { name: "Ir ao mercado" }));
    expect(screen.getByText("Mercado", { selector: ".frame-title" })).toBeInTheDocument();

    // Tocar no saldo abre o histórico econômico (T4).
    fireEvent.click(tabs.getByRole("button", { name: "Negócios" }));
    fireEvent.click(screen.getByRole("button", { name: /abrir o histórico econômico/ }));
    expect(screen.getByText("Histórico econômico", { selector: ".frame-title" })).toBeInTheDocument();

    fireEvent.click(tabs.getByRole("button", { name: "Guerras" }));
    fireEvent.click(screen.getByRole("button", { name: "Declarar guerra" }));
    expect(screen.getByText("Declarar guerra", { selector: ".frame-title" })).toBeInTheDocument();

    // O país da cidadania abre a página do país.
    fireEvent.click(tabs.getByRole("button", { name: "Início" }));
    fireEvent.click(within(screen.getByRole("region", { name: "Seu jogador" })).getByRole("button", { name: "Cidadania Piauí" }));
    expect(screen.getByText("Meu país", { selector: ".frame-title" })).toBeInTheDocument();
  });

  it("Início: posição no país, situação mundial e notícias com mais notícias", async () => {
    const { get } = await renderScreen();
    const card = within(screen.getByRole("region", { name: "Seu jogador" }));
    expect(await card.findByText(/Nº/)).toHaveTextContent("Nº 2/5");
    const stats = within(screen.getByRole("list", { name: "Mais números do mundo" }));
    expect(stats.getByText("ativos hoje").previousSibling).toHaveTextContent("4");

    const news = within(screen.getByRole("region", { name: "Notícias" }));
    expect(news.getByText("Piauí declarou guerra a Ceará por Fortaleza.")).toBeInTheDocument();
    fireEvent.click(news.getByRole("button", { name: "Mais notícias" }));
    expect(await news.findByText("Notícia antiga.")).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith("/api/v1/worlds/w1/news?limit=50");
    expect(news.queryByRole("button", { name: "Mais notícias" })).not.toBeInTheDocument();

    fireEvent.click(card.getByRole("button", { name: "Cidadania Piauí" }));
    expect(screen.getByText("Meu país", { selector: ".frame-title" })).toBeInTheDocument();
  });
});
