import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { factoryView, provinceView, rulesView } from "../../test/economyFixtures";
import { playerView } from "../../test/worldFixtures";
import type { PlayerView } from "../world/types";
import { FactoriesTab } from "./FactoriesTab";
import { ProvinceActions } from "./ProvinceActions";
import { SkillsTab } from "./SkillsTab";
import { WorkTab } from "./WorkTab";

function fakeApi(routes: Record<string, unknown>, post: unknown = {}) {
  const get = vi.fn(async (path: string) => {
    const key = Object.keys(routes).find((prefix) => path.includes(prefix));
    return key ? routes[key] : {};
  });
  const postFn = vi.fn().mockResolvedValue(post);
  return { api: { get, post: postFn } as unknown as ApiClient, get, post: postFn };
}

const W = "/api/v1/worlds/w1";

describe("Trabalho", () => {
  it("lista as fábricas da província por salário e emprega o jogador", async () => {
    const fixed = factoryView({ id: "f2", wage: { mode: "FIXED", value: 300 }, owner: { id: "j3", name: "Dono Fixo" } });
    const { api, post } = fakeApi(
      { "/factories?province=pi-teresina": [factoryView(), fixed] },
      { player: playerView({ job: { factoryId: "f2", type: "DIAMANTE", province: { id: "pi-teresina", name: "Teresina" } } }) },
    );
    const onPlayer = vi.fn();
    render(<WorkTab api={api} worldId="w1" me={playerView()} rules={rulesView()} onPlayer={onPlayer} />);

    const list = within(await screen.findByRole("list", { name: "Fábricas com vaga" }));
    const rows = list.getAllByRole("listitem");
    expect(rows[0]).toHaveTextContent("Dono Fixo");
    expect(rows[0]).toHaveTextContent(/R\$\s?300 por turno/);
    expect(rows[1]).toHaveTextContent("50% da produção");

    fireEvent.click(within(rows[0]).getByRole("button", { name: "Empregar-se" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/factories/f2/job`, { commandId: expect.any(String) }));
    await vi.waitFor(() => expect(onPlayer).toHaveBeenCalled());
  });

  it("mostra a fábrica do Estado sem dono e sem limite de vagas", async () => {
    const state = factoryView({ id: "f0", type: "COURO", resource: "COURO", owner: null, state: true,
      wage: { mode: "PERCENT", value: 75 }, workers: 12, slots: 0, upgradeDiamonds: 0 });
    const { api } = fakeApi({ "/factories?province=pi-teresina": [state] });
    render(<WorkTab api={api} worldId="w1" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />);

    const row = within(await screen.findByRole("list", { name: "Fábricas com vaga" })).getAllByRole("listitem")[0];
    expect(row).toHaveTextContent("Estado");
    expect(row).toHaveTextContent("12 trabalhando · sem limite de vagas");
    expect(within(row).getByRole("button", { name: "Empregar-se" })).toBeEnabled();
  });

  it("explica por que não dá para trabalhar e mostra o resultado do turno", async () => {
    const job = { factoryId: "f1", type: "DIAMANTE", province: { id: "pi-teresina", name: "Teresina" } };
    const tired = playerView({ job, hp: 40 });
    const { api } = fakeApi({ "/factories/f1": factoryView() });
    const { rerender } = render(<WorkTab api={api} worldId="w1" me={tired} rules={rulesView()} onPlayer={vi.fn()} />);

    const button = await screen.findByRole("button", { name: "Trabalhar" });
    expect(button).toBeDisabled();
    expect(screen.getByText("Precisa de 100 HP")).toBeInTheDocument();

    const rested = playerView({ job });
    const after: PlayerView = playerView({ job, hp: 0, xp: 20 });
    const worked = fakeApi({ "/factories/f1": factoryView() }, {
      player: after,
      factory: factoryView({ cash: 0 }),
      work: { unit: "MONEY", produced: 90, workerShare: 45, ownerShare: 45, ownerLost: 0, wagePaid: 0, quotaLeft: 1680, hpSpent: 100, xpGained: 20, diamonds: 20 },
    });
    rerender(<WorkTab api={worked.api} worldId="w1" me={rested} rules={rulesView()} onPlayer={vi.fn()} />);
    fireEvent.click(await screen.findByRole("button", { name: "Trabalhar" }));
    expect(await screen.findByText(/Produziu 90 reais; sua parte 45.*\+20 diamantes/)).toBeInTheDocument();
    expect(screen.getByText(/Diamantes restantes hoje na província: 1\.680/)).toBeInTheDocument();
    expect(worked.post).toHaveBeenCalledWith(`${W}/me/work`, { commandId: expect.any(String) });
  });

  it("liga o automático mesmo sem HP e mostra por que o último parou", async () => {
    const job = { factoryId: "f1", type: "DIAMANTE", province: { id: "pi-teresina", name: "Teresina" } };
    const stopped = { active: false, until: null, nextAt: null, turns: 3, stoppedBy: "NOT_ENOUGH_CASH", everyMinutes: 10 };
    const { api, post } = fakeApi(
      { "/factories/f1": factoryView(), "/me/work/auto": stopped },
      { active: true, until: "2099-01-01T00:00:00Z", nextAt: "2099-01-01T00:00:00Z", turns: 0, stoppedBy: null, everyMinutes: 10 },
    );
    render(<WorkTab api={api} worldId="w1" me={playerView({ job, hp: 0 })} rules={rulesView()} onPlayer={vi.fn()} />);

    const auto = within(await screen.findByLabelText("Trabalho automático"));
    expect(auto.getByText(/o caixa da fábrica não cobriu o salário/)).toBeInTheDocument();
    fireEvent.click(auto.getByRole("button", { name: "Ligar o automático" }));
    expect(await auto.findByText(/ligado: 0 turnos até agora/)).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(`${W}/me/work/auto`, { commandId: expect.any(String) });
    expect(auto.getByRole("button", { name: "Desligar o automático" })).toBeInTheDocument();
  });

  it("não liga o automático fora da província da fábrica", async () => {
    const job = { factoryId: "f1", type: "DIAMANTE", province: { id: "ce-fortaleza", name: "Fortaleza" } };
    const off = { active: false, until: null, nextAt: null, turns: 0, stoppedBy: null, everyMinutes: 10 };
    const { api } = fakeApi({ "/factories/f1": factoryView(), "/me/work/auto": off });
    render(<WorkTab api={api} worldId="w1" me={playerView({ job })} rules={rulesView()} onPlayer={vi.fn()} />);
    const auto = within(await screen.findByLabelText("Trabalho automático"));
    expect(auto.getByRole("button", { name: "Ligar o automático" })).toBeDisabled();
  });
});

describe("Habilidades", () => {
  it("mostra efeito, custo e tempo e começa o upgrade", async () => {
    const { api, post } = fakeApi({}, { player: playerView() });
    render(<SkillsTab api={api} worldId="w1" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />);

    const scientist = within(screen.getByRole("listitem", { name: "Cientista" }));
    expect(scientist.getByText(/Agora: \+0,5% de produção, \+0,25% de renda/)).toBeInTheDocument();
    fireEvent.click(scientist.getByRole("button", { name: /Subir · R\$\s?1\.000 · 1 min 08 s/ }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/skills/upgrade`, { commandId: expect.any(String), skill: "CIENTISTA" }),
    );
  });

  it("bloqueia um segundo upgrade e mostra o contador", () => {
    const me = playerView();
    me.skills.upgrade = { skill: "QUARTEL", toLevel: 2, endsAt: new Date(Date.now() + 65_000).toISOString() };
    render(<SkillsTab api={fakeApi({}).api} worldId="w1" me={me} rules={rulesView()} onPlayer={vi.fn()} />);

    expect(screen.getByRole("status")).toHaveTextContent(/Quartel subindo para o nível 2: termina em 1 min 0[45] s/);
    for (const button of screen.getAllByRole("button", { name: /^Subir/ })) {
      expect(button).toBeDisabled();
    }
  });

  it("escolhe a classe mostrando o bônus inicial e depois mostra a trava", async () => {
    const { api, post } = fakeApi({}, { player: playerView() });
    const { rerender } = render(
      <SkillsTab api={api} worldId="w1" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />,
    );
    const card = within(screen.getByLabelText("Classe"));
    expect(card.queryByRole("radio", { name: /Rebelde/ })).not.toBeInTheDocument();
    expect(card.getByRole("button", { name: "Escolher classe" })).toBeDisabled();
    fireEvent.click(card.getByRole("radio", { name: /Acadêmico.*−10% no tempo.*\+50 em Cientista e nível 5/ }));
    fireEvent.click(card.getByRole("button", { name: "Escolher classe" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/class`, { commandId: expect.any(String), playerClass: "ACADEMICO" }),
    );

    const me = playerView();
    me.skills.playerClass = {
      current: "ACADEMICO",
      chosenAt: "2026-12-08T12:00:00Z",
      lockedUntil: "2026-12-15T12:00:00Z",
      available: [],
    };
    rerender(<SkillsTab api={api} worldId="w1" me={me} rules={rulesView()} onPlayer={vi.fn()} />);
    const locked = within(screen.getByLabelText("Classe"));
    expect(locked.getByRole("heading", { name: "Classe · Acadêmico" })).toBeInTheDocument();
    expect(locked.getByText(/Troca travada até/)).toBeInTheDocument();
    expect(locked.queryByRole("button")).not.toBeInTheDocument();
  });

  it("valida os pontos passivos antes de enviar", async () => {
    const { api, post } = fakeApi({}, { player: playerView() });
    const me = playerView({ level: 3 });
    me.skills.passives.points = 3;
    render(<SkillsTab api={api} worldId="w1" me={me} rules={rulesView()} onPlayer={vi.fn()} />);
    const passives = within(screen.getByLabelText("Passivas"));
    const addVoo = passives.getByRole("button", { name: "Pôr um ponto em Voo Rápido" });
    const addPropaganda = passives.getByRole("button", { name: "Pôr um ponto em Propaganda" });

    // Todo botão diz o bônus de cada ponto, mesmo sem pontos.
    expect(addVoo).toHaveTextContent("Cada ponto: −2% no tempo de viagem");
    expect(addVoo).toHaveTextContent("0/25");
    fireEvent.click(addVoo);
    fireEvent.click(addVoo);
    fireEvent.click(addPropaganda);
    expect(addVoo).toHaveTextContent("Agora: −4% no tempo de viagem");
    // Os 3 pontos acabaram: nenhum botão de pôr fica ativo.
    expect(passives.getByRole("button", { name: "Pôr um ponto em Armazém Grande" })).toBeDisabled();
    fireEvent.click(passives.getByRole("button", { name: "Tirar um ponto de Propaganda" }));
    fireEvent.click(addPropaganda);
    fireEvent.click(passives.getByRole("button", { name: "Salvar passivas" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/passives`, {
        commandId: expect.any(String),
        propaganda: 1,
        impostos: 0,
        vooRapido: 2,
        armazemGrande: 0,
      }),
    );
  });
});

describe("Fábricas", () => {
  it("só abre fábrica de recurso com Cientista 100", async () => {
    const { api, post } = fakeApi({ "/me/factories": [] }, { player: playerView() });
    render(<FactoriesTab api={api} worldId="w1" me={playerView({ money: 20000 })} rules={rulesView()} onPlayer={vi.fn()} />);
    await screen.findByText("Você ainda não tem fábricas.");
    const form = within(screen.getByLabelText("Abrir fábrica"));

    fireEvent.change(form.getByRole("combobox", { name: "Tipo de fábrica" }), { target: { value: "OURO" } });
    expect(form.getByText("Exige Cientista 100 (você tem 1)")).toBeInTheDocument();
    expect(form.getByRole("button", { name: "Abrir fábrica" })).toBeDisabled();

    fireEvent.change(form.getByRole("combobox", { name: "Tipo de fábrica" }), { target: { value: "DIAMANTE" } });
    // Sem nome não abre.
    expect(form.getByText("Dê um nome à fábrica (de 3 a 40 letras)")).toBeInTheDocument();
    expect(form.getByRole("button", { name: "Abrir fábrica" })).toBeDisabled();
    fireEvent.change(form.getByLabelText("Nome da fábrica"), { target: { value: "  Mina   do Rafa " } });
    fireEvent.click(form.getByRole("button", { name: "Abrir fábrica" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/factories`, {
        commandId: expect.any(String),
        type: "DIAMANTE",
        wageMode: "PERCENT",
        wageValue: 50,
        name: "Mina do Rafa",
      }),
    );
  });

  it("mostra a experiência e só melhora quando ela basta", async () => {
    const factory = factoryView({ name: "Mina do Rafa", named: true, xp: 40, upgradeXp: 100 });
    const { api } = fakeApi({ "/me/factories": [factory] }, { player: playerView() });
    render(<FactoriesTab api={api} worldId="w1" me={playerView({ diamonds: 50 })} rules={rulesView()} onPlayer={vi.fn()} />);
    const card = within(await screen.findByRole("article", { name: "Mina do Rafa" }));
    expect(card.getByRole("group", { name: "Experiência da fábrica" })).toHaveTextContent(/Experiência 40\s*\/ 100 para o Nv 2/);
    expect(card.getByText("Faltam 60 de experiência para melhorar.")).toBeInTheDocument();
    expect(card.getByRole("button", { name: /Melhorar para Nv 2/ })).toBeDisabled();
  });
});

describe("Província", () => {
  it("mostra índices e tesouro, constrói e escolhe a carreira acadêmica", async () => {
    const built = provinceView({ treasury: { money: 150000, couro: 0, trm: 0, petroleo: 0, ouro: 0 } });
    const { api, post } = fakeApi(
      { "/provinces/pi-teresina": provinceView(), "/factories?province=": [] },
      { province: built, player: playerView() },
    );
    render(<ProvinceActions api={api} worldId="w1" provinceId="pi-teresina" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />);

    const buildings = within(await screen.findByRole("list", { name: "Índices e prédios" }));
    const hospital = buildings.getByRole("listitem", { name: "Hospital" });
    expect(hospital).toHaveTextContent("Saúde 10+");
    expect(hospital).toHaveTextContent("7 HP a cada 6 minutos");
    // Renda própria: 10 unidades por 1% de bônus, sem o diamante.
    expect(screen.getByLabelText("Renda própria da província")).toHaveTextContent(
      "Produz por dia: 60 de couro, 30 de TRM, 30 de petróleo, 30 de ouro. Ganha também 10% das vendas",
    );
    expect(screen.getByRole("region", { name: "Carreira acadêmica" })).toHaveTextContent(/Educação 0.*−0% no tempo/);
    expect(screen.getByRole("list", { name: "Bônus da região" })).toHaveTextContent(/Diamante\s?\+10%/);
    expect(screen.getByLabelText("Tesouro")).toHaveTextContent(/R\$\s?250\.000/);

    fireEvent.change(screen.getByRole("combobox", { name: "Prédio" }), { target: { value: "HOSPITAL" } });
    fireEvent.click(screen.getByRole("button", { name: "Construir com o tesouro" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/provinces/pi-teresina/build`, {
        commandId: expect.any(String),
        type: "HOSPITAL",
        count: 1,
      }),
    );
    expect(await screen.findByText(/R\$\s?150\.000/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Pedir carreira acadêmica aqui" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/academic`, { commandId: expect.any(String), provinceId: "pi-teresina" }),
    );
  });

  it("não deixa construir fora do próprio país e cota a viagem", async () => {
    const recife = provinceView({ id: "pe-recife", name: "Recife", countryId: "PE", countryName: "Pernambuco" });
    const quote = {
      from: { id: "pi-teresina", name: "Teresina" },
      to: { id: "pe-recife", name: "Recife" },
      route: [{ id: "pi-teresina", name: "Teresina" }, { id: "pe-recife", name: "Recife" }],
      hops: 1,
      cost: 200,
      seconds: 600,
      affordable: true,
    };
    const { api, post } = fakeApi(
      { "/provinces/pe-recife": recife, "/factories?province=": [], "/me/travel?to=": quote },
      { player: playerView() },
    );
    render(<ProvinceActions api={api} worldId="w1" provinceId="pe-recife" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />);

    expect(await screen.findByText("Constroem aqui o governador, o chefe de Estado e o Ministro de Urbanismo de Pernambuco.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Viajar para Recife" }));
    const confirm = within(await screen.findByRole("group", { name: "Confirmar viagem" }));
    expect(confirm.getByText(/R\$\s?200/)).toBeInTheDocument();
    expect(confirm.getByText("10 min 00 s")).toBeInTheDocument();
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(confirm.getByRole("button", { name: "Confirmar viagem" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/me/travel`, { commandId: expect.any(String), provinceId: "pe-recife" }),
    );
  });
});
