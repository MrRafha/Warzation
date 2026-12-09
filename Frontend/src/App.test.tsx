import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { App } from "./App";
import { FakeSocket } from "./test/fakeSocket";
import { scenarioResponseFixture } from "./test/scenarioFixture";
import { playerWithClass } from "./test/worldFixtures";

const health = { status: "UP", service: "warzation-backend", version: "0.0.1-SNAPSHOT" };

beforeEach(() => {
  FakeSocket.reset();
  vi.stubEnv("VITE_API_BASE_URL", "http://api.test");
  vi.stubEnv("VITE_WS_URL", "ws://api.test/ws");
  vi.stubGlobal("WebSocket", FakeSocket);
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

function mockFetch(implementation: (url: string, init?: RequestInit) => Promise<Response>) {
  const fetchMock = vi.fn(implementation);
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

/** Backend no ar: responde o health e o cenário do mapa. */
const PLAYER_TOKEN = "token-valido-do-jogador-1";

async function onlineBackend(url: string, init?: RequestInit): Promise<Response> {
  if (url.endsWith("/api/v1/scenarios/nordeste-teste")) {
    return Response.json(scenarioResponseFixture());
  }
  if (url.endsWith("/api/v1/worlds")) {
    return Response.json([]);
  }
  if (url.endsWith("/api/v1/accounts/me")) {
    return Response.json({ id: "jogador-1", name: "Jogador 1", activeWorldId: null });
  }
  if (url.endsWith("/api/v1/players/me")) {
    const auth = (init?.headers as Record<string, string> | undefined)?.Authorization;
    return auth === `Bearer ${PLAYER_TOKEN}`
      ? Response.json({ id: "jogador-1", name: "Jogador 1" })
      : Response.json({ code: "UNAUTHENTICATED", message: "Token de jogador inválido" }, { status: 401 });
  }
  return Response.json(health);
}

async function loginAs(token: string) {
  fireEvent.change(await screen.findByLabelText("Token do jogador de teste"), { target: { value: token } });
  fireEvent.click(screen.getByRole("button", { name: "Entrar como jogador" }));
}

it("consulta o endpoint de saúde configurado e mostra o Backend conectado", async () => {
  const fetchMock = mockFetch(onlineBackend);

  render(<App />);

  expect(screen.getByRole("heading", { name: "Warzation" })).toBeVisible();
  expect(screen.getByText("Verificando conexão...")).toBeVisible();
  expect(await screen.findByText("Backend conectado")).toBeVisible();
  expect(fetchMock).toHaveBeenCalledWith("http://api.test/api/v1/health", expect.anything());
});

it("mostra o Backend offline sem quebrar quando a API não responde", async () => {
  mockFetch(async () => {
    throw new TypeError("Failed to fetch");
  });

  render(<App />);

  expect(await screen.findByText("Backend offline")).toBeVisible();
  expect(screen.getByText(/Não foi possível alcançar o Backend/)).toBeVisible();
  expect(screen.getByText("O mapa aparece quando o Backend estiver conectado.")).toBeVisible();
});

it("sem mundo aberto, mostra o mapa e o lobby depois de entrar", async () => {
  const fetchMock = mockFetch(onlineBackend);

  render(<App />);
  await loginAs(PLAYER_TOKEN);

  const map = await screen.findByRole("group", { name: /Mapa/ });
  expect(map.querySelectorAll("path.province")).toHaveLength(24);
  expect(fetchMock).toHaveBeenCalledWith("http://api.test/api/v1/scenarios/nordeste-teste", expect.anything());

  fireEvent.click(map.querySelector('[data-province-id="ba-salvador"]')!);
  expect(screen.getByText("— (entre num mundo)")).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledWith("http://api.test/api/v1/enter", expect.anything());
  expect(await screen.findByRole("heading", { name: "Jogar" })).toBeInTheDocument();
});

it("mostra erro se o mapa não vier da API", async () => {
  sessionStorage.setItem("warzation.playerToken", PLAYER_TOKEN);
  mockFetch(async (url, init) =>
    url.endsWith("/api/v1/health") || url.endsWith("/api/v1/players/me") || url.endsWith("/api/v1/accounts/me")
      ? onlineBackend(url, init)
      : Response.json({ code: "NOT_FOUND", message: "Cenário não encontrado" }, { status: 404 }),
  );
  render(<App />);

  await waitFor(() => expect(document.body.textContent).toContain("Cenário não encontrado"), { timeout: 3000 });
});

it("permite tentar de novo depois de uma falha", async () => {
  let healthCalls = 0;
  mockFetch(async (url) => {
    if (url.endsWith("/api/v1/health") && ++healthCalls === 1) {
      return Response.json({ code: "INTERNAL_ERROR", message: "Erro interno" }, { status: 500 });
    }
    return onlineBackend(url);
  });

  render(<App />);
  expect(await screen.findByText("Backend offline")).toBeVisible();

  fireEvent.click(screen.getByRole("button", { name: "Tentar novamente" }));
  expect(await screen.findByText("Backend conectado")).toBeVisible();
});

it("avisa quando as variáveis de ambiente não foram configuradas", () => {
  vi.stubEnv("VITE_API_BASE_URL", "");
  const fetchMock = mockFetch(onlineBackend);

  render(<App />);

  expect(screen.getByRole("alert")).toHaveTextContent("VITE_API_BASE_URL");
  expect(fetchMock).not.toHaveBeenCalled();
});

it("abre direto o mundo ativo da conta e entra no canal dele", async () => {
  const world = {
    id: "w1",
    name: "Mundo 1",
    scenarioId: "nordeste-teste",
    status: "OPEN",
    acceptingPlayers: true,
    players: 1,
    maxPlayers: 300,
    day: 2,
    seasonDays: 45,
    opensAt: "",
    registrationEndsAt: "",
    endsAt: "",
    createdBy: "jogador-1",
    countries: [{ id: "PI", name: "Piauí", players: 1, provinces: 3 }],
  };
  mockFetch(async (url, init) => {
    if (url.endsWith("/api/v1/accounts/me")) {
      return Response.json({ id: "jogador-1", name: "Jogador 1", activeWorldId: "w1" });
    }
    if (url.endsWith("/api/v1/worlds/w1")) {
      return Response.json(world);
    }
    if (url.endsWith("/api/v1/worlds/w1/map")) {
      return Response.json({ worldId: "w1", scenarioId: "nordeste-teste", countries: [{ id: "PI", name: "Piauí" }], provinces: [{ id: "pi-teresina", countryId: "PI" }] });
    }
    if (url.endsWith("/api/v1/worlds/w1/me")) {
      return Response.json(playerWithClass());
    }
    return onlineBackend(url, init);
  });
  render(<App />);

  await loginAs(PLAYER_TOKEN);

  expect(await screen.findByRole("heading", { name: "Início" })).toBeInTheDocument();
  expect(await screen.findByRole("region", { name: "Seu jogador" })).toBeInTheDocument();
  await waitFor(() => expect(FakeSocket.instances).not.toHaveLength(0));
  const socket = FakeSocket.latest();
  act(() => socket.serverOpen());
  expect(socket.sent.map((m) => m.type)).toEqual(["AUTHENTICATE", "JOIN_WORLD"]);
  expect(socket.sent[1]).toMatchObject({ payload: { worldId: "w1" } });
});

it("entra como jogador de teste validando o token no servidor", async () => {
  const fetchMock = mockFetch(onlineBackend);
  render(<App />);

  await loginAs(PLAYER_TOKEN);

  expect(await screen.findByText("Jogador 1")).toBeInTheDocument();
  expect(screen.getByText(/Jogando como/)).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledWith(
    "http://api.test/api/v1/players/me",
    expect.objectContaining({ headers: expect.objectContaining({ Authorization: `Bearer ${PLAYER_TOKEN}` }) }),
  );
  expect(sessionStorage.getItem("warzation.playerToken")).toBe(PLAYER_TOKEN);
});

it("recusa token que o servidor não reconhece", async () => {
  mockFetch(onlineBackend);
  render(<App />);

  await loginAs("token-qualquer-errado");

  expect(await screen.findByText("Token não reconhecido pelo servidor")).toBeInTheDocument();
  expect(screen.queryByText(/Jogando como/)).not.toBeInTheDocument();
  expect(sessionStorage.getItem("warzation.playerToken")).toBeNull();
});

it("mantém o jogador da aba ao recarregar e permite sair", async () => {
  sessionStorage.setItem("warzation.playerToken", PLAYER_TOKEN);
  mockFetch(onlineBackend);
  render(<App />);

  expect(await screen.findByText("Jogador 1")).toBeInTheDocument();

  fireEvent.click(screen.getByRole("button", { name: "Sair" }));
  expect(await screen.findByLabelText("Token do jogador de teste")).toBeInTheDocument();
  expect(sessionStorage.getItem("warzation.playerToken")).toBeNull();
});


it("não apaga o jogador salvo quando o servidor não responde na confirmação", async () => {
  sessionStorage.setItem("warzation.playerToken", PLAYER_TOKEN);
  mockFetch(async (url, init) => {
    if (url.endsWith("/api/v1/players/me")) {
      throw new TypeError("Failed to fetch");
    }
    return onlineBackend(url, init);
  });

  render(<App />);

  expect(await screen.findByText("Não foi possível confirmar o jogador agora")).toBeInTheDocument();
  expect(sessionStorage.getItem("warzation.playerToken")).toBe(PLAYER_TOKEN);
});
