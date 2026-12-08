import { useState } from "react";
import { cabinetLabel } from "../labels";
import type { Bench, CabinetRole, PoliticsView } from "../types";
import { PlayerLink } from "../../profile/PlayerLink";

type Props = {
  benches: Bench[];
  colors: Map<string, string>;
  myAccountId: string;
  myPartyId: string | null;
  politics: PoliticsView;
};

/** Deputados de um partido por vez, com os cargos de governo marcados. */
export function Deputies({ benches, colors, myAccountId, myPartyId, politics }: Props) {
  const initial = benches.find((bench) => bench.partyId === myPartyId)?.partyId ?? benches[0]?.partyId ?? null;
  const [picked, setPicked] = useState<string | null>(initial);
  const bench = benches.find((item) => item.partyId === picked) ?? benches[0];

  const roleOf = new Map<string, CabinetRole>();
  (Object.entries(politics.cabinet) as Array<[CabinetRole, { accountId: string } | undefined]>).forEach(([role, person]) => {
    if (person) {
      roleOf.set(person.accountId, role);
    }
  });

  return (
    <section className="pol-section" aria-labelledby="parl-deputados">
      <h3 id="parl-deputados">Deputados</h3>
      {!bench ? (
        <p className="pol-muted">Nenhum deputado eleito.</p>
      ) : (
        <>
          <div role="group" aria-label="Escolha o partido" className="pol-parl-segmented">
            {benches.map((item) => (
              <button
                key={item.partyId}
                type="button"
                aria-pressed={item.partyId === bench.partyId}
                onClick={() => setPicked(item.partyId)}
              >
                <span className="pol-swatch" style={{ background: colors.get(item.partyId) }} aria-hidden="true" />
                {item.partyName} {item.seats}
              </button>
            ))}
          </div>
          <ul className="pol-parl-deputies" aria-label={`Deputados do ${bench.partyName}`}>
            {bench.deputies.map((person) => {
              const chips: Array<{ text: string; accent: boolean }> = [];
              if (person.accountId === myAccountId) {
                chips.push({ text: "você", accent: true });
              }
              if (politics.head?.accountId === person.accountId) {
                chips.push({ text: "chefe de Estado", accent: false });
              }
              const role = roleOf.get(person.accountId);
              if (role) {
                chips.push({ text: `ministro, ${cabinetLabel[role]}`, accent: false });
              }
              return (
                <li key={person.accountId}>
                  <span className="pol-parl-ellipsis">
                    <PlayerLink accountId={person.accountId}>{person.name}</PlayerLink>
                  </span>
                  {chips.map((chip) => (
                    <span key={chip.text} className={chip.accent ? "pol-chip accent" : "pol-chip"}>
                      {chip.text}
                    </span>
                  ))}
                </li>
              );
            })}
          </ul>
          {bench.vacant > 0 ? (
            <p className="pol-help">
              {bench.vacant === 1 ? "1 cadeira vaga" : `${bench.vacant} cadeiras vagas`} do {bench.partyName}.
            </p>
          ) : null}
        </>
      )}
    </section>
  );
}
