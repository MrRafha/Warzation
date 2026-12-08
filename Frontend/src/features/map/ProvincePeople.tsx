import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { PlayerLink } from "../profile/PlayerLink";

export type ProvincePeopleView = {
  provinceId: string;
  governor: { accountId: string; name: string | null } | null;
  players: Array<{ accountId: string; name: string | null; level: number; partyAcronym: string | null }>;
  parties: Array<{ id: string; name: string; acronym: string | null; members: number }>;
};

export const getProvincePeople = (api: ApiClient, w: string, provinceId: string) =>
  api.get<ProvincePeopleView>(
    `/api/v1/worlds/${encodeURIComponent(w)}/provinces/${encodeURIComponent(provinceId)}/people`,
  );

type Props = {
  api: ApiClient;
  worldId: string;
  provinceId: string;
  countryId: string | null;
  countryName: string | null;
  onCountry: (countryId: string) => void;
  onParty: (partyId: string) => void;
};

/**
 * Topo da página de província (Docs/06, T5): país, governador e contadores
 * de jogadores e partidos que abrem as listas. As fábricas vêm logo abaixo.
 */
export function ProvincePeople({ api, worldId, provinceId, countryId, countryName, onCountry, onParty }: Props) {
  const [people, setPeople] = useState<ProvincePeopleView | null>(null);
  const [open, setOpen] = useState<"jogadores" | "partidos" | null>(null);

  useEffect(() => {
    setPeople(null);
    setOpen(null);
    getProvincePeople(api, worldId, provinceId).then(
      (view) => setPeople(view && Array.isArray(view.players) ? view : null),
      () => setPeople(null),
    );
  }, [api, worldId, provinceId]);

  return (
    <section className="province-people" aria-label="Pessoas da província">
      {countryId && countryName && (
        <button type="button" className="pol-button" onClick={() => onCountry(countryId)}>
          Ir para o país: {countryName}
        </button>
      )}
      {people && (
        <>
          <p className="small">
            Governador:{" "}
            {people.governor ? (
              <PlayerLink accountId={people.governor.accountId}>
                {people.governor.name ?? people.governor.accountId}
              </PlayerLink>
            ) : (
              <span className="muted">nenhum</span>
            )}
          </p>
          <div className="province-counters">
            <button
              type="button"
              aria-expanded={open === "jogadores"}
              onClick={() => setOpen(open === "jogadores" ? null : "jogadores")}
            >
              <strong>{people.players.length}</strong> {people.players.length === 1 ? "jogador" : "jogadores"}
            </button>
            <button
              type="button"
              aria-expanded={open === "partidos"}
              onClick={() => setOpen(open === "partidos" ? null : "partidos")}
            >
              <strong>{people.parties.length}</strong> {people.parties.length === 1 ? "partido" : "partidos"}
            </button>
          </div>
          {open === "jogadores" && (
            <ul className="rows" aria-label="Jogadores na província">
              {people.players.length === 0 && <li className="muted">Ninguém aqui agora.</li>}
              {people.players.map((player) => (
                <li key={player.accountId}>
                  <PlayerLink accountId={player.accountId}>
                    {player.partyAcronym ? `[${player.partyAcronym}] ` : ""}
                    {player.name ?? player.accountId}
                  </PlayerLink>{" "}
                  <span className="muted small">nível {player.level}</span>
                </li>
              ))}
            </ul>
          )}
          {open === "partidos" && (
            <ul className="rows" aria-label="Partidos com sede na província">
              {people.parties.length === 0 && <li className="muted">Nenhum partido com sede aqui.</li>}
              {people.parties.map((party) => (
                <li key={party.id}>
                  <button type="button" className="link-button" onClick={() => onParty(party.id)}>
                    {party.acronym ? `[${party.acronym}] ` : ""}
                    {party.name}
                  </button>{" "}
                  <span className="muted small">
                    {party.members} {party.members === 1 ? "membro" : "membros"}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  );
}
