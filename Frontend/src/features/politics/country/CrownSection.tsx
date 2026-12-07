import { useId, useState } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { RANKS, rankLabel, rankPlural } from "../labels";
import { appointPrimeMinister, grantTitle } from "../politicsApi";
import type { Citizen, NobleRank, PoliticsRules, PoliticsView, VoteResult } from "../types";
import { shortTime } from "../ui";
import { AppointRow } from "./AppointRow";

type Props = {
  api: ApiClient;
  worldId: string;
  myAccountId: string;
  politics: PoliticsView;
  rules: PoliticsRules | null;
  citizens: Citizen[];
  busy: boolean;
  apply: (action: () => Promise<VoteResult>) => void;
};

/**
 * Coroa (Docs/01, seção 8.1): prestígio dinástico, herdeiros, regente e
 * títulos. O monarca dá e tira títulos; com o cargo vago, ele ou o regente
 * nomeia o primeiro-ministro interino.
 */
export function CrownSection({ api, worldId, myAccountId, politics, rules, citizens, busy, apply }: Props) {
  const monarchy = politics.monarchy;
  const titleId = useId();
  const [holder, setHolder] = useState("");
  const [rank, setRank] = useState<NobleRank>("BARAO");
  if (!monarchy) {
    return null;
  }
  const countryId = politics.countryId;
  const isMonarch = politics.head?.accountId === myAccountId;
  const isRegent = monarchy.regent?.accountId === myAccountId;
  const limits: Record<NobleRank, number | null> = {
    DUQUE: rules?.titleDukes ?? null,
    CONDE: rules?.titleCounts ?? null,
    BARAO: rules?.titleBarons ?? null,
  };
  const given = (item: NobleRank) => monarchy.titles.filter((title) => title.rank === item).length;
  const full = limits[rank] != null && given(rank) >= (limits[rank] ?? 0);
  const titled = new Set(monarchy.titles.map((title) => title.person.accountId));
  const candidates = citizens.filter(
    (citizen) => citizen.accountId !== politics.head?.accountId && !titled.has(citizen.accountId),
  );
  // Herdeiros não governam; o monarca também não.
  const barred = new Map<string, string>();
  if (politics.head) {
    barred.set(politics.head.accountId, "monarca");
  }
  [monarchy.heir1, monarchy.heir2].forEach((heir) => heir && barred.set(heir.accountId, "herdeiro"));

  let titleBlock: string | null = null;
  if (!holder) {
    titleBlock = "Escolha quem recebe o título.";
  } else if (full) {
    titleBlock = `Os ${limits[rank]} títulos de ${rankLabel[rank].toLowerCase()} já foram dados.`;
  }

  return (
    <section className="pol-section" aria-labelledby="pais-coroa">
      <h3 id="pais-coroa">Coroa</h3>
      <dl className="pol-facts">
        <div>
          <dt>Prestígio dinástico</dt>
          <dd>{monarchy.prestige} de 100</dd>
        </div>
        <div>
          <dt>1º herdeiro</dt>
          <dd className={monarchy.heir1 ? undefined : "pol-muted"}>{monarchy.heir1?.name ?? "Nenhum"}</dd>
        </div>
        <div>
          <dt>2º herdeiro</dt>
          <dd className={monarchy.heir2 ? undefined : "pol-muted"}>{monarchy.heir2?.name ?? "Nenhum"}</dd>
        </div>
        {monarchy.regent && (
          <div>
            <dt>Regente</dt>
            <dd>{isRegent ? `${monarchy.regent.name} (você)` : monarchy.regent.name}</dd>
          </div>
        )}
        {monarchy.monarchActiveAt && (
          <div>
            <dt>Último voto do monarca</dt>
            <dd>{shortTime(monarchy.monarchActiveAt)}</dd>
          </div>
        )}
      </dl>
      <div className="pol-track" aria-hidden="true">
        <span style={{ width: `${monarchy.prestige}%`, background: "var(--pol-accent)" }} />
      </div>
      <p className="pol-help">
        Toda noite o prestígio sobe{rules ? ` ${rules.prestigeVotedPoints}` : ""} se o monarca votou nas últimas 24 h e cai
        {rules ? ` ${rules.prestigeIdlePenalty}` : ""} se não votou. Ele também define a parte do monarca no salário do
        Estado.{" "}
        {rules
          ? `Sem votar por ${rules.monarchRegentHours} h, o 1º herdeiro vira regente; ${rules.monarchInactiveDays} dias fora do jogo passam o trono a ele.`
          : ""}
      </p>

      {!politics.primeMinister && (isMonarch || isRegent) && (
        <ul className="pol-list" aria-label="Primeiro-ministro interino">
          <AppointRow
            label="Primeiro-ministro interino"
            current={null}
            citizens={citizens}
            unavailable={barred}
            busy={busy}
            onSave={(accountId) =>
              accountId && apply(() => appointPrimeMinister(api, worldId, countryId, accountId))
            }
          />
        </ul>
      )}

      <h4 id={`${titleId}-lista`}>Títulos</h4>
      {monarchy.titles.length === 0 ? (
        <p className="pol-muted">Nenhum título dado.</p>
      ) : (
        <ul className="pol-list" aria-labelledby={`${titleId}-lista`}>
          {monarchy.titles.map((title) => (
            <li key={title.person.accountId}>
              <span className="pol-grow">{title.person.name}</span>
              <span className="pol-chip">{rankLabel[title.rank]}</span>
              {isMonarch && (
                <button
                  type="button"
                  className="pol-button ghost"
                  disabled={busy}
                  onClick={() => apply(() => grantTitle(api, worldId, countryId, title.person.accountId, null))}
                >
                  Tirar título
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      {limits.DUQUE != null && (
        <p className="pol-help">
          Até{" "}
          {RANKS.map((item) => `${limits[item]} ${rankPlural[item]} (${given(item)} dados)`).join(", ")}. Os títulos são
          só honoríficos e caem se o titular deixa o país ou se a monarquia acaba.
        </p>
      )}
      {isMonarch && (
        <div className="pol-well">
          <div className="pol-field">
            <label htmlFor={`${titleId}-quem`}>Dar título a</label>
            <select id={`${titleId}-quem`} value={holder} onChange={(event) => setHolder(event.target.value)}>
              <option value="">Escolha um cidadão</option>
              {candidates.map((citizen) => (
                <option key={citizen.accountId} value={citizen.accountId}>
                  {citizen.name}, nível {citizen.level}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-field">
            <label htmlFor={`${titleId}-grau`}>Título</label>
            <select id={`${titleId}-grau`} value={rank} onChange={(event) => setRank(event.target.value as NobleRank)}>
              {RANKS.map((item) => (
                <option key={item} value={item}>
                  {rankLabel[item]}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-actions">
            <button
              type="button"
              className="pol-button accent"
              disabled={busy || titleBlock != null}
              onClick={() => {
                apply(() => grantTitle(api, worldId, countryId, holder, rank));
                setHolder("");
              }}
            >
              Dar título
            </button>
            {titleBlock && <span className="pol-help">{titleBlock}</span>}
          </div>
        </div>
      )}
    </section>
  );
}
