import { useCallback, useEffect, useId, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { Deadline } from "../politics/ui";
import type { PlayerView } from "../world/types";
import "../../styles/politics.css";

export type FoundingCandidate = { accountId: string; name: string | null; partyName: string | null; votes: number };

export type FoundingView = {
  provinceId: string;
  countryId: string;
  countryName: string;
  votingStartsAt: string;
  votingEndsAt: string;
  voting: boolean;
  canVote: boolean;
  myVote: string | null;
  candidates: FoundingCandidate[];
};

type FoundingResult = { commandId: string; status: string; founding: FoundingView };

const path = (w: string, p: string) =>
  `/api/v1/worlds/${encodeURIComponent(w)}/provinces/${encodeURIComponent(p)}/founding`;

export const getFounding = (api: ApiClient, w: string, p: string) => api.get<FoundingView>(path(w, p));
export const voteFounding = (api: ApiClient, w: string, p: string, candidateAccountId: string) =>
  api.post<FoundingResult>(`${path(w, p)}/vote`, { commandId: newId(), candidateAccountId });

type Props = { api: ApiClient; worldId: string; me: PlayerView };

/**
 * Eleição de fundação da província independente onde o jogador está (Docs/01,
 * seção 8.7). Some quando não há eleição na província.
 */
export function FoundingCard({ api, worldId, me }: Props) {
  const provinceId = me.location.id;
  const ids = useId();
  const [founding, setFounding] = useState<FoundingView | null>(null);
  const [choice, setChoice] = useState("");
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getFounding(api, worldId, provinceId).then(
      (view) => setFounding(Array.isArray(view?.candidates) ? view : null),
      (caught) => {
        if (caught instanceof ApiError && caught.status === 404) {
          setFounding(null);
        }
      },
    );
  }, [api, worldId, provinceId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!founding) {
    return null;
  }

  let blocked: string | null = null;
  if (!founding.voting) {
    blocked = "A votação ainda não abriu.";
  } else if (founding.myVote) {
    blocked = "Você já votou; o voto não muda.";
  } else if (founding.candidates.length === 0) {
    blocked = "Nenhum partido tem sede na província: sem candidatos, a eleição é adiada.";
  } else if (!founding.canVote) {
    blocked = "Vota quem está na província.";
  } else if (!choice) {
    blocked = "Escolha um candidato.";
  }

  const vote = async () => {
    const result = await run(() => voteFounding(api, worldId, provinceId, choice));
    if (result) {
      setFounding(result.founding);
    }
  };

  return (
    <section className="pol card" aria-labelledby={`${ids}-titulo`}>
      <h2 id={`${ids}-titulo`}>Eleição de fundação: {founding.countryName}</h2>
      <p className="pol-help">
        {founding.voting ? (
          <Deadline at={founding.votingEndsAt} prefix="Termina em" />
        ) : (
          <Deadline at={founding.votingStartsAt} prefix="Abre em" />
        )}{" "}
        Quem vencer vira chefe de Estado da república provisória, e quem votar vira cidadão dela. Sem votos, a eleição é
        adiada.
      </p>
      {founding.candidates.length === 0 ? (
        <p className="pol-muted">Ainda não há candidatos: concorrem os líderes dos partidos com sede aqui.</p>
      ) : (
        <fieldset className="pol-field">
          <legend>Candidatos</legend>
          {founding.candidates.map((candidate) => (
            <label key={candidate.accountId}>
              <input
                type="radio"
                name={`${ids}-candidato`}
                value={candidate.accountId}
                checked={(founding.myVote ?? choice) === candidate.accountId}
                disabled={!founding.canVote}
                onChange={() => setChoice(candidate.accountId)}
              />{" "}
              {candidate.name ?? "Jogador"}
              {candidate.partyName ? ` (${candidate.partyName})` : ""} · {candidate.votes}{" "}
              {candidate.votes === 1 ? "voto" : "votos"}
            </label>
          ))}
        </fieldset>
      )}
      <div className="pol-actions">
        <button
          type="button"
          className="pol-button accent"
          disabled={busy || blocked != null}
          onClick={() => void vote()}
        >
          Votar
        </button>
        {blocked && <span className="pol-help">{blocked}</span>}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
