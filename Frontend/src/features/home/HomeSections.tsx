import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { number } from "../economy/format";
import { getHome, getNews, type HomeView, type NewsItem, type NewsKind } from "./homeApi";

const NEWS_LABEL: Record<NewsKind, string> = {
  GUERRA: "Guerra",
  FIM_DE_GUERRA: "Fim de guerra",
  INDEPENDENCIA: "Independência",
  TERRITORIO: "Território",
  ELEICAO: "Eleição",
  GOVERNO: "Governo",
  PARTIDO: "Partido",
};

/** "agora", "há 5 min", "há 3 h", "há 2 dias". */
export function ago(iso: string, now = Date.now()): string {
  const minutes = Math.floor((now - new Date(iso).getTime()) / 60_000);
  if (minutes < 1) {
    return "agora";
  }
  if (minutes < 60) {
    return `há ${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return `há ${hours} h`;
  }
  const days = Math.floor(hours / 24);
  return days === 1 ? "há 1 dia" : `há ${days} dias`;
}

/** Carrega os dados do Início uma vez por abertura da tela. */
export function useHome(api: ApiClient, worldId: string): HomeView | null {
  const [home, setHome] = useState<HomeView | null>(null);
  useEffect(() => {
    getHome(api, worldId).then(
      (view) => setHome(view && view.rank && view.stats && Array.isArray(view.news) ? view : null),
      () => setHome(null),
    );
  }, [api, worldId]);
  return home;
}

/** Posição no país (Docs/06, T1): "Nº 2 entre 14 jogadores do Ceará". */
export function CountryRank({ home, onCountry }: { home: HomeView; onCountry: () => void }) {
  const { rank } = home;
  return (
    <section className="card home-rank" aria-label="Posição no país">
      <p>
        <strong>Nº {number.format(rank.position)}</strong> entre {number.format(rank.of)}{" "}
        {rank.of === 1 ? "jogador" : "jogadores"} de{" "}
        <button type="button" className="link-button" onClick={onCountry}>
          {rank.countryName}
        </button>
      </p>
      <p className="muted small">Pelo XP total.</p>
    </section>
  );
}

/** Situação mundial: os números do mundo numa faixa que rola para o lado. */
export function WorldStats({ home }: { home: HomeView }) {
  const { stats } = home;
  const items: Array<[string, number]> = [
    ["Guerras", stats.wars],
    ["Províncias", stats.provinces],
    ["Países", stats.countries],
    ["Partidos", stats.parties],
    ["Jogadores", stats.players],
    ["Fábricas", stats.factories],
    ["Ativos hoje", stats.activeToday],
  ];
  return (
    <section className="home-stats" aria-labelledby="home-stats-title">
      <h3 id="home-stats-title">Situação mundial</h3>
      <ul aria-label="Números do mundo">
        {items.map(([label, value]) => (
          <li key={label}>
            <strong>{number.format(value)}</strong>
            <span>{label}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

/** Últimas notícias mundiais, com "Mais notícias". */
export function WorldNews({ api, worldId, home }: { api: ApiClient; worldId: string; home: HomeView }) {
  const [news, setNews] = useState<NewsItem[]>(home.news);
  const [more, setMore] = useState(home.news.length >= 10);
  const [busy, setBusy] = useState(false);

  async function loadMore() {
    setBusy(true);
    try {
      const found = await getNews(api, worldId, 50);
      if (Array.isArray(found)) {
        setNews(found);
      }
      setMore(false);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card home-news" aria-labelledby="home-news-title">
      <h3 id="home-news-title">Últimas notícias mundiais</h3>
      {news.length === 0 ? (
        <p className="muted">Nada aconteceu no mundo ainda.</p>
      ) : (
        <ul aria-label="Notícias mundiais">
          {news.map((item) => (
            <li key={item.seq}>
              <span className={`home-news-kind home-news-${item.kind.toLowerCase()}`}>{NEWS_LABEL[item.kind]}</span>
              <span className="muted small">{ago(item.at)}</span>
              <p>{item.text}</p>
            </li>
          ))}
        </ul>
      )}
      {more && (
        <button type="button" className="link-button" disabled={busy} onClick={() => void loadMore()}>
          Mais notícias
        </button>
      )}
    </section>
  );
}
