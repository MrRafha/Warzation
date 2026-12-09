import { useEffect, useState } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ago } from "../../home/HomeSections";
import { getFeed, type ArticleSummary } from "../../press/pressApi";
import { Avatar } from "../../profile/Avatar";
import { PlayerLink } from "../../profile/PlayerLink";

/**
 * Artigos publicados em nome do partido (imprensa do partido, escrita pelo
 * porta-voz que o líder escolhe). Aparece na página do próprio partido e na
 * de qualquer outro.
 */
export function SpokesArticles({
  api,
  worldId,
  partyId,
  spokesName,
}: {
  api: ApiClient;
  worldId: string;
  partyId: string;
  /** Nome do porta-voz atual, se houver. */
  spokesName?: string | null;
}) {
  const [articles, setArticles] = useState<ArticleSummary[] | null>(null);
  useEffect(() => {
    let alive = true;
    getFeed(api, worldId, "RECENTES", "").then(
      (feed) => alive && setArticles(Array.isArray(feed?.articles) ? feed.articles.filter((a) => a.partyId === partyId) : []),
      () => alive && setArticles([]),
    );
    return () => {
      alive = false;
    };
  }, [api, worldId, partyId]);

  return (
    <section className="pol-section spokes" aria-labelledby={`spokes-${partyId}`}>
      <div className="pol-section-head">
        <h3 id={`spokes-${partyId}`}>Artigos do porta-voz</h3>
        <span className="pol-help">{spokesName ? `Porta-voz: ${spokesName}` : "Sem porta-voz escolhido"}</span>
      </div>
      {articles == null ? (
        <p className="pol-help">Carregando...</p>
      ) : articles.length === 0 ? (
        <p className="pol-help">O partido ainda não publicou artigos.</p>
      ) : (
        <ul className="spokes-list" aria-label="Artigos do partido">
          {articles.slice(0, 5).map((article) => (
            <li key={article.id}>
              <Avatar id={article.authorId} name={article.authorName ?? "?"} size="md" />
              <div>
                <p className="spokes-title">{article.title}</p>
                <p className="pol-help">
                  <PlayerLink accountId={article.authorId}>{article.authorName ?? article.authorId}</PlayerLink> ·{" "}
                  {ago(article.createdAt)} · <span className="fig">{article.score}</span> votos
                </p>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
