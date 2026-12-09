import { Avatar } from "../profile/Avatar";
import { useCallback, useEffect, useId, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { secondsUntil, useNow } from "../../lib/time";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { ErrorState } from "../states/States";
import type { PoliticsRules } from "../politics/types";
import { shortTime } from "../politics/ui";
import type { PlayerView } from "../world/types";
import { getInbox, readMessages, sendMessage, sendStateMessage } from "./chatApi";
import type { InboxResult, InboxView } from "./types";
import "../../styles/politics.css";
import "../../styles/chat.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  /** Muda a cada aviso INBOX do tempo real: busca a caixa de novo. */
  signal?: number;
  /** Quantas mensagens o jogador ainda não leu (zera ao abrir a aba). */
  onUnread?: (count: number) => void;
};

/**
 * Mensagens privadas com qualquer jogador ativo do mundo e, para o Ministro
 * do Interior, a mensagem de Estado a todos os cidadãos (Docs/01, seções 8.6 e 12).
 */
export function MessagesTab({ api, worldId, me, rules, signal = 0, onUnread }: Props) {
  const ids = useId();
  const [inbox, setInbox] = useState<InboxView | null>(null);
  const [failed, setFailed] = useState(false);
  const [to, setTo] = useState("");
  const [draft, setDraft] = useState("");
  const [stateDraft, setStateDraft] = useState("");
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(() => {
    getInbox(api, worldId).then(
      (view) => {
        if (!Array.isArray(view?.messages)) {
          setFailed(true);
          return;
        }
        setFailed(false);
        // Mostra as novas marcadas e já avisa o servidor que foram lidas.
        setInbox(view);
        if (view.unread > 0) {
          readMessages(api, worldId).then(
            () => onUnread?.(0),
            () => onUnread?.(view.unread),
          );
        } else {
          onUnread?.(0);
        }
      },
      () => setFailed(true),
    );
  }, [api, worldId, onUnread]);

  useEffect(() => {
    load();
  }, [load, signal]);

  if (!inbox) {
    return failed ? <ErrorState message="Não deu para carregar as mensagens." onRetry={load} /> : null;
  }

  async function apply(action: () => Promise<InboxResult>) {
    const result = await run(action);
    if (result) {
      setInbox(result.inbox);
    }
    return result;
  }

  const max = rules?.privateMessageMax ?? null;
  const text = draft.trim();
  const wait = secondsUntil(inbox.nextSendAt, now) ?? 0;
  let blocked: string | null = null;
  if (!to) {
    blocked = "Escolha para quem escrever.";
  } else if (!text) {
    blocked = "Escreva a mensagem.";
  } else if (max != null && text.length > max) {
    blocked = `A mensagem tem até ${max} caracteres.`;
  } else if (wait > 0) {
    blocked = `Espere ${wait} s para a próxima mensagem.`;
  }

  const state = inbox.stateMessage;
  const stateMax = rules?.stateMessageMax ?? null;
  const stateText = stateDraft.trim();
  let stateBlocked: string | null = null;
  if (state?.nextAt && (secondsUntil(state.nextAt, now) ?? 0) > 0) {
    stateBlocked = `A mensagem de Estado já saiu; a próxima a partir de ${shortTime(state.nextAt)}.`;
  } else if (!stateText) {
    stateBlocked = "Escreva a mensagem de Estado.";
  } else if (stateMax != null && stateText.length > stateMax) {
    stateBlocked = `A mensagem de Estado tem até ${stateMax} caracteres.`;
  }

  const sender = (message: InboxView["messages"][number]) =>
    message.stateCountry
      ? `Mensagem de Estado de ${message.stateCountry}, por ${message.from.name}`
      : message.from.accountId === me.accountId
        ? `Você para ${message.to.name}`
        : `De ${message.from.name}`;

  return (
    <div className="pol messages">
      <form
        className="pol-section"
        aria-labelledby={`${ids}-escrever`}
        onSubmit={(event) => {
          event.preventDefault();
          if (blocked) {
            return;
          }
          void apply(() => sendMessage(api, worldId, to, text)).then((result) => result && setDraft(""));
        }}
      >
        <h3 id={`${ids}-escrever`}>Escrever</h3>
        <div className="pol-field">
          <label htmlFor={`${ids}-para`}>Para</label>
          <select id={`${ids}-para`} value={to} onChange={(event) => setTo(event.target.value)}>
            <option value="">Escolha um jogador</option>
            {inbox.contacts.map((contact) => (
              <option key={contact.accountId} value={contact.accountId}>
                {contact.countryName ? `${contact.name}, ${contact.countryName}` : contact.name}
              </option>
            ))}
          </select>
        </div>
        <div className="pol-field">
          <label htmlFor={`${ids}-texto`}>Mensagem</label>
          <textarea id={`${ids}-texto`} value={draft} onChange={(event) => setDraft(event.target.value)} />
          <span className="pol-help">
            Só você e quem recebe veem a mensagem.{max != null ? ` ${text.length} de ${max} caracteres.` : ""}
          </span>
        </div>
        <div className="pol-actions">
          <button type="submit" className="pol-button primary" disabled={busy || blocked != null}>
            Enviar
          </button>
          {blocked && <span className="pol-help">{blocked}</span>}
        </div>
        <ErrorLine message={error} />
      </form>

      {state ? (
        <section className="pol-well" aria-labelledby={`${ids}-estado`}>
          <h3 id={`${ids}-estado`}>Mensagem de Estado</h3>
          <div className="pol-field">
            <label htmlFor={`${ids}-estado-texto`}>Mensagem a todos os cidadãos de {state.countryName}</label>
            <textarea
              id={`${ids}-estado-texto`}
              value={stateDraft}
              onChange={(event) => setStateDraft(event.target.value)}
            />
            <span className="pol-help">
              Como Ministro do Interior, você manda uma mensagem de Estado
              {rules ? ` a cada ${rules.stateMessageIntervalHours} h` : ""}; ela chega na caixa de cada cidadão.
              {stateMax != null ? ` ${stateText.length} de ${stateMax} caracteres.` : ""}
            </span>
          </div>
          <div className="pol-actions">
            <button
              type="button"
              className="pol-button accent"
              disabled={busy || stateBlocked != null}
              onClick={() =>
                void apply(() => sendStateMessage(api, worldId, state.countryId, stateText)).then(
                  (result) => result && setStateDraft(""),
                )
              }
            >
              Mandar a todos
            </button>
            {stateBlocked && <span className="pol-help">{stateBlocked}</span>}
          </div>
        </section>
      ) : null}

      <section className="pol-section" aria-labelledby={`${ids}-caixa`}>
        <h3 id={`${ids}-caixa`}>Caixa</h3>
        {inbox.messages.length === 0 ? (
          <p className="pol-muted">Nenhuma mensagem ainda.</p>
        ) : (
          <ol className="pol-list" aria-labelledby={`${ids}-caixa`}>
            {inbox.messages.map((message) => {
              const received = message.from.accountId !== me.accountId;
              return (
                <li key={message.id} className="chat-msg">
                  <Avatar id={message.from.accountId} name={message.from.name} size="md" />
                  <div className="pol-grow">
                    <p className="chat-meta">
                      <strong>{sender(message)}</strong>{" "}
                      <span className="pol-muted pol-small">{shortTime(message.sentAt)}</span>
                      {message.unread ? <span className="pol-chip accent">nova</span> : null}
                    </p>
                    <p className="chat-body">{message.body}</p>
                  </div>
                  {received && inbox.contacts.some((contact) => contact.accountId === message.from.accountId) && (
                    <button type="button" className="pol-button ghost" onClick={() => setTo(message.from.accountId)}>
                      Responder
                    </button>
                  )}
                </li>
              );
            })}
          </ol>
        )}
      </section>
    </div>
  );
}
