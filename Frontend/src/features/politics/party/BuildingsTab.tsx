import { money, percentOf } from "../../economy/format";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { BUILDINGS, buildingLabel } from "../labels";
import { buildParty } from "../politicsApi";
import type { PartyBuilding, PoliticsRules } from "../types";
import { Deadline, LevelSegments, TimeProgress } from "../ui";
import { Blocked, maxBuildingLevel, type PartyContext } from "./shared";

type Effect = { rule: string; at: (level: number) => string; note?: string };

/** Efeito de cada prédio por nível, com os números de {@code rules}. */
function effects(rules: PoliticsRules): Record<PartyBuilding, Effect> {
  return {
    SEDE_FORMACAO: {
      rule: `+${percentOf(rules.partyXpBpPerLevel)} de XP por nível`,
      at: (level) => (level === 0 ? "Sem bônus" : `+${percentOf(level * rules.partyXpBpPerLevel)} de XP`),
    },
    QUARTEL_GENERAL: {
      rule: `+${percentOf(rules.partyDamageBpPerLevel)} de dano por nível`,
      at: (level) => (level === 0 ? "Sem bônus" : `+${percentOf(level * rules.partyDamageBpPerLevel)} de dano`),
      note: "Vale quando a guerra existir",
    },
    AGENCIA_VIAGENS: {
      rule: `−${percentOf(rules.partyTravelBpPerLevel)} no tempo de viagem por nível`,
      at: (level) =>
        level === 0 ? "Sem bônus" : `−${percentOf(level * rules.partyTravelBpPerLevel)} no tempo de viagem`,
    },
    ASSESSORIA_IMPRENSA: {
      rule: "Jornal do partido, 1 texto por dia por nível",
      at: (level) => (level === 0 ? "Sem jornal" : level === 1 ? "1 texto por dia" : `${level} textos por dia`),
      note: "Quando os jornais existirem",
    },
  };
}

const hours = (n: number) => `${n} h de jogo`;

/** Aba Prédios: a obra em curso, os quatro prédios com nível e efeito, e a regra da manutenção. */
export function BuildingsTab({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, role, rules, apply } = ctx;
  const { busy, error, run } = useCommand();
  const max = maxBuildingLevel(rules);
  const table = rules ? effects(rules) : null;
  const work = party.construction;
  const inDebt = party.maintenanceDebt > 0;

  const blockReason = (level: number, cost: number | null): string | null => {
    if (level >= max) {
      return "Nível máximo";
    }
    if (work) {
      return `Já há uma obra em curso: ${buildingLabel[work.building]}`;
    }
    if (inDebt) {
      return "O partido está em dívida; uma doação que cubra a dívida destrava as obras";
    }
    if (cost !== null && party.treasury < cost) {
      return `O caixa tem ${money.format(party.treasury)}; o nível ${level + 1} custa ${money.format(cost)}`;
    }
    return null;
  };

  return (
    <>
      {work && (
        <section className="pol-well warn" aria-labelledby="obra-titulo">
          <div className="pol-section-head">
            <h3 id="obra-titulo">
              {buildingLabel[work.building]} sobe para o nível {party.buildings[work.building] + 1}
            </h3>
            <Deadline at={work.endsAt} prefix="termina em" doneLabel="terminando" />
          </div>
          {work.startedAt && (
            <TimeProgress startedAt={work.startedAt} endsAt={work.endsAt} label="Andamento da obra" />
          )}
          <p className="pol-ink-2 pol-small">
            Só uma obra por vez. As outras liberam quando esta terminar, e só o líder constrói.
          </p>
        </section>
      )}

      <section className="pol-section" aria-labelledby="predios-titulo">
        <h3 id="predios-titulo">Prédios do partido</h3>
        <table className="pol-table pol-rtable pol-buildings" aria-labelledby="predios-titulo">
          <thead>
            <tr>
              <th scope="col">Prédio</th>
              <th scope="col">Nível</th>
              <th scope="col">Efeito agora</th>
              <th scope="col">Próximo nível</th>
              <th scope="col">Custo e tempo</th>
              {role === "LIDER" && (
                <th scope="col">
                  <span className="pol-sr-only">Ação</span>
                </th>
              )}
            </tr>
          </thead>
          <tbody>
            {BUILDINGS.map((building) => {
              const level = party.buildings[building] ?? 0;
              const building_ = work?.building === building;
              const effect = table?.[building];
              const cost = level < max ? (rules?.partyBuildingCosts[level] ?? null) : null;
              const time = level < max ? (rules?.partyBuildingHours[level] ?? null) : null;
              const reason = blockReason(level, cost);
              return (
                <tr key={building} aria-label={buildingLabel[building]}>
                  <td className="full">
                    <strong>{buildingLabel[building]}</strong>
                    {effect && <div className="pol-muted pol-small">{effect.rule}</div>}
                  </td>
                  <td data-label="Nível">
                    <span className="pol-level" role="img" aria-label={`Nível ${level} de ${max}`}>
                      <LevelSegments level={level} max={max} building={building_} />
                    </span>
                    <div className="pol-ink-2 pol-small">
                      {level} de {max}
                    </div>
                  </td>
                  <td data-label="Efeito agora">
                    {effect && <div>{effect.at(level)}</div>}
                    {effect?.note && <div className="pol-muted pol-small">{effect.note}</div>}
                  </td>
                  <td data-label="Próximo nível" className={building_ ? "pol-warn-text" : undefined}>
                    {level >= max
                      ? "Nível máximo"
                      : effect && `Nível ${level + 1}${building_ ? " em obra" : ""}: ${effect.at(level + 1)}`}
                  </td>
                  <td data-label="Custo e tempo">
                    {cost !== null && <div>{money.format(cost)}</div>}
                    {time !== null && (
                      <div className="pol-muted pol-small">
                        {building_ ? "pago, obra de " : "obra de "}
                        {hours(time)}
                      </div>
                    )}
                  </td>
                  {role === "LIDER" && (
                    <td className="full">
                      {building_ ? (
                        <span className="pol-chip warn">Em obra</span>
                      ) : level >= max ? (
                        <span className="pol-muted pol-small">Nível máximo</span>
                      ) : reason ? (
                        <Blocked reason={reason}>
                          {(id) => (
                            <button type="button" className="pol-button" disabled aria-describedby={id}>
                              Construir nível {level + 1}
                            </button>
                          )}
                        </Blocked>
                      ) : (
                        <button
                          type="button"
                          className="pol-button accent"
                          disabled={busy}
                          aria-label={`Construir nível ${level + 1} de ${buildingLabel[building]}`}
                          onClick={async () => apply(await run(() => buildParty(api, worldId, party.id, building)))}
                        >
                          Construir nível {level + 1}
                        </button>
                      )}
                    </td>
                  )}
                </tr>
              );
            })}
          </tbody>
        </table>
        {role !== "LIDER" && <p className="pol-help">Só o líder constrói.</p>}
        <ErrorLine message={error} />
      </section>

      <section className="pol-well pol-rules-well" aria-label="Regras dos prédios">
        <div>
          <h4>Manutenção toda noite</h4>
          <p className="pol-figure pol-figure-small">{money.format(party.maintenancePerDay)}</p>
          <p className="pol-ink-2 pol-small">
            {rules
              ? `${percentOf(rules.partyMaintenancePermille * 10)} de ${money.format(party.invested)} investidos nos prédios. `
              : `Sobre ${money.format(party.invested)} investidos nos prédios. `}
            Sai do caixa na virada.
          </p>
        </div>
        <div>
          <h4>Se faltar caixa</h4>
          <p className="pol-ink-2 pol-small">
            A manutenção vira dívida. Enquanto ela existir, os bônus param, os salários não saem e nenhuma obra
            começa. Uma doação que cubra a dívida destrava tudo.
          </p>
        </div>
        {rules && (
          <div>
            <h4>Custo de cada nível</h4>
            <table className="pol-table pol-cost-table">
              <thead>
                <tr>
                  <th scope="col">Nível</th>
                  <th scope="col">Custo</th>
                  <th scope="col" className="num">
                    Obra
                  </th>
                </tr>
              </thead>
              <tbody>
                {rules.partyBuildingCosts.map((value, index) => (
                  <tr key={index}>
                    <td>{index + 1}</td>
                    <td>{money.format(value)}</td>
                    <td className="num pol-ink-2">{hours(rules.partyBuildingHours[index] ?? 0)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}
