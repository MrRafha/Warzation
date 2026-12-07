import { fireEvent, render, screen, within } from "@testing-library/react";
import { act } from "react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { RealtimeClient } from "../../lib/realtimeClient";
import { FakeSocket, fakeSocketFactory } from "../../test/fakeSocket";
import { loadFixtureScenario } from "../../test/scenarioFixture";
import { provinceView, rulesView } from "../../test/economyFixtures";
import { playerView, worldMap, worldView } from "../../test/worldFixtures";
import { WorldScreen } from "./WorldScreen";

function fakeApi() {
  const get = vi.fn(async (path: string) =>
    path.endsWith("/rules")
      ? rulesView()
      : path.endsWith("/map")
        ? worldMap()
        : path.endsWith("/me")
          ? playerView()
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
  await screen.findByRole("list", { name: "Seu jogador" });
  return { ...fake, onBack, onLeft };
}

function panel() {
  return within(screen.getByRole("complementary", { name: "Província selecionada" }));
}

describe("WorldScreen", () => {
  it("mostra a temporada e o cartão do jogador", async () => {
    await renderScreen();

    expect(screen.getByRole("heading", { name: "Mundo de teste" })).toBeInTheDocument();
    expect(screen.getByText(/dia 3 · 2\/300 jogadores/)).toBeInTheDocument();
    const card = within(screen.getByRole("list", { name: "Seu jogador" }));
    expect(card.getByText(/100\/100/)).toBeInTheDocument();
    expect(card.getByText(/R\$\s?5\.000/)).toBeInTheDocument();
    expect(card.getByText(/Piauí/)).toBeInTheDocument();
    expect(card.getByText(/Teresina/)).toBeInTheDocument();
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
    expect(panel().getByText("está aqui")).toBeInTheDocument();

    fireEvent.click(salvador);
    expect(panel().getByText("Bahia", { selector: "dd" })).toBeInTheDocument();
    expect(panel().queryByText("está aqui")).not.toBeInTheDocument();
  });

  it("sai do mundo e avisa quem abriu a tela", async () => {
    const { post, onLeft } = await renderScreen();

    fireEvent.click(screen.getByRole("button", { name: "Sair do mundo" }));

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
    expect(screen.getByText(/3\/300 jogadores/)).toBeInTheDocument();
    await openMap();
    fireEvent.click(document.querySelector('[data-province-id="pi-teresina"]')!);
    expect(panel().getByText("Bahia", { selector: "dd" })).toBeInTheDocument();
  });
});
