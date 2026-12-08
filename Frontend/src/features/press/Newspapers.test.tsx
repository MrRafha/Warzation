import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import type { NewspaperList, NewspaperView } from "./pressApi";
import { NewspaperScreen } from "./NewspaperScreen";
import { NewspapersSection } from "./NewspapersSection";

const BASE = "/api/v1/worlds/w1/newspapers";

function list(overrides: Partial<NewspaperList> = {}): NewspaperList {
  return {
    newspapers: [],
    mine: null,
    invites: [],
    createProblem: null,
    cost: 100_000,
    minLevel: 10,
    nameMin: 3,
    nameMax: 40,
    sloganMax: 100,
    languages: ["GERAL", "PT", "EN"],
    ...overrides,
  };
}

function paper(overrides: Partial<NewspaperView> = {}): NewspaperView {
  return {
    newspaper: {
      id: "n1",
      name: "Diário do Piauí",
      slogan: "Notícias do sertão",
      language: "PT",
      provinceId: "pi-floriano",
      provinceName: "Floriano",
      ownerId: "jogador-1",
      ownerName: "Jogador 1",
      subscribers: 0,
      articles: 0,
    },
    treasury: 0,
    staff: [{ accountId: "jogador-1", name: "Jogador 1", role: "DONO", joinedAt: "x", postedToday: false }],
    invites: [],
    openSlots: { EDITOR_CHEFE: 1, EDITOR: 2, COLUNISTA: 2, REPORTER: 2 },
    myRole: "DONO",
    subscribed: false,
    subscribeProblem: null,
    publishProblem: null,
    headline: null,
    articles: [],
    open: true,
    ads: [],
    adPrice: 10_000,
    adHours: [24, 72],
    adsPaused: false,
    adProblem: null,
    adLinks: [{ type: "PERFIL", id: "jogador-2", name: "Jogador 2" }],
    salaries: { EDITOR_CHEFE: 0, EDITOR: 0, COLUNISTA: 0, REPORTER: 0, DONO: 0 },
    moveCost: 5_000_000,
    moveProblem: "a sede já é a província onde você está",
    closeProblem: null,
    countryName: "Piauí",
    sealed: false,
    official: false,
    officialInvited: false,
    canInviteOfficial: false,
    ...overrides,
  };
}

describe("NewspapersSection", () => {
  it("cria um jornal e abre ele", async () => {
    const get = vi.fn().mockResolvedValue(list());
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", newspaper: paper() });
    const onOpen = vi.fn();
    render(<NewspapersSection api={{ get, post } as unknown as ApiClient} worldId="w1" onOpen={onOpen} />);
    fireEvent.click(await screen.findByRole("button", { name: /Criar jornal/ }));
    fireEvent.change(screen.getByLabelText("Nome do jornal"), { target: { value: "Diário do Piauí" } });
    fireEvent.click(screen.getByRole("button", { name: "Criar" }));
    await vi.waitFor(() => expect(onOpen).toHaveBeenCalledWith("n1"));
    expect(post).toHaveBeenCalledWith(BASE, expect.objectContaining({ name: "Diário do Piauí", language: "PT" }));
  });

  it("explica por que não dá para criar", async () => {
    const get = vi.fn().mockResolvedValue(list({ createProblem: "cria jornal quem tem nível 10 ou mais" }));
    render(<NewspapersSection api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" onOpen={vi.fn()} />);
    expect(await screen.findByText(/Criar jornal: cria jornal quem tem nível 10 ou mais/)).toBeTruthy();
  });
});

describe("NewspaperScreen", () => {
  it("o dono convida e só fecha depois de confirmar", async () => {
    const get = vi.fn((path: string) =>
      Promise.resolve(
        path.endsWith("/messages")
          ? { contacts: [{ accountId: "jogador-2", name: "Jogador 2", countryName: null }] }
          : paper(),
      ),
    );
    const post = vi
      .fn()
      .mockResolvedValueOnce({ status: "APPLIED", newspaper: paper() })
      .mockResolvedValueOnce({ status: "APPLIED", newspaper: paper({ open: false, staff: [] }) });
    render(
      <NewspaperScreen
        api={{ get, post } as unknown as ApiClient}
        worldId="w1"
        newspaperId="n1"
        myId="jogador-1"
        onBack={vi.fn()}
        onOpenArticle={vi.fn()}
      />,
    );
    await screen.findByRole("option", { name: "Jogador 2" });
    fireEvent.change(screen.getByLabelText("Convidar"), { target: { value: "jogador-2" } });
    fireEvent.change(screen.getByLabelText("Cargo"), { target: { value: "EDITOR" } });
    fireEvent.click(screen.getByRole("button", { name: "Convidar" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(
        `${BASE}/n1/invites`,
        expect.objectContaining({ accountId: "jogador-2", role: "EDITOR" }),
      ),
    );
    fireEvent.click(await screen.findByRole("button", { name: "Fechar o jornal" }));
    expect(screen.getByText("irreversível")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Fechar o jornal para sempre" }));
    await vi.waitFor(() => expect(post).toHaveBeenLastCalledWith(`${BASE}/n1/close`, expect.anything()));
  });

  it("compra um anúncio de 3 dias pelo triplo do preço", async () => {
    const get = vi.fn((path: string) =>
      Promise.resolve(path.endsWith("/messages") ? { contacts: [] } : paper({ myRole: null })),
    );
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", newspaper: paper({ myRole: null }) });
    render(
      <NewspaperScreen
        api={{ get, post } as unknown as ApiClient}
        worldId="w1"
        newspaperId="n1"
        myId="jogador-2"
        onBack={vi.fn()}
        onOpenArticle={vi.fn()}
      />,
    );
    fireEvent.click(await screen.findByRole("button", { name: /Anunciar aqui/ }));
    fireEvent.change(screen.getByLabelText("Texto do anúncio"), { target: { value: "Vote em mim" } });
    fireEvent.change(screen.getByLabelText("Duração"), { target: { value: "72" } });
    expect(screen.getByText(/Custa R\$\s?30\.000/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Comprar anúncio" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(
        `${BASE}/n1/ads`,
        expect.objectContaining({ text: "Vote em mim", linkType: "PERFIL", linkId: "jogador-2", hours: 72 }),
      ),
    );
  });

  it("o dono fixa os salários", async () => {
    const get = vi.fn((path: string) => Promise.resolve(path.endsWith("/messages") ? { contacts: [] } : paper()));
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", newspaper: paper() });
    render(
      <NewspaperScreen
        api={{ get, post } as unknown as ApiClient}
        worldId="w1"
        newspaperId="n1"
        myId="jogador-1"
        onBack={vi.fn()}
        onOpenArticle={vi.fn()}
      />,
    );
    fireEvent.change(await screen.findByLabelText("Repórter"), { target: { value: "5000" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar salários" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith(
        `${BASE}/n1/salaries`,
        expect.objectContaining({ salaries: expect.objectContaining({ REPORTER: 5000, DONO: 0 }) }),
      ),
    );
    expect(screen.getByText(/Mudar a sede: a sede já é a província onde você está/)).toBeTruthy();
  });

  it("o selado avisa, e o dono aceita virar o jornal oficial", async () => {
    const get = vi.fn((path: string) =>
      Promise.resolve(path.endsWith("/messages") ? { contacts: [] } : paper({ sealed: true, officialInvited: true })),
    );
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", newspaper: paper({ official: true }) });
    render(
      <NewspaperScreen
        api={{ get, post } as unknown as ApiClient}
        worldId="w1"
        newspaperId="n1"
        myId="jogador-1"
        onBack={vi.fn()}
        onOpenArticle={vi.fn()}
      />,
    );
    expect(await screen.findByText(/Selado pela censura de Piauí/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Aceitar" }));
    expect(await screen.findByText("Jornal oficial de Piauí.")).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${BASE}/n1/official/answer`, expect.objectContaining({ accept: true }));
  });
});
