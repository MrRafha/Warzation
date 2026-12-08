import { useEffect, useRef, useState, type FormEvent, type ReactNode } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import type { Scenario } from "../../map/types";
import { listParties } from "../../politics/politicsApi";
import type { PartySummary } from "../../politics/types";
import { searchPlayers } from "../../profile/profileApi";
import type { FoundPlayer } from "../../profile/types";
import type { WorldMapView } from "../types";

type Props = {
  api: ApiClient;
  worldId: string;
  loadScenario: () => Promise<Scenario>;
  map: WorldMapView | null;
  /** Partido do jogador: o único com página no jogo por enquanto. */
  myPartyId: string | null;
  onPlayer: (accountId: string) => void;
  onProvince: (provinceId: string) => void;
  onMyParty: () => void;
  onClose: () => void;
};

type Results = {
  players: FoundPlayer[];
  countries: Array<{ id: string; name: string; provinceId: string | null }>;
  provinces: Array<{ id: string; name: string; countryName: string }>;
  parties: PartySummary[];
};

/** Sem acento e sem caixa, para "piaui" achar "Piauí". */
export function fold(text: string): string {
  return text.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
}

/**
 * Busca global (Docs/06, M5): por cima da tela, com resultados agrupados por
 * tipo. Países e províncias vêm do mapa do mundo, partidos da lista de
 * partidos e jogadores da busca por nome do servidor. Fábricas não têm nome
 * no Warzation e ficam fora.
 */
export function GlobalSearch({
  api,
  worldId,
  loadScenario,
  map,
  myPartyId,
  onPlayer,
  onProvince,
  onMyParty,
  onClose,
}: Props) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [query, setQuery] = useState("");
  const [scenario, setScenario] = useState<Scenario | null>(null);
  const [parties, setParties] = useState<PartySummary[]>([]);
  const [results, setResults] = useState<Results | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    inputRef.current?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  useEffect(() => {
    loadScenario().then(setScenario, () => setScenario(null));
    listParties(api, worldId).then(
      (found) => setParties(Array.isArray(found) ? found : []),
      () => setParties([]),
    );
  }, [api, worldId, loadScenario]);

  async function search(event: FormEvent) {
    event.preventDefault();
    const term = fold(query);
    if (!term) {
      return;
    }
    setBusy(true);
    const countryName = new Map((map?.countries ?? []).map((c) => [c.id, c.name]));
    const owner = new Map((map?.provinces ?? []).map((p) => [p.id, p.countryId]));
    const provinces = scenario
      ? [...scenario.provinces.values()]
          .filter((province) => fold(province.name).includes(term))
          .map((province) => ({
            id: province.id,
            name: province.name,
            countryName: countryName.get(owner.get(province.id) ?? "") ?? "",
          }))
      : [];
    const countries = (map?.countries ?? [])
      .filter((country) => fold(country.name).includes(term))
      .map((country) => {
        const owned = (map?.provinces ?? []).filter((p) => p.countryId === country.id).map((p) => p.id);
        const capital = owned.find((id) => scenario?.capitals.has(id)) ?? owned[0] ?? null;
        return { id: country.id, name: country.name, provinceId: capital };
      });
    const matchedParties = parties.filter(
      (party) => fold(party.name).includes(term) || (party.acronym != null && fold(party.acronym).includes(term)),
    );
    let players: FoundPlayer[] = [];
    try {
      const found = await searchPlayers(api, worldId, query.trim());
      players = Array.isArray(found) ? found : [];
    } catch {
      players = [];
    }
    setResults({ players, countries, provinces, parties: matchedParties });
    setBusy(false);
  }

  const total = results
    ? results.players.length + results.countries.length + results.provinces.length + results.parties.length
    : 0;

  return (
    <div className="frame-drawer-backdrop" onClick={onClose}>
      <div
        className="frame-search"
        role="dialog"
        aria-modal="true"
        aria-label="Busca"
        onClick={(event) => event.stopPropagation()}
      >
        <form className="frame-search-form" role="search" onSubmit={(event) => void search(event)}>
          <label htmlFor="busca-global" className="frame-sr-only">
            Buscar países, províncias, jogadores e partidos
          </label>
          <input
            ref={inputRef}
            id="busca-global"
            type="search"
            placeholder="País, província, jogador ou partido"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          <button type="submit" className="frame-action accent" disabled={busy || !query.trim()}>
            Buscar
          </button>
          <button type="button" className="frame-icon-button" aria-label="Fechar busca" onClick={onClose}>
            ✕
          </button>
        </form>
        {results && total === 0 && <p className="frame-muted">Nada encontrado para “{query.trim()}”.</p>}
        {results && total > 0 && (
          <div className="frame-search-results">
            <Group title="Países" count={results.countries.length}>
              {results.countries.map((country) => (
                <li key={country.id}>
                  <button
                    type="button"
                    disabled={!country.provinceId}
                    onClick={() => country.provinceId && onProvince(country.provinceId)}
                  >
                    {country.name}
                    <small>ver no mapa</small>
                  </button>
                </li>
              ))}
            </Group>
            <Group title="Províncias" count={results.provinces.length}>
              {results.provinces.map((province) => (
                <li key={province.id}>
                  <button type="button" onClick={() => onProvince(province.id)}>
                    {province.name}
                    <small>{province.countryName}</small>
                  </button>
                </li>
              ))}
            </Group>
            <Group title="Jogadores" count={results.players.length}>
              {results.players.map((player) => (
                <li key={player.accountId}>
                  <button type="button" onClick={() => onPlayer(player.accountId)}>
                    {player.name}
                    <small>
                      nível {player.level} · {player.citizenship.name}
                    </small>
                  </button>
                </li>
              ))}
            </Group>
            <Group title="Partidos" count={results.parties.length}>
              {results.parties.map((party) => (
                <li key={party.id}>
                  {party.id === myPartyId ? (
                    <button type="button" onClick={onMyParty}>
                      {party.acronym ? `[${party.acronym}] ` : ""}
                      {party.name}
                      <small>seu partido · {party.members} membros</small>
                    </button>
                  ) : (
                    <p>
                      {party.acronym ? `[${party.acronym}] ` : ""}
                      {party.name}
                      <small>
                        líder {party.leaderName} · {party.members} membros
                      </small>
                    </p>
                  )}
                </li>
              ))}
            </Group>
          </div>
        )}
      </div>
    </div>
  );
}

function Group({ title, count, children }: { title: string; count: number; children: ReactNode }) {
  if (count === 0) {
    return null;
  }
  return (
    <section aria-label={title}>
      <h3>
        {title} <span className="frame-muted">{count}</span>
      </h3>
      <ul>{children}</ul>
    </section>
  );
}
