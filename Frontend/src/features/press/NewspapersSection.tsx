import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import {
  answerInvite,
  createNewspaper,
  LANGUAGE_NAMES,
  listNewspapers,
  ROLE_NAMES,
  type NewspaperList,
} from "./pressApi";

type Props = { api: ApiClient; worldId: string; onOpen: (newspaperId: string) => void };

/** Jornais do mundo, do mais assinado ao menos; criar um jornal e responder convites (Docs/01, seção 10). */
export function NewspapersSection({ api, worldId, onOpen }: Props) {
  const [list, setList] = useState<NewspaperList | null>(null);
  const [creating, setCreating] = useState(false);
  const [draft, setDraft] = useState({ name: "", slogan: "", language: "PT" });
  const { busy, error, run } = useCommand();
  const now = useNow(30_000);

  const load = useCallback(async () => {
    const view = await run(() => listNewspapers(api, worldId));
    if (view) {
      setList(view);
    }
  }, [api, worldId, run]);

  useEffect(() => {
    void load();
  }, [load]);

  if (!list) {
    return <ErrorLine message={error} />;
  }

  const language = (code: string) => (code === "GERAL" ? "Geral" : (LANGUAGE_NAMES[code] ?? code));

  return (
    <div aria-label="Jornais">
      {list.mine && (
        <p className="small">
          Você é {ROLE_NAMES[list.mine.role].toLowerCase()} de{" "}
          <button type="button" className="link-button" onClick={() => onOpen(list.mine!.newspaperId)}>
            {list.mine.newspaperName}
          </button>
          .
        </p>
      )}
      {list.invites.length > 0 && (
        <>
          <h3>Convites</h3>
          <ul className="rows" aria-label="Convites de jornal">
            {list.invites.map((invite) => {
              const left = secondsUntil(invite.expiresAt, now);
              return (
                <li key={invite.newspaperId} className="small">
                  {invite.newspaperName}: {ROLE_NAMES[invite.role].toLowerCase()}
                  {left != null && left > 0 && <span className="muted"> (vale mais {formatDuration(left)})</span>}{" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() =>
                      void run(() => answerInvite(api, worldId, invite.newspaperId, true)).then(
                        (result) => result && onOpen(invite.newspaperId),
                      )
                    }
                  >
                    Aceitar
                  </button>{" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => void run(() => answerInvite(api, worldId, invite.newspaperId, false)).then(load)}
                  >
                    Recusar
                  </button>
                </li>
              );
            })}
          </ul>
        </>
      )}

      <h3>Jornais</h3>
      {list.newspapers.length === 0 ? (
        <p className="muted small">Nenhum jornal ainda.</p>
      ) : (
        <ul className="rows" aria-label="Lista de jornais">
          {list.newspapers.map((card) => (
            <li key={card.id}>
              <button type="button" className="link-button" onClick={() => onOpen(card.id)}>
                {card.name}
              </button>{" "}
              <span className="muted small">
                {card.ownerName ?? card.ownerId} · {language(card.language)} · {card.provinceName} ·{" "}
                {number.format(card.subscribers)} assinantes · {number.format(card.articles)} textos
              </span>
            </li>
          ))}
        </ul>
      )}

      {list.createProblem ? (
        <p className="muted small">Criar jornal: {list.createProblem}.</p>
      ) : (
        <button type="button" className="pol-button" onClick={() => setCreating(!creating)}>
          {creating ? "Fechar" : `Criar jornal (${money.format(list.cost)})`}
        </button>
      )}
      {creating && !list.createProblem && (
        <div className="card" aria-label="Novo jornal">
          <div className="pol-field">
            <label htmlFor="jornal-nome">Nome do jornal</label>
            <input
              id="jornal-nome"
              maxLength={list.nameMax}
              value={draft.name}
              onChange={(event) => setDraft({ ...draft, name: event.target.value })}
            />
          </div>
          <div className="pol-field">
            <label htmlFor="jornal-lema">Lema (opcional)</label>
            <input
              id="jornal-lema"
              maxLength={list.sloganMax}
              value={draft.slogan}
              onChange={(event) => setDraft({ ...draft, slogan: event.target.value })}
            />
          </div>
          <div className="pol-field">
            <label htmlFor="jornal-idioma">Idioma do jornal</label>
            <select
              id="jornal-idioma"
              value={draft.language}
              onChange={(event) => setDraft({ ...draft, language: event.target.value })}
            >
              {list.languages.map((code) => (
                <option key={code} value={code}>
                  {language(code)}
                </option>
              ))}
            </select>
          </div>
          <p className="muted small">
            A sede é a província onde você está. Um jornal por jogador; custa {money.format(list.cost)}.
          </p>
          <button
            type="button"
            className="pol-button"
            disabled={busy || draft.name.trim().length < list.nameMin}
            onClick={() =>
              void run(() => createNewspaper(api, worldId, draft.name, draft.slogan, draft.language)).then(
                (result) => result && onOpen(result.newspaper.newspaper.id),
              )
            }
          >
            Criar
          </button>
        </div>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
