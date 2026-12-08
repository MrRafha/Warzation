import { useCallback, useEffect, useId, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import type { WorldView } from "../world/types";
import {
  deleteArticle,
  listArticles,
  listBans,
  listChat,
  removeChat,
  unbanAccount,
  type AdminCall,
  type ArticleLine,
  type Ban,
  type ChatLine,
} from "./adminApi";
import { isLive, messageOf, when } from "./adminFormat";

type Props = { api: ApiClient; call: AdminCall; worlds: WorldView[] };

/**
 * Moderação (Docs/06, seção 8.2): mensagens do chat dos países e das guerras (as
 * denunciadas primeiro), artigos recentes e contas banidas. Expulsar e
 * banir ficam na lista de jogadores, na aba Mundos e jogadores.
 */
export function ModerationView({ api, call, worlds }: Props) {
  const id = useId();
  const [worldId, setWorldId] = useState(() => (worlds.find(isLive) ?? worlds[0])?.id ?? "");
  const [chat, setChat] = useState<ChatLine[] | null>(null);
  const [articles, setArticles] = useState<ArticleLine[] | null>(null);
  const [bans, setBans] = useState<Ban[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  /** Id da mensagem ou do artigo esperando confirmação. */
  const [confirming, setConfirming] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [lines, texts, banned] = await Promise.all([
        worldId ? call((token) => listChat(api, token, worldId)) : Promise.resolve([]),
        worldId ? call((token) => listArticles(api, token, worldId)) : Promise.resolve([]),
        call((token) => listBans(api, token)),
      ]);
      setChat(lines);
      setArticles(texts);
      setBans(banned);
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    }
  }, [api, call, worldId]);

  useEffect(() => {
    setChat(null);
    setArticles(null);
    void load();
  }, [load]);

  async function act(run: () => Promise<void>) {
    setBusy(true);
    try {
      await run();
      setConfirming(null);
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  const confirmButtons = (key: string, label: string, run: () => Promise<void>) =>
    confirming === key ? (
      <span className="admin-row-actions">
        <button type="button" className="pol-button danger" disabled={busy} onClick={() => void act(run)}>
          Confirmar
        </button>
        <button type="button" className="pol-button ghost" onClick={() => setConfirming(null)}>
          Cancelar
        </button>
      </span>
    ) : (
      <button type="button" className="pol-button ghost" aria-label={label} onClick={() => setConfirming(key)}>
        Apagar
      </button>
    );

  return (
    <div className="pol-section">
      {worlds.length > 0 && (
        <div className="pol-field admin-world-pick">
          <label htmlFor={`${id}-mundo`}>Mundo</label>
          <select id={`${id}-mundo`} value={worldId} onChange={(event) => setWorldId(event.target.value)}>
            {worlds.map((world) => (
              <option key={world.id} value={world.id}>
                {world.name}
              </option>
            ))}
          </select>
        </div>
      )}
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-metrics">
        <section className="pol-section" aria-labelledby={`${id}-chat`}>
          <h3 id={`${id}-chat`}>Chat dos países e das guerras</h3>
          <p className="pol-help">
            As últimas 100 mensagens de cada um; as denunciadas primeiro. Apagar some para todos.
          </p>
          {!chat ? (
            <p className="pol-muted">Carregando…</p>
          ) : chat.length === 0 ? (
            <p className="pol-muted">Nenhuma mensagem.</p>
          ) : (
            <ul className="pol-list" aria-labelledby={`${id}-chat`}>
              {chat.map((line) => (
                <li key={line.id} className="admin-mod-item">
                  <div>
                    <p>
                      <strong>{line.authorName}</strong>{" "}
                      <span className="pol-muted">
                        · {line.warId ? "chat da guerra" : `chat ${line.countryId}`} · {when(line.postedAt)}
                      </span>
                      {line.reports > 0 && (
                        <span className="pol-chip admin-reports">
                          {line.reports} {line.reports === 1 ? "denúncia" : "denúncias"}
                        </span>
                      )}
                    </p>
                    <p>{line.body}</p>
                  </div>
                  {confirmButtons(`chat:${line.id}`, `Apagar mensagem de ${line.authorName}`, async () => {
                    setChat(await call((token) => removeChat(api, token, worldId, line.id)));
                  })}
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="pol-section" aria-labelledby={`${id}-artigos`}>
          <h3 id={`${id}-artigos`}>Artigos</h3>
          <p className="pol-help">Os últimos 100. Apagar leva junto votos e comentários e não tem volta.</p>
          {!articles ? (
            <p className="pol-muted">Carregando…</p>
          ) : articles.length === 0 ? (
            <p className="pol-muted">Nenhum artigo.</p>
          ) : (
            <ul className="pol-list" aria-labelledby={`${id}-artigos`}>
              {articles.map((article) => (
                <li key={article.id} className="admin-mod-item">
                  <div>
                    <p>
                      <strong>{article.title}</strong>{" "}
                      <span className="pol-muted">
                        · {article.authorName} · {article.language}
                        {article.inNewspaper ? " · jornal" : ""} · {when(article.createdAt)}
                      </span>
                    </p>
                    <p className="pol-muted">{article.excerpt}</p>
                  </div>
                  {confirmButtons(`artigo:${article.id}`, `Apagar artigo ${article.title}`, async () => {
                    setArticles(await call((token) => deleteArticle(api, token, worldId, article.id)));
                  })}
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      <section className="pol-section" aria-labelledby={`${id}-bans`}>
        <h3 id={`${id}-bans`}>Contas banidas</h3>
        {!bans ? null : bans.length === 0 ? (
          <p className="pol-muted">Nenhuma conta banida.</p>
        ) : (
          <ul className="pol-list" aria-labelledby={`${id}-bans`}>
            {bans.map((ban) => (
              <li key={ban.accountId} className="admin-mod-item">
                <p>
                  <strong>{ban.name}</strong>{" "}
                  <span className="pol-muted">
                    · desde {when(ban.bannedAt)}
                    {ban.reason ? ` · ${ban.reason}` : ""}
                  </span>
                </p>
                <button
                  type="button"
                  className="pol-button ghost"
                  disabled={busy}
                  aria-label={`Liberar ${ban.name}`}
                  onClick={() =>
                    void act(async () => {
                      setBans(await call((token) => unbanAccount(api, token, ban.accountId)));
                    })
                  }
                >
                  Liberar
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
