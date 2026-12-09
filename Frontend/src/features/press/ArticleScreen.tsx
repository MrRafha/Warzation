import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import {
  commentArticle,
  editArticle,
  getArticle,
  LANGUAGE_NAMES,
  likeComment,
  voteArticle,
  type ArticleComment,
  type ArticleView,
  type PressResult,
} from "./pressApi";
import { Avatar } from "../profile/Avatar";
import { PlayerLink } from "../profile/PlayerLink";

type Props = { api: ApiClient; worldId: string; articleId: string; onBack: () => void };

/** Um artigo: texto, voto com o peso do nível, edição pelo autor e comentários com respostas. */
export function ArticleScreen({ api, worldId, articleId, onBack }: Props) {
  const [view, setView] = useState<ArticleView | null>(null);
  const [comment, setComment] = useState("");
  const [replyTo, setReplyTo] = useState<ArticleComment | null>(null);
  const [editing, setEditing] = useState<{ title: string; body: string } | null>(null);
  const { busy, error, run } = useCommand();

  const load = useCallback(async () => {
    const result = await run(() => getArticle(api, worldId, articleId));
    if (result) {
      setView(result);
    }
  }, [api, worldId, articleId, run]);

  useEffect(() => {
    void load();
  }, [load]);

  const apply = async (action: () => Promise<PressResult>) => {
    const result = await run(action);
    if (result) {
      setView(result.article);
    }
    return result;
  };

  if (!view) {
    return (
      <section className="tab-panel" aria-label="Artigo">
        <button type="button" className="link-button" onClick={onBack}>
          Voltar
        </button>
        <ErrorLine message={error} />
      </section>
    );
  }

  const article = view.article;
  const byId = new Map(view.comments.map((item) => [item.id, item]));

  return (
    <section className="tab-panel press press-article" aria-label="Artigo">
      <button type="button" className="link-button" onClick={onBack}>
        Voltar
      </button>
      <h2 className="press-article-title">{article.title}</h2>
      <p className="sm mut press-byline">
        <Avatar id={article.authorId} name={article.authorName ?? "?"} size="md" />
        <PlayerLink accountId={article.authorId}>{article.authorName ?? article.authorId}</PlayerLink> ·{" "}
        {LANGUAGE_NAMES[article.language] ?? article.language} ·{" "}
        {new Date(article.createdAt).toLocaleString("pt-BR")}
        {article.editedAt && " · editado"}
        {article.prize != null && ` · ganhou ${article.prize} diamantes`}
      </p>
      {editing ? (
        <div className="card" aria-label="Editar artigo">
          <div className="press-field">
            <label htmlFor="art-titulo">Título</label>
            <input
              id="art-titulo"
              value={editing.title}
              onChange={(event) => setEditing({ ...editing, title: event.target.value })}
            />
          </div>
          <div className="press-field">
            <label htmlFor="art-texto">Texto</label>
            <textarea
              id="art-texto"
              rows={8}
              value={editing.body}
              onChange={(event) => setEditing({ ...editing, body: event.target.value })}
            />
          </div>
          <button
            type="button"
            className="btn"
            disabled={busy}
            onClick={() =>
              void apply(() => editArticle(api, worldId, article.id, editing.title, editing.body)).then(
                (result) => result && setEditing(null),
              )
            }
          >
            Salvar
          </button>{" "}
          <button type="button" className="link-button" onClick={() => setEditing(null)}>
            Cancelar
          </button>
        </div>
      ) : (
        <div className="card article-body" style={{ whiteSpace: "pre-wrap" }}>
          {view.body}
        </div>
      )}
      <p className="small">
        {article.score} pontos ({article.likes} gostei, {article.dislikes} não gostei).{" "}
        {article.myVote != null && (
          <span className="muted">Você votou {article.myVote ? "gostei" : "não gostei"}.</span>
        )}
      </p>
      {view.voteProblem == null ? (
        <p>
          <button
            type="button"
            className="btn"
            disabled={busy}
            onClick={() => void apply(() => voteArticle(api, worldId, article.id, true))}
          >
            Gostei (+{view.myWeight})
          </button>{" "}
          <button
            type="button"
            className="btn"
            disabled={busy}
            onClick={() => void apply(() => voteArticle(api, worldId, article.id, false))}
          >
            Não gostei (−{view.myWeight})
          </button>{" "}
          <span className="muted small">O voto não se muda.</span>
        </p>
      ) : (
        <p className="muted small">Voto: {view.voteProblem}.</p>
      )}
      {view.mine && !editing && (
        <button
          type="button"
          className="link-button"
          onClick={() => setEditing({ title: article.title, body: view.body })}
        >
          Editar artigo
        </button>
      )}
      <ErrorLine message={error} />

      <h3>Comentários ({view.comments.length})</h3>
      <ul className="rows" aria-label="Comentários">
        {view.comments.map((item) => (
          <li key={item.id} className="small">
            <strong>
              <PlayerLink accountId={item.authorId}>{item.authorName ?? item.authorId}</PlayerLink>
            </strong>
            {item.parentId && byId.get(item.parentId) && (
              <span className="muted"> respondendo a {byId.get(item.parentId)?.authorName ?? "alguém"}</span>
            )}
            : {item.body}{" "}
            <span className="muted">
              ({item.likes} {item.likes === 1 ? "curtida" : "curtidas"})
            </span>{" "}
            {!item.liked && (
              <button
                type="button"
                className="link-button"
                disabled={busy}
                onClick={() => void apply(() => likeComment(api, worldId, item.id))}
              >
                Curtir
              </button>
            )}{" "}
            <button type="button" className="link-button" onClick={() => setReplyTo(item)}>
              Responder
            </button>
          </li>
        ))}
      </ul>
      <div className="press-field">
        <label htmlFor="art-comentario">
          {replyTo ? `Resposta a ${replyTo.authorName ?? replyTo.authorId}` : "Comentário"}
        </label>
        <textarea
          id="art-comentario"
          rows={3}
          maxLength={500}
          value={comment}
          onChange={(event) => setComment(event.target.value)}
        />
        <button
          type="button"
          className="btn"
          disabled={busy || comment.trim() === ""}
          onClick={() =>
            void apply(() => commentArticle(api, worldId, article.id, comment.trim(), replyTo?.id ?? null)).then(
              (result) => {
                if (result) {
                  setComment("");
                  setReplyTo(null);
                }
              },
            )
          }
        >
          Comentar
        </button>
        {replyTo && (
          <button type="button" className="link-button" onClick={() => setReplyTo(null)}>
            Não responder
          </button>
        )}
      </div>
    </section>
  );
}
