import type { ApiClient } from "../../lib/apiClient";

export type NewsKind = "GUERRA" | "FIM_DE_GUERRA" | "INDEPENDENCIA" | "TERRITORIO" | "ELEICAO" | "GOVERNO" | "PARTIDO";

export type NewsItem = { seq: number; kind: NewsKind; at: string; text: string };

export type HomeView = {
  rank: { countryId: string; countryName: string; position: number; of: number };
  stats: {
    wars: number;
    provinces: number;
    countries: number;
    parties: number;
    players: number;
    factories: number;
    activeToday: number;
  };
  news: NewsItem[];
};

export const getHome = (api: ApiClient, w: string) => api.get<HomeView>(`/api/v1/worlds/${w}/home`);
export const getNews = (api: ApiClient, w: string, limit: number) =>
  api.get<NewsItem[]>(`/api/v1/worlds/${w}/news?limit=${limit}`);
