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
  newspaperId: string | null;
  newspaperName: string | null;
  partyId: string | null;
  partyName: string | null;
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
  prizeLanguages: string[];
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

/** Nome de cada idioma na própria língua, como no seletor do jogo. */
export const LANGUAGE_NAMES: Record<string, string> = {
  TR: "Türkçe",
  EN: "English",
  AZ: "Azərbaycan",
  ES: "Español",
  AR: "العربية",
  ID: "Bahasa Indonesia",
  RU: "Русский",
  PT: "Português (BR)",
  FR: "Français",
  IT: "Italiano",
  DE: "Deutsch",
  KO: "한국어",
  HI: "हिन्दी",
  JA: "日本語",
  MS: "Bahasa Melayu",
  RO: "Română",
  PL: "Polski",
};

// ------------------------------------------------------------------ jornais

export type NewspaperRole = "DONO" | "EDITOR_CHEFE" | "EDITOR" | "COLUNISTA" | "REPORTER";

export const ROLE_NAMES: Record<NewspaperRole, string> = {
  DONO: "Dono",
  EDITOR_CHEFE: "Editor-chefe",
  EDITOR: "Editor",
  COLUNISTA: "Colunista",
  REPORTER: "Repórter",
};

export type NewspaperCard = {
  id: string;
  name: string;
  slogan: string | null;
  language: string;
  provinceId: string;
  provinceName: string;
  ownerId: string;
  ownerName: string | null;
  subscribers: number;
  articles: number;
};

export type NewspaperInvite = {
  newspaperId: string;
  newspaperName: string;
  accountId: string;
  name: string | null;
  role: NewspaperRole;
  expiresAt: string;
};

export type NewspaperList = {
  newspapers: NewspaperCard[];
  mine: { newspaperId: string; newspaperName: string; role: NewspaperRole } | null;
  invites: NewspaperInvite[];
  createProblem: string | null;
  cost: number;
  minLevel: number;
  nameMin: number;
  nameMax: number;
  sloganMax: number;
  languages: string[];
};

export type NewspaperView = {
  newspaper: NewspaperCard;
  treasury: number;
  staff: { accountId: string; name: string | null; role: NewspaperRole; joinedAt: string; postedToday: boolean }[];
  invites: NewspaperInvite[];
  openSlots: Partial<Record<NewspaperRole, number>>;
  myRole: NewspaperRole | null;
  subscribed: boolean;
  subscribeProblem: string | null;
  publishProblem: string | null;
  headline: ArticleSummary | null;
  articles: ArticleSummary[];
  open: boolean;
  ads: NewspaperAd[];
  adPrice: number;
  adHours: number[];
  adsPaused: boolean;
  adProblem: string | null;
  adLinks: { type: AdLink; id: string; name: string | null }[];
  salaries: Partial<Record<NewspaperRole, number>>;
  moveCost: number;
  moveProblem: string | null;
  closeProblem: string | null;
  countryName: string | null;
  sealed: boolean;
  official: boolean;
  officialInvited: boolean;
  canInviteOfficial: boolean;
};

export type AdLink = "PERFIL" | "PARTIDO" | "JORNAL" | "FABRICA";

export const AD_LINK_NAMES: Record<AdLink, string> = {
  PERFIL: "Perfil",
  PARTIDO: "Partido",
  JORNAL: "Jornal",
  FABRICA: "Fábrica",
};

export type NewspaperAd = {
  id: string;
  buyerId: string;
  buyerName: string | null;
  text: string;
  linkType: AdLink;
  linkId: string;
  linkName: string | null;
  endsAt: string;
};

export type NewspaperResult = { status: "APPLIED" | "DUPLICATE"; newspaper: NewspaperView };

const papers = (w: string) => `${base(w)}/newspapers`;
const paper = (w: string, id: string) => `${papers(w)}/${encodeURIComponent(id)}`;

export const listNewspapers = (api: ApiClient, w: string) => api.get<NewspaperList>(papers(w));
export const getNewspaper = (api: ApiClient, w: string, id: string) => api.get<NewspaperView>(paper(w, id));
export const createNewspaper = (api: ApiClient, w: string, name: string, slogan: string, language: string) =>
  api.post<NewspaperResult>(papers(w), { commandId: newId(), name, slogan, language });
export const inviteToNewspaper = (api: ApiClient, w: string, id: string, accountId: string, role: NewspaperRole) =>
  api.post<NewspaperResult>(`${paper(w, id)}/invites`, { commandId: newId(), accountId, role });
export const answerInvite = (api: ApiClient, w: string, id: string, accept: boolean) =>
  api.post<NewspaperResult>(`${paper(w, id)}/invites/answer`, { commandId: newId(), accept });
export const removeFromStaff = (api: ApiClient, w: string, id: string, accountId: string) =>
  api.post<NewspaperResult>(`${paper(w, id)}/staff/${encodeURIComponent(accountId)}/remove`, { commandId: newId() });
export const publishInNewspaper = (
  api: ApiClient,
  w: string,
  id: string,
  language: string,
  title: string,
  body: string,
) => api.post<PressResult>(`${paper(w, id)}/articles`, { commandId: newId(), language, title, body });
export const setHeadline = (api: ApiClient, w: string, id: string, articleId: string | null) =>
  api.post<NewspaperResult>(`${paper(w, id)}/headline`, { commandId: newId(), articleId });
export const withdrawArticle = (api: ApiClient, w: string, id: string, articleId: string) =>
  api.post<NewspaperResult>(`${paper(w, id)}/articles/${encodeURIComponent(articleId)}/withdraw`, {
    commandId: newId(),
  });
export const subscribeNewspaper = (api: ApiClient, w: string, id: string, subscribe: boolean) =>
  api.post<NewspaperResult>(`${paper(w, id)}/subscribe`, { commandId: newId(), subscribe });
export const closeNewspaper = (api: ApiClient, w: string, id: string) =>
  api.post<NewspaperResult>(`${paper(w, id)}/close`, { commandId: newId() });
export const advertise = (
  api: ApiClient,
  w: string,
  id: string,
  text: string,
  linkType: AdLink,
  linkId: string,
  hours: number,
) => api.post<NewspaperResult>(`${paper(w, id)}/ads`, { commandId: newId(), text, linkType, linkId, hours });
export const setAdPolicy = (api: ApiClient, w: string, id: string, price: number, paused: boolean) =>
  api.post<NewspaperResult>(`${paper(w, id)}/ad-policy`, { commandId: newId(), price, paused });
export const setSalaries = (api: ApiClient, w: string, id: string, salaries: Partial<Record<NewspaperRole, number>>) =>
  api.post<NewspaperResult>(`${paper(w, id)}/salaries`, { commandId: newId(), salaries });
export const withdrawTreasury = (api: ApiClient, w: string, id: string, amount: number) =>
  api.post<NewspaperResult>(`${paper(w, id)}/withdraw`, { commandId: newId(), amount });
export const moveNewspaper = (api: ApiClient, w: string, id: string) =>
  api.post<NewspaperResult>(`${paper(w, id)}/move`, { commandId: newId() });
export const inviteOfficial = (api: ApiClient, w: string, id: string) =>
  api.post<NewspaperResult>(`${paper(w, id)}/official`, { commandId: newId() });
export const answerOfficial = (api: ApiClient, w: string, id: string, accept: boolean) =>
  api.post<NewspaperResult>(`${paper(w, id)}/official/answer`, { commandId: newId(), accept });

// ---------------------------------------------------------- imprensa do partido

/** Situação do porta-voz; para quem não é porta-voz, o partido vem nulo. */
export type PartyPressStatus = {
  partyId: string | null;
  partyName: string | null;
  quota: number;
  used: number;
  problem: string | null;
};

export const getPartyPress = (api: ApiClient, w: string) => api.get<PartyPressStatus>(`${base(w)}/party-press`);
export const publishForParty = (api: ApiClient, w: string, language: string, title: string, body: string) =>
  api.post<PressResult>(`${base(w)}/party-press`, { commandId: newId(), language, title, body });
