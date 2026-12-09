import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { SpokesArticles } from "./party/SpokesArticles";
import { PlayerLink } from "../profile/PlayerLink";
import { cabinetLabel, governmentLabel, ideologyLabel, roleLabel } from "./labels";
import { getParty, getPolitics, listParties } from "./politicsApi";
import type { CabinetRole, PartySummary, PartyView, PoliticsView } from "./types";
import { ErrorState } from "../states/States";

function when(iso: string): string {
  return new Date(iso).toLocaleDateString("pt-BR");
}

/**
 * Página de outro país (Docs/06, T5), só para ler: governo, felicidade,
 * parlamento, governadores e partidos. Votar, propor e pedir visto ficam na
 * página do próprio país.
 */
export function CountryPage({
  api,
  worldId,
  countryId,
  onParty,
}: {
  api: ApiClient;
  worldId: string;
  countryId: string;
  onParty: (partyId: string) => void;
}) {
  const [politics, setPolitics] = useState<PoliticsView | null>(null);
  const [parties, setParties] = useState<PartySummary[]>([]);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    getPolitics(api, worldId, countryId).then(
      (view) => {
        const valid = view && view.countryId;
        setPolitics(valid ? view : null);
        setFailed(!valid);
      },
      () => setFailed(true),
    );
    listParties(api, worldId, countryId).then(
      (found) => setParties(Array.isArray(found) ? found : []),
      () => setParties([]),
    );
  }, [api, worldId, countryId, attempt]);

  if (failed) {
    return (
      <ErrorState
        message="Não deu para abrir este país."
        onRetry={() => {
          setFailed(false);
          setAttempt((n) => n + 1);
        }}
      />
    );
  }
  if (!politics) {
    return <p className="muted">Carregando o país...</p>;
  }
  const cabinet = Object.entries(politics.cabinet) as Array<[CabinetRole, { accountId: string; name: string }]>;
  return (
    <section className="tab-panel public-page" aria-label={`País ${politics.countryName}`}>
      <div className="card">
        <h3>{politics.countryName}</h3>
        <p className="small">
          {governmentLabel[politics.governmentForm] ?? politics.governmentForm}
          {politics.happiness ? ` · felicidade ${politics.happiness.value}%` : ""}
          {politics.bordersClosed ? " · fronteiras fechadas" : ""}
        </p>
        <dl className="facts">
          <dt>Chefe de Estado</dt>
          <dd>
            {politics.head ? (
              <PlayerLink accountId={politics.head.accountId}>{politics.head.name}</PlayerLink>
            ) : (
              "vago"
            )}
          </dd>
          {politics.primeMinister && (
            <>
              <dt>Primeiro-ministro</dt>
              <dd>
                <PlayerLink accountId={politics.primeMinister.accountId}>{politics.primeMinister.name}</PlayerLink>
              </dd>
            </>
          )}
          {cabinet.map(([role, person]) => (
            <div key={role} className="fact-row">
              <dt>{cabinetLabel[role] ?? role}</dt>
              <dd>
                <PlayerLink accountId={person.accountId}>{person.name}</PlayerLink>
              </dd>
            </div>
          ))}
        </dl>
      </div>

      {politics.parliament && (
        <div className="card">
          <h3>Parlamento ({politics.parliament.seats} cadeiras)</h3>
          <ul className="rows" aria-label="Bancadas">
            {politics.parliament.parties.map((bench) => (
              <li key={bench.partyId}>
                {bench.partyName} <span className="muted small">{bench.seats} cadeiras</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="card">
        <h3>Partidos ({parties.length})</h3>
        {parties.length === 0 ? (
          <p className="muted">Nenhum partido com sede neste país.</p>
        ) : (
          <ul className="rows" aria-label="Partidos do país">
            {parties.map((party) => (
              <li key={party.id}>
                <button type="button" className="link-button" onClick={() => onParty(party.id)}>
                  {party.acronym ? `[${party.acronym}] ` : ""}
                  {party.name}
                </button>{" "}
                <span className="muted small">
                  {party.members} {party.members === 1 ? "membro" : "membros"} · líder {party.leaderName}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="card">
        <h3>Governadores</h3>
        <ul className="rows" aria-label="Governadores do país">
          {politics.governors.map((item) => (
            <li key={item.provinceId}>
              {item.provinceName}:{" "}
              {item.governor ? (
                <PlayerLink accountId={item.governor.accountId}>{item.governor.name}</PlayerLink>
              ) : (
                <span className="muted">vago</span>
              )}
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}

/** Página de outro partido (Docs/06, T5), só para ler: dados, sede e membros com cargo. */
export function PartyPage({ api, worldId, partyId }: { api: ApiClient; worldId: string; partyId: string }) {
  const [party, setParty] = useState<PartyView | null>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    getParty(api, worldId, partyId).then(
      (view) => {
        const valid = view && view.id;
        setParty(valid ? view : null);
        setFailed(!valid);
      },
      () => setFailed(true),
    );
  }, [api, worldId, partyId, attempt]);

  if (failed) {
    return (
      <ErrorState
        message="Não deu para abrir este partido."
        onRetry={() => {
          setFailed(false);
          setAttempt((n) => n + 1);
        }}
      />
    );
  }
  if (!party) {
    return <p className="muted">Carregando o partido...</p>;
  }
  const members = [...party.members].sort((a, b) => b.level - a.level);
  return (
    <section className="tab-panel public-page" aria-label={`Partido ${party.name}`}>
      <div className="card">
        <h3>
          {party.acronym ? `[${party.acronym}] ` : ""}
          {party.name}
        </h3>
        <p className="small">
          {party.ideology ? `${ideologyLabel[party.ideology] ?? party.ideology} · ` : ""}
          sede em {party.hqProvinceName} · fundado em {when(party.foundedAt)} ·{" "}
          {party.openAccess ? "entrada livre" : "entrada com aprovação"}
        </p>
        {party.manifesto && (
          <section className="pol-manifesto" aria-label="Manifesto">
            <p className="lbl">Manifesto</p>
            <p className="public-manifesto">{party.manifesto}</p>
          </section>
        )}
      </div>
      <div className="card">
        <SpokesArticles api={api} worldId={worldId} partyId={partyId}
          spokesName={members.find((m) => m.role === "PORTA_VOZ")?.name ?? null} />
      </div>
      <div className="card">
        <h3>Membros ({members.length})</h3>
        <ul className="rows" aria-label="Membros do partido">
          {members.map((member) => (
            <li key={member.accountId}>
              <PlayerLink accountId={member.accountId}>{member.name}</PlayerLink>{" "}
              <span className="muted small">
                {roleLabel[member.role] ?? member.role} · nível {member.level}
              </span>
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}
