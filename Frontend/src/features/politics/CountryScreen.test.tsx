import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { politicsView } from "../../test/politicsFixtures";
import { playerView } from "../../test/worldFixtures";
import { CountryScreen } from "./CountryScreen";
import type { PoliticsView } from "./types";

const W = "/api/v1/worlds/w1/countries/PI";

function fakeApi(after: PoliticsView = politicsView()) {
  const get = vi.fn().mockResolvedValue([
    { accountId: "jogador-1", name: "Jogador 1", level: 88 },
    { accountId: "jogador-2", name: "Jogador 2", level: 81 },
    { accountId: "jogador-3", name: "Jogador 3", level: 40 },
  ]);
  const post = vi.fn().mockResolvedValue({ commandId: "c", status: "APPLIED", politics: after });
  return { api: { get, post } as unknown as ApiClient, get, post };
}

function renderScreen(politics: PoliticsView, me = playerView(), api = fakeApi().api) {
  const onPolitics = vi.fn();
  const onSection = vi.fn();
  render(
    <CountryScreen api={api} worldId="w1" me={me} politics={politics} onPolitics={onPolitics} onSection={onSection} />,
  );
  return { onPolitics, onSection };
}

describe("País", () => {
  it("mostra governo, gabinete com vagas, governadores e impostos para quem não nomeia", () => {
    const { get } = fakeApi();
    const { onSection } = renderScreen(politicsView(), playerView({ accountId: "jogador-9" }), { get, post: vi.fn() } as unknown as ApiClient);

    expect(screen.getByRole("heading", { name: "Piauí" })).toBeInTheDocument();
    expect(screen.getByText("República")).toBeInTheDocument();
    expect(screen.getByText("1 de 7 ministérios ocupados")).toBeInTheDocument();
    expect(screen.queryByRole("combobox")).not.toBeInTheDocument();
    expect(get).not.toHaveBeenCalledWith(`${W}/citizens`);

    const governors = within(screen.getByRole("list", { name: "Governadores" })).getAllByRole("listitem");
    expect(governors[0]).toHaveTextContent("Teresina");
    expect(governors[1]).toHaveTextContent("Vago");
    expect(screen.getByRole("cell", { name: "Couro" }).nextSibling).toHaveTextContent("5%");

    fireEvent.click(screen.getByRole("button", { name: "Ver eleição" }));
    expect(onSection).toHaveBeenCalledWith("eleicao");
  });

  it("o chefe de Estado nomeia um ministro entre os cidadãos e não repete cargo de gabinete", async () => {
    const after = politicsView({ cabinet: { ECONOMIA: { accountId: "jogador-2", name: "Jogador 2" }, DEFESA: { accountId: "jogador-3", name: "Jogador 3" } } });
    const { api, post, get } = fakeApi(after);
    const { onPolitics } = renderScreen(politicsView(), playerView(), api);

    expect(get).toHaveBeenCalledWith(`${W}/citizens`);
    const defesa = screen.getByRole("combobox", { name: "Defesa" });
    const option = await within(defesa).findByRole("option", { name: "Jogador 3, nível 40" });
    expect(within(defesa).getByRole("option", { name: /Jogador 2, nível 81 \(ministro de Economia\)/ })).toBeDisabled();
    expect(within(defesa).getByRole("option", { name: /Jogador 1, nível 88 \(chefe de Estado\)/ })).toBeDisabled();

    fireEvent.change(defesa, { target: { value: (option as HTMLOptionElement).value } });
    fireEvent.click(screen.getByRole("button", { name: "Nomear" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/cabinet/DEFESA`, { commandId: expect.any(String), accountId: "jogador-3" }),
    );
    await vi.waitFor(() => expect(onPolitics).toHaveBeenCalledWith(after));
  });

  it("o ministro do Interior troca governador e quem aprova a carreira acadêmica responde o pedido", async () => {
    const politics = politicsView({
      head: { accountId: "jogador-2", name: "Jogador 2" },
      cabinet: { INTERIOR: { accountId: "jogador-1", name: "Jogador 1" } },
      academicRequests: [
        { player: { accountId: "jogador-3", name: "Jogador 3" }, provinceId: "pi-teresina", provinceName: "Teresina", requestedAt: "2026-12-07T10:00:00Z" },
      ],
    });
    const { api, post } = fakeApi();
    renderScreen(politics, playerView(), api);

    expect(screen.queryByRole("combobox", { name: "Defesa" })).not.toBeInTheDocument();
    const province = screen.getByRole("combobox", { name: "Teresina" });
    fireEvent.change(province, { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Deixar vago" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/governors/pi-teresina`, { commandId: expect.any(String), accountId: null }),
    );

    expect(screen.getByText(/Jogador 3 quer estudar em Teresina/)).toBeInTheDocument();
    await vi.waitFor(() => expect(screen.getByRole("button", { name: "Aprovar" })).toBeEnabled());
    fireEvent.click(screen.getByRole("button", { name: "Aprovar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/academic/jogador-3`, { commandId: expect.any(String), approve: true }),
    );
  });

  it("no parlamentarismo o primeiro-ministro nomeia os ministros e o presidente só o do Interior", async () => {
    const parliamentary = politicsView({
      governmentForm: "REPUBLICA_PARLAMENTARISTA",
      head: { accountId: "jogador-2", name: "Jogador 2" },
      primeMinister: { accountId: "jogador-1", name: "Jogador 1" },
      formLockedUntil: "2099-01-01T00:00:00Z",
      cabinet: {},
    });
    renderScreen(parliamentary);
    expect(screen.getByText("Presidente").nextSibling).toHaveTextContent("Jogador 2");
    expect(screen.getByText("Primeiro-ministro").nextSibling).toHaveTextContent("Jogador 1 (você)");
    expect(screen.getByText("Nova troca de forma")).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: "Defesa" })).toBeInTheDocument();
    expect(screen.queryByRole("combobox", { name: "Interior" })).not.toBeInTheDocument();
    expect(screen.getByText(/O do Interior é escolha do presidente/)).toBeInTheDocument();
    await screen.findAllByRole("option", { name: /Jogador 3, nível 40/ });
  });

  it("o presidente do parlamentarismo nomeia só o Ministro do Interior", async () => {
    const parliamentary = politicsView({
      governmentForm: "REPUBLICA_PARLAMENTARISTA",
      primeMinister: { accountId: "jogador-2", name: "Jogador 2" },
      cabinet: {},
    });
    renderScreen(parliamentary);
    expect(screen.getByRole("combobox", { name: "Interior" })).toBeInTheDocument();
    expect(screen.queryByRole("combobox", { name: "Defesa" })).not.toBeInTheDocument();
    expect(screen.queryByRole("combobox", { name: "Teresina" })).not.toBeInTheDocument();
    expect(screen.getByText("No parlamentarismo, o presidente nomeia e demite o Ministro do Interior.")).toBeInTheDocument();
    await screen.findAllByRole("option", { name: /Jogador 3, nível 40/ });
  });

  it("na monarquia mostra a coroa, e o monarca dá título e nomeia o primeiro-ministro interino", async () => {
    const kingdom = politicsView({
      governmentForm: "MONARQUIA_CONSTITUCIONAL",
      primeMinister: null,
      cabinet: {},
      monarchy: {
        prestige: 42,
        heir1: { accountId: "jogador-2", name: "Jogador 2" },
        heir2: null,
        regent: null,
        monarchActiveAt: "2026-12-07T10:00:00Z",
        titles: [{ person: { accountId: "jogador-3", name: "Jogador 3" }, rank: "DUQUE" }],
      },
    });
    const { api, post } = fakeApi(kingdom);
    render(
      <CountryScreen api={api} worldId="w1" me={playerView()} politics={kingdom} onPolitics={vi.fn()} onSection={vi.fn()} rules={politicsRules()} />,
    );
    expect(screen.getByText("Monarca").nextSibling).toHaveTextContent("Jogador 1 (você)");
    expect(screen.getByText("Prestígio dinástico").nextSibling).toHaveTextContent("42 de 100");
    expect(screen.getByText("1º herdeiro").nextSibling).toHaveTextContent("Jogador 2");
    expect(screen.getByText(/Até 3 duques \(1 dados\), 5 condes \(0 dados\), 10 barões \(0 dados\)/)).toBeInTheDocument();

    // O herdeiro não pode ser primeiro-ministro.
    const interim = screen.getByRole("combobox", { name: "Primeiro-ministro interino" });
    expect(await within(interim).findByRole("option", { name: /Jogador 2, nível 81 \(herdeiro\)/ })).toBeDisabled();
    fireEvent.change(interim, { target: { value: "jogador-3" } });
    fireEvent.click(screen.getByRole("button", { name: "Nomear" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/prime-minister`, { commandId: expect.any(String), accountId: "jogador-3" }),
    );

    expect(screen.getByRole("button", { name: "Dar título" })).toBeDisabled();
    expect(screen.getByText("Escolha quem recebe o título.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Dar título a"), { target: { value: "jogador-2" } });
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "CONDE" } });
    await vi.waitFor(() => expect(screen.getByRole("button", { name: "Dar título" })).toBeEnabled());
    fireEvent.click(screen.getByRole("button", { name: "Dar título" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/titles`, { commandId: expect.any(String), accountId: "jogador-2", rank: "CONDE" }),
    );
    await vi.waitFor(() => expect(screen.getByRole("button", { name: "Tirar título" })).toBeEnabled());
    fireEvent.click(screen.getByRole("button", { name: "Tirar título" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/titles`, { commandId: expect.any(String), accountId: "jogador-3", rank: null }),
    );
  });
});

