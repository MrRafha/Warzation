import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { ArticleScreen } from "./ArticleScreen";
import { NewspaperScreen } from "./NewspaperScreen";
import { PartyPressCard } from "./PartyPressCard";
import { NewspapersSection } from "./NewspapersSection";
import { getFeed, LANGUAGE_NAMES, publishArticle, type ArticleSort, type FeedView } from "./pressApi";
import { PlayerLink } from "../profile/PlayerLink";
import { Avatar } from "../profile/Avatar";
import { ago } from "../home/HomeSections";
import "../../styles/press.css";

type Props = { api: ApiClient; worldId: string; myId?: string };

/**
 * Imprensa (Docs/01, seção 10): lista de artigos, escrever um artigo e abrir
 * um para votar e comentar. O melhor de cada idioma no dia ganha diamantes.
 */
export function PressTab({ api, worldId, myId = "" }: Props) {
  const [mode, setMode] = useState<"artigos" | "jornais">("artigos");
  const [paper, setPaper] = useState<string | null>(null);
  const [sort, setSort] = useState<ArticleSort>("RECENTES");
  const [language, setLanguage] = useState("");
  const [feed, setFeed] = useState<FeedView | null>(null);
  const [open, setOpen] = useState<string | null>(null);
  const [writing, setWriting] = useState(false);
  const [source, setSource] = useState<"todos" | "jornais" | "avulsos" | "partidos">("todos");
  const [draft, setDraft] = useState({ language: "PT", title: "", body: "" });
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(async () => {
    const view = await run(() => getFeed(api, worldId, sort, language));
    if (view) {
      setFeed(view);
    }
  }, [api, worldId, sort, language, run]);

  useEffect(() => {
    void load();
  }, [load]);

  if (open) {
    return (
      <ArticleScreen
        api={api}
        worldId={worldId}
        articleId={open}
        onBack={() => {
          setOpen(null);
          void load();
        }}
      />
    );
  }

  const modes = (
    <nav className="press-modes" aria-label="Seções da imprensa">
      {(["artigos", "jornais"] as const).map((item) => (
        <button
          key={item}
          type="button"
          aria-current={mode === item ? "page" : undefined}
          onClick={() => {
            setMode(item);
            setPaper(null);
          }}
        >
          {item === "artigos" ? "Artigos" : "Jornais"}
        </button>
      ))}
    </nav>
  );

  if (mode === "jornais") {
    return (
      <section className="tab-panel press" aria-label="Imprensa">
        <h2 className="screen-title">Imprensa</h2>
        {modes}
        {paper ? (
          <NewspaperScreen
            api={api}
            worldId={worldId}
            newspaperId={paper}
            myId={myId}
            onBack={() => setPaper(null)}
            onOpenArticle={setOpen}
          />
        ) : (
          <NewspapersSection api={api} worldId={worldId} onOpen={setPaper} />
        )}
      </section>
    );
  }

  const wait = feed?.nextArticleAt ? secondsUntil(feed.nextArticleAt, now) : null;
  const publish = async () => {
    const result = await run(() => publishArticle(api, worldId, draft.language, draft.title, draft.body));
    if (result) {
      setDraft({ language: draft.language, title: "", body: "" });
      setWriting(false);
      setOpen(result.article.article.id);
    }
  };

  const articles = (feed?.articles ?? []).filter((article) =>
    source === "todos"
      ? true
      : source === "jornais"
        ? article.newspaperId != null
        : source === "partidos"
          ? article.partyId != null
          : article.newspaperId == null && article.partyId == null,
  );

  return (
    <section className="tab-panel press" aria-label="Imprensa">
      <h2 className="screen-title">Imprensa</h2>
      {modes}
      <PartyPressCard api={api} worldId={worldId} onPublished={setOpen} />
      {feed && (
        <p className="sm mut">
          Seu voto vale {feed.myWeight} {feed.myWeight === 1 ? "ponto" : "pontos"} e sua reputação é{" "}
          {number.format(feed.reputation)}. Todo dia, o artigo mais votado de cada idioma do prêmio (
          {feed.prizeLanguages.map((code) => LANGUAGE_NAMES[code] ?? code).join(", ")}) ganha 250 diamantes; o primeiro
          de todos, 500.
        </p>
      )}
      <div className="press-filters" role="group" aria-label="Origem">
        {(
          [
            ["todos", "Todos"],
            ["jornais", "Jornais"],
            ["avulsos", "Avulsos"],
            ["partidos", "Partidos"],
          ] as const
        ).map(([id, label]) => (
          <button key={id} type="button" aria-pressed={source === id} onClick={() => setSource(id)}>
            {label}
          </button>
        ))}
      </div>
      <div className="press-tools">
        <label htmlFor="press-ordem">Ordem</label>
        <select id="press-ordem" value={sort} onChange={(event) => setSort(event.target.value as ArticleSort)}>
          <option value="RECENTES">Recentes</option>
          <option value="EM_ALTA">Em alta (últimas 48 horas)</option>
        </select>
        <label htmlFor="press-idioma">Idioma</label>
        <select id="press-idioma" value={language} onChange={(event) => setLanguage(event.target.value)}>
          <option value="">Todos</option>
          {(feed?.languages ?? []).map((code) => (
            <option key={code} value={code}>
              {LANGUAGE_NAMES[code] ?? code}
            </option>
          ))}
        </select>
        <button type="button" className={writing ? "btn2" : "btn"} onClick={() => setWriting(!writing)}>
          {writing ? "Fechar" : "Escrever artigo"}
        </button>
      </div>
      <ErrorLine message={error} />

      {writing && feed && (
        <div className="card press-write" aria-label="Novo artigo">
          <p className="sm mut">Artigo avulso: sai com o seu nome, fora de jornal e de partido.</p>
          {!feed.prizeLanguages.includes(draft.language) && (
            <p className="muted small">Este idioma não concorre ao prêmio diário.</p>
          )}
          {wait != null && wait > 0 && <p className="muted small">Próximo artigo em {formatDuration(wait)}.</p>}
          <div className="press-field">
            <label htmlFor="press-novo-idioma">Idioma do artigo</label>
            <select
              id="press-novo-idioma"
              value={draft.language}
              onChange={(event) => setDraft({ ...draft, language: event.target.value })}
            >
              {feed.languages.map((code) => (
                <option key={code} value={code}>
                  {LANGUAGE_NAMES[code] ?? code}
                </option>
              ))}
            </select>
          </div>
          <div className="press-field">
            <label htmlFor="press-titulo">Título</label>
            <input
              id="press-titulo"
              maxLength={feed.titleMax}
              value={draft.title}
              onChange={(event) => setDraft({ ...draft, title: event.target.value })}
            />
          </div>
          <div className="press-field">
            <label htmlFor="press-texto">Texto</label>
            <textarea
              id="press-texto"
              rows={8}
              maxLength={feed.bodyMax}
              value={draft.body}
              onChange={(event) => setDraft({ ...draft, body: event.target.value })}
            />
          </div>
          <p className="muted small">
            Título de {feed.titleMin} a {feed.titleMax} caracteres; texto de {feed.bodyMin} a{" "}
            {number.format(feed.bodyMax)} ({number.format(draft.body.length)} agora). Para o prêmio, 100 ou mais.
          </p>
          <button
            type="button"
            className="btn"
            disabled={
              busy ||
              (wait != null && wait > 0) ||
              draft.title.trim().length < feed.titleMin ||
              draft.body.trim().length < feed.bodyMin
            }
            onClick={() => void publish()}
          >
            Publicar
          </button>
        </div>
      )}

      {feed && articles.length === 0 ? (
        <p className="card press-empty mut">Nenhum artigo aqui ainda.</p>
      ) : (
        <ul className="press-feed" aria-label="Artigos">
          {articles.map((article) => {
            const where = article.newspaperName ?? article.partyName;
            return (
              <li key={article.id} className="card press-item">
                <div className="press-item-head">
                  <Avatar id={article.authorId} name={article.authorName ?? "?"} size="sm" />
                  <span className="sm">
                    <PlayerLink accountId={article.authorId}>{article.authorName ?? article.authorId}</PlayerLink>
                  </span>
                  <span className="sm mut press-when">{ago(article.createdAt)}</span>
                </div>
                <p className="press-title-row">
                  {!where && <span className="lbl brand">Avulso</span>}
                  <button type="button" className="press-title" onClick={() => setOpen(article.id)}>
                    {article.title}
                  </button>
                </p>
                {article.preview && <p className="sm mut press-preview">{article.preview}</p>}
                <p className="sm mut press-meta">
                  <span>{where ?? "Artigo avulso"}</span>
                  <span>{LANGUAGE_NAMES[article.language] ?? article.language}</span>
                  <span>
                    ▲ <span className="fig">{article.score}</span> pontos
                  </span>
                  <span>
                    <span className="fig">{article.comments}</span> comentários
                  </span>
                  {article.prize != null && <span className="brand">ganhou {article.prize} diamantes</span>}
                </p>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
