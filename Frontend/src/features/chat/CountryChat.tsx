import { useCallback, useEffect, useId, useRef, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { secondsUntil, useNow } from "../../lib/time";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PoliticsRules } from "../politics/types";
import { shortTime } from "../politics/ui";
import type { PlayerView } from "../world/types";
import { announce, getChat, postChat, removeChat, reportChat } from "./chatApi";
import type { ChatResult, ChatView } from "./types";
import "../../styles/politics.css";
import "../../styles/chat.css";
import { PlayerLink } from "../profile/PlayerLink";
import { Avatar } from "../profile/Avatar";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  /** Muda a cada aviso COUNTRY_CHAT do tempo real: busca o chat de novo. */
  signal?: number;
};

/**
 * Chat do país e anúncio fixo no painel Início (Docs/01, seção 12). Só
 * cidadãos leem e escrevem; o governo apaga mensagens e escreve o anúncio.
 */
export function CountryChat({ api, worldId, me, rules, signal = 0 }: Props) {
  const countryId = me.citizenship.id;
  const ids = useId();
  const [chat, setChat] = useState<ChatView | null>(null);
  const [forbidden, setForbidden] = useState(false);
  const [draft, setDraft] = useState("");
  const [notice, setNotice] = useState<string | null>(null);
  const { busy, error, run } = useCommand();
  const now = useNow();
  const listRef = useRef<HTMLOListElement>(null);
  const lastId = chat?.messages[chat.messages.length - 1]?.id;

  // Mensagem nova aparece embaixo: a lista desce até a última.
  useEffect(() => {
    const list = listRef.current;
    if (list) {
      list.scrollTop = list.scrollHeight;
    }
  }, [lastId]);

  const load = useCallback(() => {
    getChat(api, worldId, countryId).then(
      (view) => {
        // Resposta sem lista de mensagens: não mostra o chat em vez de quebrar a tela.
        setChat(Array.isArray(view?.messages) ? view : null);
        setForbidden(false);
      },
      (caught) => setForbidden(caught instanceof ApiError && caught.status === 403),
    );
  }, [api, worldId, countryId]);

  useEffect(() => {
    load();
  }, [load, signal]);

  useEffect(() => {
    setNotice(chat?.announcement?.text ?? "");
  }, [chat?.announcement?.text]);

  if (forbidden) {
    return null;
  }
  if (!chat) {
    return null;
  }

  async function apply(action: () => Promise<ChatResult>) {
    const result = await run(action);
    if (result) {
      setChat(result.chat);
    }
    return result;
  }

  const max = rules?.chatMessageMax ?? null;
  const wait = secondsUntil(chat.nextPostAt, now) ?? 0;
  const text = draft.trim();
  let blocked: string | null = null;
  if (!text) {
    blocked = "Escreva a mensagem.";
  } else if (max != null && text.length > max) {
    blocked = `A mensagem tem até ${max} caracteres.`;
  } else if (wait > 0) {
    blocked = `Espere ${wait} s para a próxima mensagem.`;
  }
  const announceMax = rules?.announcementMax ?? null;
  const noticeText = (notice ?? "").trim();
  const noticeChanged = noticeText !== (chat.announcement?.text ?? "");
  let noticeBlocked: string | null = null;
  if (!noticeChanged) {
    noticeBlocked = "O anúncio já está assim.";
  } else if (announceMax != null && noticeText.length > announceMax) {
    noticeBlocked = `O anúncio tem até ${announceMax} caracteres.`;
  }

  return (
    <section className="pol chat" aria-labelledby={`${ids}-titulo`}>
      <h3 id={`${ids}-titulo`}>Chat de {me.citizenship.name}</h3>

      {chat.announcement ? (
        <div className="pol-well accent chat-announcement">
          <h4>Anúncio do governo</h4>
          <p className="chat-body">{chat.announcement.text}</p>
          <p className="pol-help">
            {chat.announcement.author.name}, {shortTime(chat.announcement.at)}
          </p>
        </div>
      ) : null}

      {chat.moderator ? (
        <div className="pol-field">
          <label htmlFor={`${ids}-anuncio`}>Anúncio do país</label>
          <textarea
            id={`${ids}-anuncio`}
            value={notice ?? ""}
            onChange={(event) => setNotice(event.target.value)}
            aria-describedby={`${ids}-anuncio-ajuda`}
          />
          <span id={`${ids}-anuncio-ajuda`} className="pol-help">
            Fica fixo no alto do chat para todos os cidadãos. Deixe vazio para tirar.
            {announceMax != null ? ` ${noticeText.length} de ${announceMax} caracteres.` : ""}
          </span>
          <div className="pol-actions">
            <button
              type="button"
              className="pol-button accent"
              disabled={busy || noticeBlocked != null}
              onClick={() => void apply(() => announce(api, worldId, countryId, noticeText))}
            >
              {noticeText ? "Salvar anúncio" : "Tirar anúncio"}
            </button>
            {noticeBlocked && <span className="pol-help">{noticeBlocked}</span>}
          </div>
        </div>
      ) : null}

      {chat.messages.length === 0 ? (
        <p className="pol-muted">Ninguém escreveu ainda. Comece a conversa.</p>
      ) : (
        <ol ref={listRef} className="pol-list chat-list" aria-label="Mensagens">
          {chat.messages.map((message) => {
            const mine = message.author.accountId === me.accountId;
            return (
              <li key={message.id} className="chat-msg">
                <Avatar id={message.author.accountId} name={message.author.name} size="md" />
                <div className="pol-grow">
                  <p className="chat-meta">
                    <strong>
                      {mine ? (
                        `${message.author.name} (você)`
                      ) : (
                        <PlayerLink accountId={message.author.accountId}>{message.author.name}</PlayerLink>
                      )}
                    </strong>{" "}
                    <span className="pol-muted pol-small">{shortTime(message.postedAt)}</span>
                    {message.reports ? (
                      <span className="pol-chip warn">
                        {message.reports} {message.reports === 1 ? "denúncia" : "denúncias"}
                      </span>
                    ) : null}
                  </p>
                  <p className="chat-body">{message.body}</p>
                </div>
                {!mine && (
                  <button
                    type="button"
                    className="pol-button ghost"
                    disabled={busy || message.reportedByMe}
                    onClick={() => void apply(() => reportChat(api, worldId, countryId, message.id))}
                  >
                    {message.reportedByMe ? "Denunciada" : "Denunciar"}
                  </button>
                )}
                {chat.moderator && (
                  <button
                    type="button"
                    className="pol-button ghost"
                    disabled={busy}
                    onClick={() => void apply(() => removeChat(api, worldId, countryId, message.id))}
                  >
                    Apagar
                  </button>
                )}
              </li>
            );
          })}
        </ol>
      )}

      <form
        className="chat-composer"
        onSubmit={(event) => {
          event.preventDefault();
          if (blocked) {
            return;
          }
          void apply(() => postChat(api, worldId, countryId, text)).then((result) => result && setDraft(""));
        }}
      >
        <label htmlFor={`${ids}-mensagem`} className="chat-composer-label">
          Mensagem
        </label>
        <div className="chat-composer-row">
          <textarea
            id={`${ids}-mensagem`}
            rows={2}
            value={draft}
            placeholder={`Escreva para ${me.citizenship.name}`}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={(event) => {
              // Enter envia; Shift+Enter quebra a linha.
              if (event.key === "Enter" && !event.shiftKey) {
                event.preventDefault();
                event.currentTarget.form?.requestSubmit();
              }
            }}
          />
          <button type="submit" className="btn" disabled={busy || blocked != null}>
            Enviar
          </button>
        </div>
        {blocked && text && <span className="pol-help chat-blocked">{blocked}</span>}
        <span className="pol-help">
          Só cidadãos de {me.citizenship.name} veem este chat.
          {max != null ? ` ${text.length}/${max}` : ""}
        </span>
        <ErrorLine message={error} />
      </form>
    </section>
  );
}
