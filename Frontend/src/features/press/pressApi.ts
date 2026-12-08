import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";

export type ArticleSort = "RECENTES" | "EM_ALTA";

export type ArticleSummary = {
  id: string;
  authorId: string;
  authorName: string | null;
  language: string;
  title: string;
  preview: string;
  score: number;
  likes: number;
  dislikes: number;
  comments: number;
  createdAt: string;
  editedAt: string | null;
  prize: number | null;
  myVote: boolean | null;
};

export type ArticleComment = {
  id: string;
  authorId: string;
  authorName: string | null;
  parentId: string | null;
  body: string;
  likes: number;
  createdAt: string;
  liked: boolean;
};

export type ArticleView = {
  article: ArticleSummary;
  body: string;
  votesUntil: string;
  mine: boolean;
  voteProblem: string | null;
  myWeight: number;
  comments: ArticleComment[];
};

export type FeedView = {
  articles: ArticleSummary[];
  languages: string[];
  language: string | null;
  sort: ArticleSort;
  page: number;
  nextArticleAt: string | null;
  titleMin: number;
  titleMax: number;
  bodyMin: number;
  bodyMax: number;
  commentMax: number;
  myWeight: number;
  reputation: number;
};

export type PressResult = { status: "APPLIED" | "DUPLICATE"; article: ArticleView };

const base = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}`;
const one = (w: string, id: string) => `${base(w)}/articles/${encodeURIComponent(id)}`;

export const getFeed = (api: ApiClient, w: string, sort: ArticleSort, language: string) =>
  api.get<FeedView>(`${base(w)}/articles?sort=${sort}${language ? `&language=${encodeURIComponent(language)}` : ""}`);
export const getArticle = (api: ApiClient, w: string, id: string) => api.get<ArticleView>(one(w, id));
export const publishArticle = (api: ApiClient, w: string, language: string, title: string, body: string) =>
  api.post<PressResult>(`${base(w)}/articles`, { commandId: newId(), language, title, body });
export const editArticle = (api: ApiClient, w: string, id: string, title: string, body: string) =>
  api.post<PressResult>(`${one(w, id)}/edit`, { commandId: newId(), title, body });
export const voteArticle = (api: ApiClient, w: string, id: string, up: boolean) =>
  api.post<PressResult>(`${one(w, id)}/vote`, { commandId: newId(), up });
export const commentArticle = (api: ApiClient, w: string, id: string, body: string, parentId: string | null) =>
  api.post<PressResult>(`${one(w, id)}/comments`, { commandId: newId(), body, parentId });
export const likeComment = (api: ApiClient, w: string, commentId: string) =>
  api.post<PressResult>(`${base(w)}/comments/${encodeURIComponent(commentId)}/like`, { commandId: newId() });

export const LANGUAGE_NAMES: Record<string, string> = {
  PT: "Português",
  TR: "Turco",
  ES: "Espanhol",
  AR: "Árabe",
  ID: "Indonésio",
  IT: "Italiano",
  AZ: "Azeri",
  EN: "Inglês",
  MS: "Malaio",
};
