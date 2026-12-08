import { fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { billsView, billView, politicsView } from "../../test/politicsFixtures";
import { playerView } from "../../test/worldFixtures";
import { changeText } from "./parliament/BillItem";
import { ParliamentScreen } from "./ParliamentScreen";
import type { BillKind, BillsView, PoliticsView } from "./types";

function fakeApi(routes: Record<string, unknown>, post: unknown = {}) {
  const get = vi.fn(async (path: string) => {
    const key = Object.keys(routes).find((prefix) => path.includes(prefix));
    return key ? routes[key] : {};
  });
  const postFn = vi.fn().mockResolvedValue(post);
  return { api: { get, post: postFn } as unknown as ApiClient, get, post: postFn };
}

const C = "/api/v1/worlds/w1/countries/PI";
const leader = playerView({ party: { id: "mca", role: "LIDER" } });

function renderScreen(
  options: { bills?: BillsView; politics?: PoliticsView; post?: unknown; me?: typeof leader; proposeKind?: BillKind } = {},
) {
  const politics = options.politics ?? politicsView();
  const fake = fakeApi({ "/bills": options.bills ?? billsView(), "/politics": politicsView() }, options.post ?? {});
  const onPolitics = vi.fn();
  render(
    <ParliamentScreen
      api={fake.api}
      worldId="w1"
      me={options.me ?? leader}
      rules={politicsRules()}
      politics={politics}
      onPolitics={onPolitics}
      proposeKind={options.proposeKind}
    />,
  );
  return { ...fake, onPolitics };
}

const article = async (title: string) => within(await screen.findByRole("article", { name: title }));

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("Parlamento", () => {
  it("desenha o hemiciclo com rótulo acessível e a composição em tabela", async () => {
    renderScreen();
    const hemicycle = screen.getByRole("img", { name: /^Hemiciclo de 50 cadeiras/ });
    const label = hemicycle.getAttribute("aria-label") ?? "";
    expect(label).toContain("Movimento Caatinga 21, União Ribeirinha 14, Aliança do Agreste 10 (1 vaga), Verde-Mar 5");
    expect(label).toContain("A maioria absoluta é 26 cadeiras");
    expect(label).toContain("Sua cadeira está na bancada Movimento Caatinga");
    expect(hemicycle.querySelectorAll("circle[stroke='#6f8590']")).toHaveLength(1);
    expect(screen.getByText("Você é deputado pelo Movimento Caatinga e chefe de Estado")).toBeInTheDocument();

    const table = within(screen.getByRole("table", { name: "50 cadeiras por partido" }));
    expect(table.getByRole("row", { name: /Aliança do Agreste 10 9 1/ })).toBeInTheDocument();
    expect(screen.getByText(/Cadeira vaga é do partido que a ganhou/)).toBeInTheDocument();
    await screen.findByRole("article", { name: "Diamante a 10%" });
  });

  it("mostra o projeto em votação e vota sim", async () => {
    const { post } = renderScreen({ post: { commandId: "x", status: "APPLIED", billId: "b1", bills: billsView() } });
    const tax = await article("Diamante a 10%");
    expect(tax.getByText("Imposto de 10% sobre Diamante")).toBeInTheDocument();
    expect(tax.getByRole("img", { name: "18 sim, 11 não, 20 legisladores sem voto" })).toBeInTheDocument();
    expect(tax.getByText(/o voto do Ministro da Economia decide na hora/)).toBeInTheDocument();
    expect(tax.getByText(/O ministro é Jogador 2 e ainda não votou/)).toBeInTheDocument();

    const size = await article("100 cadeiras");
    expect(size.getByText("100 cadeiras a partir da próxima eleição")).toBeInTheDocument();
    expect(size.getByText(/Você votou não/)).toBeInTheDocument();
    expect(size.queryByRole("button", { name: "Votar sim" })).not.toBeInTheDocument();

    fireEvent.click(tax.getByRole("button", { name: "Votar sim" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${C}/bills/b1/vote`, { commandId: expect.any(String), approve: true }),
    );
  });

  it("recarrega a política quando o voto do ministro aprova a lei de imposto na hora", async () => {
    const minister = playerView({ accountId: "jogador-2", name: "Jogador 2" });
    const decided = billsView({
      open: [],
      recent: [billView({ status: "APROVADO", closedAt: "2026-12-07T10:00:00Z", myVote: true })],
    });
    const { get, onPolitics } = renderScreen({
      me: minister,
      post: { commandId: "x", status: "APPLIED", billId: "b1", bills: decided },
    });
    const tax = await article("Diamante a 10%");
    expect(tax.getByText(/Você é o Ministro da Economia: seu voto decide esta lei/)).toBeInTheDocument();
    fireEvent.click(tax.getByRole("button", { name: "Votar sim" }));
    await vi.waitFor(() => expect(onPolitics).toHaveBeenCalled());
    expect(get).toHaveBeenCalledWith(`${C}/politics`);
  });

  it("veta só depois de confirmar", async () => {
    const { post } = renderScreen({ post: { commandId: "x", status: "APPLIED", billId: "b1", bills: billsView() } });
    const tax = await article("Diamante a 10%");
    fireEvent.click(tax.getByRole("button", { name: "Vetar projeto" }));
    expect(post).not.toHaveBeenCalled();
    const confirm = within(tax.getByRole("group", { name: "Confirmar veto" }));
    fireEvent.click(confirm.getByRole("button", { name: "Confirmar veto" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${C}/bills/b1/veto`, { commandId: expect.any(String) }));
  });

  it("Declarar guerra abre direto na proposta de autorização de guerra", async () => {
    renderScreen({ proposeKind: "AUTORIZACAO_DE_GUERRA" });
    expect(await screen.findByRole("tab", { name: "Propor" })).toHaveAttribute("aria-selected", "true");
    expect(await screen.findByRole("radio", { name: "Autorização de guerra" })).toBeChecked();
  });

  it("propõe lei de imposto e troca os campos conforme o tipo", async () => {
    const onlySize = billsView({ open: [billsView().open[1]], recent: [] });
    const { post } = renderScreen({
      bills: onlySize,
      post: { commandId: "x", status: "APPLIED", billId: "b9", bills: onlySize },
    });
    await screen.findByRole("article", { name: "100 cadeiras" });
    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));

    expect(screen.queryByLabelText("Recurso")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Tamanho do parlamento" }));
    expect(screen.getByRole("radio", { name: /^50/ })).toBeDisabled();
    expect(screen.getByRole("radio", { name: "100" })).toBeInTheDocument();
    expect(screen.getByText("Já há um projeto de tamanho do parlamento em votação.")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("radio", { name: "Imposto" }));
    expect(screen.queryByRole("radio", { name: "100" })).not.toBeInTheDocument();
    const submit = screen.getByRole("button", { name: "Propor lei" });
    expect(submit).toBeDisabled();
    expect(screen.getByText("Escreva o título.")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Petróleo a 12%" } });
    fireEvent.change(screen.getByLabelText("Texto da lei"), { target: { value: "Taxa sobre o petróleo." } });
    fireEvent.change(screen.getByLabelText("Recurso"), { target: { value: "PETROLEO" } });
    fireEvent.change(screen.getByLabelText("Taxa em %"), { target: { value: "12" } });
    expect(screen.getByText("Imposto de 12% sobre Petróleo")).toBeInTheDocument();
    fireEvent.click(submit);
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(`${C}/bills`, {
        commandId: expect.any(String),
        kind: "IMPOSTO",
        title: "Petróleo a 12%",
        description: "Taxa sobre o petróleo.",
        resource: "PETROLEO",
        percent: 12,
      }),
    );
  });

  it("explica a quem não é legislador por que não vota nem propõe", async () => {
    const citizen = playerView({ accountId: "jogador-9", name: "Jogador 9" });
    renderScreen({ me: citizen, bills: billsView({ legislator: false, canVeto: false }) });
    const tax = await article("Diamante a 10%");
    expect(tax.queryByRole("button")).not.toBeInTheDocument();
    expect(screen.getByText(/só deputados e o gabinete \(chefe de Estado e ministros\) votam/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));
    expect(screen.getByText(/Só deputados e o gabinete \(chefe de Estado e ministros\) propõem e votam leis/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Propor lei" })).not.toBeInTheDocument();
  });

  it("avisa quando o parlamento ainda não foi eleito", async () => {
    renderScreen({ politics: politicsView({ parliament: null, previous: null }), bills: billsView({ open: [], recent: [] }) });
    expect(screen.getByText(/O parlamento ainda não foi eleito/)).toBeInTheDocument();
    expect(screen.queryByRole("img", { name: /Hemiciclo/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("tab", { name: "Deputados" })).not.toBeInTheDocument();
    expect(await screen.findByText("Nenhum projeto em votação agora.")).toBeInTheDocument();
  });

  it("mostra os deputados do partido escolhido", async () => {
    renderScreen();
    fireEvent.click(screen.getByRole("tab", { name: "Deputados" }));
    const mine = within(screen.getByRole("list", { name: "Deputados do Movimento Caatinga" }));
    expect(mine.getAllByRole("listitem")).toHaveLength(21);
    expect(mine.getByText("você")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Aliança do Agreste 10/ }));
    expect(within(screen.getByRole("list", { name: "Deputados do Aliança do Agreste" })).getAllByRole("listitem")).toHaveLength(9);
    expect(screen.getByText("1 cadeira vaga do Aliança do Agreste.")).toBeInTheDocument();
  });

  it("no desktop mostra tudo em colunas, sem abas", async () => {
    vi.stubGlobal(
      "matchMedia",
      vi.fn(() => ({ matches: true, addEventListener: vi.fn(), removeEventListener: vi.fn() })),
    );
    renderScreen();
    await screen.findByRole("article", { name: "Diamante a 10%" });
    expect(screen.queryByRole("tablist")).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Propor lei" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Leis recentes" })).toBeInTheDocument();
    expect(screen.getByRole("list", { name: "Deputados do Movimento Caatinga" })).toBeInTheDocument();
  });

  it("no parlamentarismo o presidente devolve o projeto uma vez, depois de confirmar", async () => {
    const politics = politicsView({
      governmentForm: "REPUBLICA_PARLAMENTARISTA",
      primeMinister: { accountId: "jogador-2", name: "Jogador 2" },
    });
    const bills = billsView({
      legislator: false,
      canVeto: false,
      canReturn: true,
      open: [
        billView(),
        billView({ id: "b2", kind: "NOME_DO_ESTADO", title: "Novo nome", params: "Piauí Livre", returnable: false }),
        billView({ id: "b3", kind: "LEI_GENERICA", title: "Já devolvida", params: null, returnedAt: "2026-12-07T10:00:00Z", yes: 3, no: 3 }),
      ],
    });
    const { post } = renderScreen({ politics, bills, post: { commandId: "x", status: "APPLIED", billId: "b1", bills } });

    expect(screen.getByText(/Você é deputado pelo Movimento Caatinga e presidente/)).toBeInTheDocument();
    const returned = await article("Já devolvida");
    expect(returned.getByText("Devolvida")).toBeInTheDocument();
    expect(returned.getByText(/precisa também de 60% de sim entre os votos dados/)).toBeInTheDocument();
    expect(returned.getByText(/faltam 2 sim/)).toBeInTheDocument();
    expect(returned.getByText("Já foi devolvido uma vez.")).toBeInTheDocument();
    expect((await article("Novo nome")).getByText("Nome do Estado não pode ser devolvido.")).toBeInTheDocument();

    const tax = await article("Diamante a 10%");
    expect(tax.queryByRole("button", { name: "Vetar projeto" })).not.toBeInTheDocument();
    fireEvent.click(tax.getByRole("button", { name: "Devolver ao parlamento" }));
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(tax.getByRole("button", { name: "Confirmar devolução" }));
    await vi.waitFor(() => expect(post).toHaveBeenCalledWith(`${C}/bills/b1/return`, { commandId: expect.any(String) }));

    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));
    expect(screen.getByText(/Como presidente, você não é deputado e não propõe nem vota leis/)).toBeInTheDocument();
  });

  it("o primeiro-ministro propõe troca de forma e moção de censura com o indicado da lista de cidadãos", async () => {
    const politics = politicsView({
      governmentForm: "REPUBLICA_PARLAMENTARISTA",
      head: { accountId: "jogador-9", name: "Jogador 9" },
      primeMinister: { accountId: "jogador-1", name: "Jogador 1" },
    });
    const bills = billsView({
      open: [billView({ id: "m1", kind: "MOCAO_DE_CENSURA", title: "Fora", params: "jogador-2", proposer: { accountId: "jogador-2", name: "Jogador 2" } })],
    });
    const citizens = [
      { accountId: "jogador-1", name: "Jogador 1", level: 88 },
      { accountId: "jogador-2", name: "Jogador 2", level: 81 },
      { accountId: "jogador-3", name: "Jogador 3", level: 12 },
    ];
    const fake = fakeApi({ "/bills": bills, "/politics": politics, "/citizens": citizens }, { commandId: "x", status: "APPLIED", billId: "n", bills });
    render(<ParliamentScreen api={fake.api} worldId="w1" me={leader} rules={politicsRules()} politics={politics} onPolitics={vi.fn()} />);

    expect((await article("Fora")).getByText("Novo primeiro-ministro: Jogador 2")).toBeInTheDocument();
    expect(screen.getByText(/Você é deputado pelo Movimento Caatinga e primeiro-ministro/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));
    fireEvent.click(screen.getByRole("radio", { name: "Forma de governo" }));
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Volta da república" } });
    fireEvent.change(screen.getByLabelText("Texto da lei"), { target: { value: "Texto" } });
    // Há eleição em votação na fixture: a troca de forma espera o resultado.
    expect(screen.getByText("Há eleição em votação; espere o resultado para propor.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Propor lei" })).toBeDisabled();

    fireEvent.click(screen.getByRole("radio", { name: "Moção de censura" }));
    const nominee = screen.getByRole("combobox", { name: "Novo primeiro-ministro" });
    expect(await within(nominee).findByRole("option", { name: "Jogador 3, nível 12 (precisa de nível 20)" })).toBeDisabled();
    expect(within(nominee).queryByRole("option", { name: /Jogador 1/ })).not.toBeInTheDocument();
  });

  it("propõe a monarquia com o candidato a monarca e mostra o projeto de herdeiro", async () => {
    const politics = politicsView({ election: null });
    const bills = billsView({
      open: [billView({ id: "h1", kind: "APROVACAO_DE_HERDEIRO", title: "Herdeiro", params: "jogador-2", majority: "ABSOLUTA_70", proposer: { accountId: "jogador-2", name: "Jogador 2" }, yes: 4, no: 1, eligible: 6 })],
      recent: [billView({ id: "c0", kind: "FORMA_DE_GOVERNO", title: "Coroa antiga", params: "MONARQUIA_CONSTITUCIONAL:jogador-2", status: "REJEITADO", closedAt: "2026-12-06T09:00:00Z" })],
    });
    const citizens = [
      { accountId: "jogador-1", name: "Jogador 1", level: 88 },
      { accountId: "jogador-2", name: "Jogador 2", level: 81 },
    ];
    const fake = fakeApi({ "/bills": bills, "/politics": politics, "/citizens": citizens }, { commandId: "x", status: "APPLIED", billId: "n", bills });
    render(<ParliamentScreen api={fake.api} worldId="w1" me={leader} rules={politicsRules()} politics={politics} onPolitics={vi.fn()} />);

    const heir = await article("Herdeiro");
    expect(heir.getByText("Novo herdeiro do trono: Jogador 2")).toBeInTheDocument();
    expect(heir.getByText(/e sim em pelo menos 70% dos votos dados/)).toBeInTheDocument();
    expect(changeText({ kind: "FORMA_DE_GOVERNO", params: "MONARQUIA_CONSTITUCIONAL:jogador-2" }, () => "Jogador 2")).toBe(
      "Nova forma de governo: Monarquia constitucional, com Jogador 2 de monarca",
    );

    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));
    expect(screen.queryByRole("radio", { name: "Aprovação de herdeiro" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Forma de governo" }));
    fireEvent.click(screen.getByRole("radio", { name: "Monarquia constitucional" }));
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Coroa nova" } });
    fireEvent.change(screen.getByLabelText("Texto da lei"), { target: { value: "Texto" } });
    expect(screen.getByText("Escolha o candidato a monarca.")).toBeInTheDocument();
    const monarch = screen.getByRole("combobox", { name: "Candidato a monarca" });
    await within(monarch).findByRole("option", { name: "Jogador 1, nível 88" });
    fireEvent.change(monarch, { target: { value: "jogador-1" } });
    fireEvent.click(screen.getByRole("button", { name: "Propor lei" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/bills`, {
        commandId: expect.any(String),
        kind: "FORMA_DE_GOVERNO",
        title: "Coroa nova",
        description: "Texto",
        form: "MONARQUIA_CONSTITUCIONAL",
        accountId: "jogador-1",
      }),
    );
  });

  it("na ditadura o ditador propõe sem parlamento e pode declarar a república", async () => {
    const politics = politicsView({
      governmentForm: "DITADURA",
      head: { accountId: "jogador-1", name: "Jogador 1" },
      election: null,
    });
    const bills = billsView({ open: [] });
    const fake = fakeApi({ "/bills": bills, "/politics": politics }, { commandId: "x", status: "APPLIED", billId: "n", bills });
    render(<ParliamentScreen api={fake.api} worldId="w1" me={leader} rules={politicsRules()} politics={politics} onPolitics={vi.fn()} />);

    fireEvent.click(await screen.findByRole("tab", { name: "Propor" }));
    expect(screen.queryByRole("radio", { name: "Forma de governo" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Declaração de república" }));
    expect(screen.getByText(/Passa na hora: o país volta a ser república/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Fim da ditadura" } });
    fireEvent.change(screen.getByLabelText("Texto da lei"), { target: { value: "Texto" } });
    fireEvent.click(screen.getByRole("button", { name: "Propor lei" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/bills`, {
        commandId: expect.any(String),
        kind: "DECLARACAO_DE_REPUBLICA",
        title: "Fim da ditadura",
        description: "Texto",
      }),
    );
  });

  it("na ditadura quem não é do governo vê o parlamento dissolvido", async () => {
    const politics = politicsView({
      governmentForm: "DITADURA",
      head: { accountId: "jogador-9", name: "Jogador 9" },
      election: null,
    });
    const bills = billsView({ open: [], legislator: false });
    const fake = fakeApi({ "/bills": bills, "/politics": politics });
    render(<ParliamentScreen api={fake.api} worldId="w1" me={leader} rules={politicsRules()} politics={politics} onPolitics={vi.fn()} />);
    fireEvent.click(await screen.findByRole("tab", { name: "Propor" }));
    expect(screen.getByText(/só o ditador propõe e vota leis/)).toBeInTheDocument();
  });

  it("propõe a transferência de uma província e mostra a aprovação do outro país", async () => {
    const politics = politicsView({ election: null });
    const bills = billsView({
      open: [
        billView({ id: "a1", kind: "APROVACAO_DE_TRANSFERENCIA", title: "Receber Sobral", params: "ce-sobral:CE", subject: "Sobral de Ceará" }),
      ],
    });
    const fake = fakeApi({ "/bills": bills, "/politics": politics }, { commandId: "x", status: "APPLIED", billId: "n", bills });
    render(<ParliamentScreen api={fake.api} worldId="w1" me={leader} rules={politicsRules()} politics={politics} onPolitics={vi.fn()} />);

    const approval = await article("Receber Sobral");
    expect(approval.getByText("Recebe Sobral de Ceará; o chefe do governo precisa votar")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Propor" }));
    fireEvent.click(screen.getByRole("radio", { name: "Transferência de província" }));
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Parnaíba" } });
    fireEvent.change(screen.getByLabelText("Texto da lei"), { target: { value: "Texto" } });
    expect(screen.getByText("Escolha a província.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Província"), { target: { value: "pi-parnaiba" } });
    expect(screen.getByText("Escolha o país que recebe.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("País que recebe"), { target: { value: "CE" } });
    fireEvent.click(screen.getByRole("button", { name: "Propor lei" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/bills`, {
        commandId: expect.any(String),
        kind: "TRANSFERENCIA_DE_PROVINCIA",
        title: "Parnaíba",
        description: "Texto",
        provinceId: "pi-parnaiba",
        countryId: "CE",
      }),
    );
  });
});

