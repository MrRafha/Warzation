import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import type { ArticleSummary, ArticleView, FeedView } from "./pressApi";
import { PressTab } from "./PressTab";

const BASE = "/api/v1/worlds/w1";

function summary(overrides: Partial<ArticleSummary> = {}): ArticleSummary {
  return {
    id: "a1",
    authorId: "jogador-2",
    authorName: "Jogador 2",
    language: "PT",
    title: "Floriano livre",
    preview: "Texto",
    score: 4,
    likes: 1,
    dislikes: 1,
    comments: 0,
    createdAt: "2026-12-07T10:00:00Z",
    editedAt: null,
    prize: null,
    myVote: null,
    newspaperId: null,
    newspaperName: null,
    partyId: null,
    partyName: null,
    ...overrides,
  };
}

function feed(overrides: Partial<FeedView> = {}): FeedView {
  return {
    articles: [summary()],
    languages: ["PT", "EN", "RU"],
    prizeLanguages: ["PT", "EN"],
    language: null,
    sort: "RECENTES",
    page: 0,
    nextArticleAt: null,
    titleMin: 3,
    titleMax: 80,
    bodyMin: 10,
    bodyMax: 5000,
    commentMax: 500,
    myWeight: 5,
    reputation: 12,
    ...overrides,
  };
}

function article(overrides: Partial<ArticleView> = {}): ArticleView {
  return {
    article: summary(),
    body: "Floriano merece decidir o próprio destino.",
    votesUntil: "2099-01-01T00:00:00Z",
    mine: false,
    voteProblem: null,
    myWeight: 5,
    comments: [],
    ...overrides,
  };
}

describe("PressTab", () => {
  it("abre um artigo e vota com o peso do nível", async () => {
    const get = vi.fn((path: string) => Promise.resolve(path.startsWith(`${BASE}/articles?`) ? feed() : article()));
    const post = vi.fn().mockResolvedValue({
      status: "APPLIED",
      article: article({
        article: summary({ score: 9, likes: 2, myVote: true }),
        voteProblem: "você já votou neste artigo",
      }),
    });
    render(<PressTab api={{ get, post } as unknown as ApiClient} worldId="w1" />);
    expect(await screen.findByText(/sua reputação é 12/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Floriano livre" }));
    fireEvent.click(await screen.findByRole("button", { name: "Gostei (+5)" }));
    expect(await screen.findByText(/9 pontos/)).toBeTruthy();
    expect(screen.getByText(/Voto: você já votou neste artigo/)).toBeTruthy();
    expect(post).toHaveBeenCalledWith(`${BASE}/articles/a1/vote`, expect.objectContaining({ up: true }));
  });

  it("publica um artigo e abre ele", async () => {
    const get = vi.fn((path: string) =>
      Promise.resolve(
        path.startsWith(`${BASE}/articles?`)
          ? feed({ articles: [] })
          : article({
              article: summary({ id: "a2", title: "Meu artigo" }),
              mine: true,
              voteProblem: "não se vota no próprio artigo",
            }),
      ),
    );
    const post = vi.fn().mockResolvedValue({
      status: "APPLIED",
      article: article({
        article: summary({ id: "a2", title: "Meu artigo" }),
        mine: true,
        voteProblem: "não se vota no próprio artigo",
      }),
    });
    render(<PressTab api={{ get, post } as unknown as ApiClient} worldId="w1" />);
    fireEvent.click(await screen.findByRole("button", { name: "Escrever artigo" }));
    fireEvent.change(screen.getByLabelText("Título"), { target: { value: "Meu artigo" } });
    fireEvent.change(screen.getByLabelText("Texto"), { target: { value: "Um texto com mais de dez letras." } });
    fireEvent.click(screen.getByRole("button", { name: "Publicar" }));
    expect(await screen.findByRole("heading", { name: "Meu artigo" })).toBeTruthy();
    expect(post).toHaveBeenCalledWith(
      `${BASE}/articles`,
      expect.objectContaining({ language: "PT", title: "Meu artigo" }),
    );
    expect(screen.getByRole("button", { name: "Editar artigo" })).toBeTruthy();
  });
});
