import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { getPartyPress, LANGUAGE_NAMES, publishForParty, type PartyPressStatus } from "./pressApi";

type Props = { api: ApiClient; worldId: string; onPublished: (articleId: string) => void };

/** O porta-voz publica em nome do partido (Docs/01, seção 10); some para quem não é porta-voz. */
export function PartyPressCard({ api, worldId, onPublished }: Props) {
  const [status, setStatus] = useState<PartyPressStatus | null>(null);
  const [draft, setDraft] = useState({ language: "PT", title: "", body: "" });
  const { busy, error, run } = useCommand();

  useEffect(() => {
    getPartyPress(api, worldId).then(
      (result) => setStatus(result),
      () => setStatus(null),
    );
  }, [api, worldId]);

  if (!status?.partyId) {
    return null;
  }

  return (
    <div className="card" aria-label="Imprensa do partido">
      <h3>Publicar pelo {status.partyName}</h3>
      <p className="muted small">
        Como porta-voz: {status.used} de {status.quota} textos hoje. Não usa a sua espera, não mexe na reputação e não
        concorre ao prêmio.
      </p>
      {status.problem ? (
        <p className="muted small">Não dá: {status.problem}.</p>
      ) : (
        <>
          <div className="pol-field">
            <label htmlFor="partido-idioma">Idioma da nota</label>
            <select
              id="partido-idioma"
              value={draft.language}
              onChange={(event) => setDraft({ ...draft, language: event.target.value })}
            >
              {Object.entries(LANGUAGE_NAMES).map(([code, label]) => (
                <option key={code} value={code}>
                  {label}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-field">
            <label htmlFor="partido-titulo">Título da nota</label>
            <input
              id="partido-titulo"
              value={draft.title}
              onChange={(event) => setDraft({ ...draft, title: event.target.value })}
            />
          </div>
          <div className="pol-field">
            <label htmlFor="partido-corpo">Texto da nota</label>
            <textarea
              id="partido-corpo"
              rows={5}
              value={draft.body}
              onChange={(event) => setDraft({ ...draft, body: event.target.value })}
            />
          </div>
          <button
            type="button"
            className="pol-button"
            disabled={busy || draft.title.trim() === "" || draft.body.trim() === ""}
            onClick={() =>
              void run(() => publishForParty(api, worldId, draft.language, draft.title, draft.body)).then((result) => {
                if (result) {
                  onPublished(result.article.article.id);
                }
              })
            }
          >
            Publicar pelo partido
          </button>
        </>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
