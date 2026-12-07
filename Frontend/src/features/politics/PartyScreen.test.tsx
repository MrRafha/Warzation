import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { partyView } from "../../test/politicsFixtures";
import { playerView } from "../../test/worldFixtures";
import type { PlayerView } from "../world/types";
import { PartyScreen } from "./PartyScreen";
import type { PartySummary, PartyView } from "./types";

const W = "/api/v1/worlds/w1";
const inHours = (hours: number) => new Date(Date.now() + hours * 3_600_000).toISOString();

function summary(overrides: Partial<PartySummary> = {}): PartySummary {
  return {
    id: "mca",
    name: "Movimento Caatinga",
    acronym: "MCA",
    ideology: "VERDE",
    openAccess: false,
    hqProvinceId: "pi-teresina",
    countryId: "PI",
    members: 3,
    leaderName: "Jogador 1",
    ...overrides,
  };
}

const ada = summary({ id: "ada", name: "Aliança do Agreste", acronym: "ADA", openAccess: true, members: 5, leaderName: "Mandacaru" });

/** GET devolve a lista de partidos ou o partido; POST devolve {party, player}. */
function fakeApi(party: PartyView, list: PartySummary[] = [], after: Partial<{ party: PartyView; player: PlayerView }> = {}) {
  const get = vi.fn(async (path: string) => (path.includes("/parties?") ? list : party));
  const post = vi.fn().mockResolvedValue({ commandId: "c1", status: "APPLIED", party: after.party ?? party, player: after.player ?? playerView() });
  return { api: { get, post } as unknown as ApiClient, get, post };
}

const leader = (overrides: Partial<PlayerView> = {}) =>
  playerView({ level: 88, party: { id: "mca", role: "LIDER" }, ...overrides });

function renderScreen(api: ApiClient, me: PlayerView, onPlayer = vi.fn()) {
  return render(<PartyScreen api={api} worldId="w1" me={me} rules={politicsRules()} onPlayer={onPlayer} />);
}

describe("Sem partido", () => {
  it("lista os partidos do país e entra num aberto", async () => {
    const joined = playerView({ party: { id: "ada", role: "MEMBRO" } });
    const { api, get, post } = fakeApi(partyView(), [summary(), ada], { player: joined });
    const onPlayer = vi.fn();
    renderScreen(api, playerView(), onPlayer);

    const list = within(await screen.findByRole("list", { name: "Partidos do país" }));
    expect(get).toHaveBeenCalledWith(`${W}/parties?country=PI`);
    const mca = within(list.getByRole("listitem", { name: "Movimento Caatinga" }));
    expect(mca.getByText("Fechado, por aprovação")).toBeInTheDocument();
    expect(mca.getByRole("button", { name: "Pedir entrada no MCA Movimento Caatinga" })).toBeEnabled();
    const row = within(list.getByRole("listitem", { name: "Aliança do Agreste" }));
    expect(row.getByText(/5 membros, líder Mandacaru/)).toBeInTheDocument();

    fireEvent.click(row.getByRole("button", { name: "Entrar no ADA Aliança do Agreste" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/parties/ada/join`, { commandId: expect.any(String) }));
    await vi.waitFor(() => expect(onPlayer).toHaveBeenCalledWith(joined));
  });

  it("mostra o pedido enviado e o cancela", async () => {
    const { api, post } = fakeApi(partyView(), [summary(), ada]);
    renderScreen(api, playerView({ partyRequestId: "mca" }));

    const list = within(await screen.findByRole("list", { name: "Partidos do país" }));
    const mca = within(list.getByRole("listitem", { name: "Movimento Caatinga" }));
    expect(mca.getByText("Pedido enviado")).toBeInTheDocument();
    const other = within(list.getByRole("listitem", { name: "Aliança do Agreste" }));
    expect(other.getByRole("button", { name: "Entrar" })).toBeDisabled();
    expect(other.getByText("Cancele o pedido pendente antes")).toBeInTheDocument();

    fireEvent.click(mca.getByRole("button", { name: /Cancelar pedido/ }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/parties/mca/leave`, { commandId: expect.any(String) }));
  });

  it("bloqueia a fundação abaixo do nível e funda com o nome", async () => {
    const { api, post } = fakeApi(partyView(), []);
    const { rerender } = renderScreen(api, playerView({ level: 5 }));
    expect(await screen.findByText("Ainda não há partido neste país.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Fundar partido" })).toBeDisabled();
    expect(screen.getByText("Fundar partido exige nível 20; você está no 5")).toBeInTheDocument();
    expect(screen.getByText(/A sede fica em/)).toHaveTextContent("Teresina");

    rerender(<PartyScreen api={api} worldId="w1" me={playerView({ level: 30 })} rules={politicsRules()} onPlayer={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("Nome do partido"), { target: { value: "  Frente do Sertão " } });
    fireEvent.click(screen.getByRole("button", { name: "Fundar partido" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/parties`, { commandId: expect.any(String), name: "Frente do Sertão" }),
    );
  });
});

describe("Com partido", () => {
  it("abre em Membros, mostra a elite e aprova um pedido", async () => {
    const party = partyView({ construction: null });
    const { api, get, post } = fakeApi(party);
    renderScreen(api, leader());

    expect(await screen.findByRole("heading", { level: 2, name: "Movimento Caatinga" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith(`${W}/parties/mca`);
    expect(screen.getByRole("tab", { name: /Membros/ })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("tab", { name: /Membros/ })).toHaveTextContent("1 pedido");
    expect(screen.getByText("Teresina")).toBeInTheDocument();

    const table = within(screen.getByRole("table", { name: "3 membros" }));
    const rows = table.getAllByRole("row");
    expect(rows[2]).toHaveTextContent("sim");
    expect(rows[3]).toHaveTextContent(/Nível abaixo de 70/);
    expect(rows[1]).toHaveTextContent("Líder não recebe");

    const requests = within(screen.getByRole("list", { name: "Pedidos de entrada" }));
    fireEvent.click(requests.getByRole("button", { name: "Aprovar Jogador 4" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/parties/mca/requests`, {
        commandId: expect.any(String),
        accountId: "jogador-4",
        approve: true,
      }),
    );
  });

  it("membro comum não vê pedidos nem configurações e pode sair", async () => {
    const { api, post } = fakeApi(partyView({ construction: null }));
    renderScreen(api, playerView({ accountId: "jogador-3", party: { id: "mca", role: "MEMBRO" } }));

    await screen.findByRole("heading", { level: 2, name: "Movimento Caatinga" });
    expect(screen.queryByRole("list", { name: "Pedidos de entrada" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Salvar configurações" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Sair do partido" }));
    fireEvent.click(screen.getByRole("button", { name: "Sair agora" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/parties/mca/leave`, { commandId: expect.any(String) }));
  });

  it("Caixa: doa e salva os salários com o corpo certo", async () => {
    const { api, post } = fakeApi(partyView({ construction: null }));
    renderScreen(api, leader());

    fireEvent.click(await screen.findByRole("tab", { name: "Caixa" }));
    const donate = screen.getByRole("button", { name: "Doar" });
    expect(donate).toBeDisabled();
    fireEvent.change(screen.getByLabelText("Valor"), { target: { value: "5000" } });
    fireEvent.click(donate);
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/parties/mca/donate`, { commandId: expect.any(String), amount: 5000 }),
    );

    // Só o vice é elite entre os pagos: R$ 1.000.000 na virada.
    expect(screen.getByText(/Com a elite de hoje/)).toHaveTextContent(/R\$\s?1\.000\.000/);
    fireEvent.change(screen.getByLabelText("Membro, cada um"), { target: { value: "200000" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar salários" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/parties/mca/salaries`, {
        commandId: expect.any(String),
        salaries: { VICE: 1000000, PORTA_VOZ: 750000, SECRETARIO: 500000, MEMBRO: 200000 },
      }),
    );

    const ledger = within(screen.getByRole("table", { name: "Livro-caixa" }));
    expect(ledger.getByText(/\+ R\$\s?5\.000\.000/)).toHaveClass("pol-income");
  });

  it("Caixa: bloqueia salário acima do teto e mostra a dívida", async () => {
    const { api } = fakeApi(partyView({ construction: null, maintenanceDebt: 300000 }));
    renderScreen(api, leader());

    fireEvent.click(await screen.findByRole("tab", { name: "Caixa" }));
    expect(screen.getByRole("heading", { name: /O partido deve R\$\s?300\.000 de manutenção/ })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Vice"), { target: { value: "9000000" } });
    expect(screen.getByRole("button", { name: "Salvar salários" })).toBeDisabled();
    expect(screen.getByText(/O teto é R\$\s?2\.500\.000 por pessoa/)).toBeInTheDocument();
  });

  it("Prédios: obra em curso bloqueia com o motivo", async () => {
    const { api } = fakeApi(partyView({ construction: { building: "AGENCIA_VIAGENS", startedAt: null, endsAt: inHours(5) } }));
    renderScreen(api, leader());

    fireEvent.click(await screen.findByRole("tab", { name: "Prédios" }));
    expect(screen.getByRole("heading", { name: "Agência de viagens sobe para o nível 4" })).toBeInTheDocument();
    const sede = within(screen.getByRole("row", { name: "Sede de formação" }));
    expect(sede.getByRole("button", { name: "Construir nível 3" })).toBeDisabled();
    expect(sede.getByText("Já há uma obra em curso: Agência de viagens")).toBeInTheDocument();
    expect(sede.getByText("+4% de XP")).toBeInTheDocument();
    expect(sede.getByText(/8 h de jogo/)).toBeInTheDocument();
    expect(within(screen.getByRole("row", { name: "Agência de viagens" })).getByText("Em obra")).toBeInTheDocument();
  });

  it("Prédios: mostra o andamento da obra pelo início e o fim", async () => {
    const startedAt = new Date(Date.now() - 3 * 3_600_000).toISOString();
    const { api } = fakeApi(partyView({ construction: { building: "AGENCIA_VIAGENS", startedAt, endsAt: inHours(1) } }));
    renderScreen(api, leader());

    fireEvent.click(await screen.findByRole("tab", { name: "Prédios" }));
    const bar = screen.getByRole("progressbar", { name: "Andamento da obra" });
    expect(Number(bar.getAttribute("aria-valuenow"))).toBeGreaterThanOrEqual(74);
    expect(Number(bar.getAttribute("aria-valuenow"))).toBeLessThanOrEqual(75);
  });

  it("Prédios: constrói o próximo nível", async () => {
    const { api, post } = fakeApi(partyView({ construction: null }));
    renderScreen(api, leader());

    fireEvent.click(await screen.findByRole("tab", { name: "Prédios" }));
    const sede = within(screen.getByRole("row", { name: "Sede de formação" }));
    fireEvent.click(sede.getByRole("button", { name: "Construir nível 3 de Sede de formação" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${W}/parties/mca/buildings`, {
        commandId: expect.any(String),
        building: "SEDE_FORMACAO",
      }),
    );
    // Caixa de R$ 48.250.000 não cobre o nível 4 da agência (R$ 75.000.000).
    const agency = within(screen.getByRole("row", { name: "Agência de viagens" }));
    expect(agency.getByRole("button", { name: "Construir nível 4" })).toBeDisabled();
    expect(agency.getByText(/o nível 4 custa R\$\s?75\.000\.000/)).toBeInTheDocument();
  });

  it("Sede: bloqueia a mudança enquanto o prazo não libera", async () => {
    const { api } = fakeApi(partyView({ construction: null, hqMoveAllowedAt: inHours(52) }));
    renderScreen(api, leader({ location: { id: "pi-picos", name: "Picos" } }));

    fireEvent.click(await screen.findByRole("tab", { name: "Sede" }));
    const button = screen.getByRole("button", { name: "Mudar a sede para Picos" });
    expect(button).toBeDisabled();
    expect(button).toHaveAccessibleDescription(/A sede só muda de novo a partir de/);
    expect(screen.getByText("7 dias desde a última mudança")).toBeInTheDocument();
  });

  it("Sede: o líder vê o custo certo quando a mudança é para outro país", async () => {
    const hqMove = { provinceId: "ce-sobral", provinceName: "Sobral", countryId: "CE", otherCountry: true, cost: 25000000, traveling: false };
    const { api } = fakeApi(partyView({ construction: null, hqMove }));
    renderScreen(api, leader({ location: { id: "ce-sobral", name: "Sobral" } }));

    fireEvent.click(await screen.findByRole("tab", { name: "Sede" }));
    expect(screen.getByText(/Mudar para Sobral custa R\$\s?25\.000\.000 e troca de país/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Mudar a sede para Sobral" }));
    expect(screen.getByText(/Sobral é de outro país: o partido perde as cadeiras/)).toBeInTheDocument();
  });

  it("Sede: muda com confirmação", async () => {
    const { api, post } = fakeApi(partyView({ construction: null }));
    renderScreen(api, leader({ location: { id: "pi-picos", name: "Picos" } }));

    fireEvent.click(await screen.findByRole("tab", { name: "Sede" }));
    fireEvent.click(screen.getByRole("button", { name: "Mudar a sede para Picos" }));
    expect(screen.getByText(/perder as cadeiras/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Confirmar a mudança para Picos" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${W}/parties/mca/hq`, { commandId: expect.any(String) }));
  });
});
