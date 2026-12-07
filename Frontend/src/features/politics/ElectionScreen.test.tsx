import { fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { candidate, closedElection, electionView, politicsView } from "../../test/politicsFixtures";
import { playerView } from "../../test/worldFixtures";
import { ElectionScreen } from "./ElectionScreen";
import { hamilton } from "./election/hamilton";
import type { PoliticsView } from "./types";

function fakeApi(post: unknown = {}, get: unknown = {}) {
  const getFn = vi.fn().mockResolvedValue(get);
  const postFn = vi.fn().mockResolvedValue(post);
  return { api: { get: getFn, post: postFn } as unknown as ApiClient, get: getFn, post: postFn };
}

const W = "/api/v1/worlds/w1/countries/PI";
const voter = (id: string, name: string, at = "2026-12-07T22:00:00Z") => ({ accountId: id, name, at });

function renderScreen(politics: PoliticsView, options: { level?: number; post?: unknown } = {}) {
  const fake = fakeApi(options.post ?? { politics });
  const onPolitics = vi.fn();
  const me = playerView({ level: options.level ?? 40, party: { id: "mca", role: "LIDER" } });
  render(
    <ElectionScreen api={fake.api} worldId="w1" me={me} rules={politicsRules()} politics={politics} onPolitics={onPolitics} />,
  );
  return { ...fake, onPolitics };
}

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date("2026-12-08T09:00:00Z"));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("Hamilton", () => {
  it("dá 21/14/10/5 para 175/118/77/42 em 50 cadeiras, com a sobra no maior resto", () => {
    const result = hamilton(
      [
        { partyId: "mca", votes: 175 },
        { partyId: "urb", votes: 118 },
        { partyId: "ada", votes: 77 },
        { partyId: "pvm", votes: 42 },
      ],
      50,
    );
    expect(result.total).toBe(412);
    expect(result.leftover).toBe(1);
    expect(result.rows.map((row) => row.seats)).toEqual([21, 14, 10, 5]);
    expect(result.rows.map((row) => row.remainder.toFixed(2))).toEqual(["0.24", "0.32", "0.34", "0.10"]);
    expect(result.rows.map((row) => row.extra)).toEqual([false, false, true, false]);
  });

  it("sem votos ninguém ganha cadeira", () => {
    expect(hamilton([{ partyId: "a", votes: 0 }], 50).rows[0].seats).toBe(0);
  });
});

describe("Votação", () => {
  it("vota nas duas cédulas com um POST por voto e mostra a parcial", async () => {
    const politics = politicsView();
    const { post, onPolitics } = renderScreen(politics);

    expect(screen.getByRole("heading", { name: "Parcial das cadeiras" })).toBeInTheDocument();
    expect(screen.getByText(/só com as candidaturas válidas/)).toBeInTheDocument();
    const confirm = screen.getByRole("button", { name: "Confirmar os votos" });
    expect(confirm).toBeDisabled();
    expect(screen.getByText(/Escolha um candidato, um partido ou os dois/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("radio", { name: /Jogador 2/ }));
    fireEvent.click(within(screen.getByRole("group", { name: "Parlamento" })).getByRole("radio", { name: /Aliança do Agreste/ }));
    expect(confirm).toBeEnabled();
    expect(screen.getByText(/definitivo e público/)).toBeInTheDocument();
    fireEvent.click(confirm);

    await vi.waitFor(() => expect(post).toHaveBeenCalledTimes(2));
    expect(post).toHaveBeenNthCalledWith(1, `${W}/vote`, { commandId: expect.any(String), kind: "PRESIDENCIAL", partyId: "urb" });
    expect(post).toHaveBeenNthCalledWith(2, `${W}/vote`, { commandId: expect.any(String), kind: "PARLAMENTAR", partyId: "ada" });
    await vi.waitFor(() => expect(onPolitics).toHaveBeenCalledTimes(2));
  });

  it("trava as cédulas já votadas com o chip e a lista pública", () => {
    const me = voter("jogador-1", "Jogador 1");
    const election = electionView({
      presidential: [
        candidate({ partyId: "mca", candidate: voter("jogador-1", "Jogador 1"), votes: 1, voters: [me] }),
        candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: voter("jogador-2", "Jogador 2"), votes: 1, voters: [voter("x", "Xique")] }),
      ],
      parliamentary: [
        candidate({ partyId: "mca", candidate: null, votes: 1, voters: [me] }),
        candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: null, votes: 0 }),
      ],
    });
    renderScreen(politicsView({ election, myVotes: { PRESIDENCIAL: "mca", PARLAMENTAR: "mca" } }));

    expect(screen.getByRole("status")).toHaveTextContent(/Você votou às \d{2}:\d{2}/);
    expect(screen.queryByRole("button", { name: "Confirmar os votos" })).not.toBeInTheDocument();
    screen.getAllByRole("radio").forEach((radio) => expect(radio).toBeDisabled());
    expect(screen.getByRole("radio", { name: /Jogador 1/ })).toBeChecked();
    expect(screen.getAllByText("seu voto").length).toBeGreaterThanOrEqual(2);
    expect(screen.getByText("Já votou nas duas cédulas")).toBeInTheDocument();
    expect(screen.getByText(/Votaram até agora/).nextSibling).toHaveTextContent("2");

    const list = within(screen.getByRole("table", { name: "Quem votou em quem" }));
    expect(list.getByRole("row", { name: /Xique/ })).toHaveTextContent("não votou");
    expect(list.getByRole("row", { name: /Jogador 1, você/ })).toHaveTextContent("Movimento Caatinga");
    expect(list.getByRole("row", { name: /Jogador 1, você/ })).toHaveTextContent(/às \d{2}:\d{2}/);
  });

  it("vota só na cédula que falta", async () => {
    const politics = politicsView({ myVotes: { PRESIDENCIAL: "mca" } });
    const { post } = renderScreen(politics);
    expect(screen.getByText("Votou para presidente; falta o parlamento")).toBeInTheDocument();
    fireEvent.click(within(screen.getByRole("group", { name: "Parlamento" })).getByRole("radio", { name: /União Ribeirinha/ }));
    fireEvent.click(screen.getByRole("button", { name: "Confirmar os votos" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledTimes(1));
    expect(post).toHaveBeenCalledWith(`${W}/vote`, { commandId: expect.any(String), kind: "PARLAMENTAR", partyId: "urb" });
  });

  it("jogador abaixo do nível vê o motivo e as cédulas desabilitadas", () => {
    renderScreen(politicsView(), { level: 3 });
    expect(screen.getAllByText("Votar exige nível 15; você está no 3.").length).toBeGreaterThan(0);
    screen.getAllByRole("radio").forEach((radio) => expect(radio).toBeDisabled());
    expect(screen.getByRole("button", { name: "Confirmar os votos" })).toBeDisabled();
  });
});

describe("Resultado", () => {
  it("mostra o eleito, a conta do Hamilton e a vaga explicada", () => {
    const politics = politicsView({
      election: electionView({ phase: "CANDIDATURA", candidacyAt: "2026-12-14T21:00:00Z", votingStartsAt: "2026-12-15T21:00:00Z", votingEndsAt: "2026-12-16T21:00:00Z" }),
      cabinet: {},
    });
    renderScreen(politics);

    expect(screen.getByRole("heading", { name: "Jogador 1", level: 2 })).toBeInTheDocument();
    expect(screen.getByText("Você é o chefe de Estado do país")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Os 7 ministérios estão vagos" })).toBeInTheDocument();
    expect(screen.getByText("168 de 412, 40,8%")).toBeInTheDocument();

    const table = within(screen.getByRole("table", { name: "Resultado pelo método Hamilton" }));
    const ada = table.getByRole("row", { name: /Aliança do Agreste/ });
    expect(ada).toHaveTextContent("77");
    expect(ada).toHaveTextContent("9,34");
    expect(ada).toHaveTextContent("0,34");
    expect(ada).toHaveTextContent("10 (+1)");
    expect(ada).toHaveTextContent("9, 1 vaga");
    expect(table.getByRole("row", { name: /Movimento Caatinga/ })).toHaveTextContent("0,24");
    expect(table.getByRole("row", { name: /União Ribeirinha/ })).toHaveTextContent("0,32");
    expect(table.getByRole("row", { name: /Verde-Mar/ })).toHaveTextContent("0,10");
    expect(screen.getByText(/votos × 50 ÷ 412.*soma 49 cadeiras.*Aliança do Agreste, com 0,34/)).toBeInTheDocument();
    expect(screen.getByText(/Aliança do Agreste tem 10 cadeiras, mas faltaram membros cidadãos com nível 20 ou mais/)).toBeInTheDocument();
    expect(screen.getByRole("img", { name: /Hemiciclo de 50 cadeiras.*Aliança do Agreste/ })).toBeInTheDocument();

    expect(screen.getByRole("heading", { name: "Próxima eleição" })).toBeInTheDocument();
    expect(screen.getByText(/Candidaturas abrem em/)).toBeInTheDocument();
  });

  it("risca a candidatura que caiu no fim da votação", () => {
    const previous = closedElection({
      parliamentary: [
        candidate({ partyId: "mca", votes: 175, seats: 50 }),
        candidate({ partyId: "urb", partyName: "União Ribeirinha", votes: 30, seats: 0, valid: false }),
      ],
    });
    renderScreen(politicsView({ election: null, previous, parliament: null }));
    const table = within(screen.getByRole("table", { name: "Resultado pelo método Hamilton" }));
    const row = table.getByRole("row", { name: /União Ribeirinha/ });
    expect(within(row).getByText("Caiu no fim da votação, os votos não contam")).toBeInTheDocument();
    expect(row.querySelector("s")).not.toBeNull();
  });
});

describe("Candidatura e sem eleição", () => {
  it("na fase de candidatura mostra quando abre e quem concorre, sem voto", () => {
    const election = electionView({
      phase: "CANDIDATURA",
      candidacyAt: "2026-12-08T00:00:00Z",
      votingStartsAt: "2026-12-08T21:00:00Z",
      votingEndsAt: "2026-12-09T21:00:00Z",
      presidential: [
        candidate({ partyId: "mca", candidate: voter("jogador-1", "Jogador 1") }),
        candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: null, valid: false }),
      ],
    });
    renderScreen(politicsView({ election }));
    expect(screen.getByRole("heading", { name: "A votação abre em" })).toBeInTheDocument();
    expect(screen.getByText("12 h 00 min")).toBeInTheDocument();
    expect(screen.getByText("O partido não tem líder cidadão do país")).toBeInTheDocument();
    expect(screen.queryByRole("radio")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Confirmar os votos" })).not.toBeInTheDocument();
    // O resultado anterior continua logo abaixo.
    expect(screen.getByRole("heading", { name: "Parlamento, 50 cadeiras" })).toBeInTheDocument();
  });

  it("sem eleição nenhuma avisa", () => {
    renderScreen(politicsView({ election: null, previous: null }));
    expect(screen.getByText("Nenhuma eleição marcada neste país ainda.")).toBeInTheDocument();
  });
});
