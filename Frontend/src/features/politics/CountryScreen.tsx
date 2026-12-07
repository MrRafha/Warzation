import { useEffect, useMemo, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { factoryLabel } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { AppointRow } from "./country/AppointRow";
import { CABINET, cabinetLabel, governmentLabel } from "./labels";
import type { PoliticsSection } from "./PoliticsTab";
import { answerAcademic, appointGovernor, appointMinister, getCitizens } from "./politicsApi";
import type { Citizen, PoliticsView, VoteResult } from "./types";
import { Deadline, shortTime } from "./ui";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  politics: PoliticsView;
  onPolitics: (politics: PoliticsView) => void;
  onSection: (section: PoliticsSection) => void;
};

/**
 * País: forma de governo, chefe de Estado, gabinete, governadores e impostos
 * (Docs/01, seções 8.1 e 8.6). O chefe de Estado nomeia os ministros; ele ou o
 * ministro do Interior, os governadores; ele ou o da Educação aprova a carreira
 * acadêmica.
 */
export function CountryScreen({ api, worldId, me, politics, onPolitics, onSection }: Props) {
  const election = politics.election;
  const filled = CABINET.filter((role) => politics.cabinet[role]).length;
  const seats = politics.parliament?.seats ?? 0;
  const isHead = politics.head?.accountId === me.accountId;
  const isInterior = politics.cabinet.INTERIOR?.accountId === me.accountId;
  const canAppoint = isHead || isInterior;
  const { busy, error, run } = useCommand();
  const [citizens, setCitizens] = useState<Citizen[]>([]);

  useEffect(() => {
    if (!canAppoint) {
      return;
    }
    let active = true;
    getCitizens(api, worldId, politics.countryId).then(
      (list) => active && setCitizens(list),
      () => active && setCitizens([]),
    );
    return () => {
      active = false;
    };
  }, [api, worldId, politics.countryId, canAppoint]);

  // Um cargo de gabinete por pessoa, e o chefe de Estado já tem o dele.
  const inCabinet = useMemo(() => {
    const taken = new Map<string, string>();
    if (politics.head) {
      taken.set(politics.head.accountId, "chefe de Estado");
    }
    CABINET.forEach((role) => {
      const minister = politics.cabinet[role];
      if (minister) {
        taken.set(minister.accountId, `ministro de ${cabinetLabel[role]}`);
      }
    });
    return taken;
  }, [politics]);

  async function apply(action: () => Promise<VoteResult>) {
    const result = await run(action);
    if (result) {
      onPolitics(result.politics);
    }
  }

  return (
    <div className="pol-layout">
      <div className="pol-column">
        <section className="pol-section" aria-labelledby="pais-titulo">
          <h2 id="pais-titulo">{politics.countryName}</h2>
          <dl className="pol-facts">
            <div>
              <dt>Forma de governo</dt>
              <dd>{governmentLabel[politics.governmentForm]}</dd>
            </div>
            <div>
              <dt>Chefe de Estado</dt>
              <dd>{politics.head ? (isHead ? `${politics.head.name} (você)` : politics.head.name) : "Vago"}</dd>
            </div>
            <div>
              <dt>Parlamento</dt>
              <dd>{seats > 0 ? `${seats} cadeiras` : "Ainda não eleito"}</dd>
            </div>
            {politics.parliamentSize !== seats && (
              <div>
                <dt>Na próxima eleição</dt>
                <dd>{politics.parliamentSize} cadeiras</dd>
              </div>
            )}
          </dl>
        </section>

        {election && (
          <section className="pol-well" aria-labelledby="pais-eleicao">
            <h3 id="pais-eleicao">
              {election.phase === "VOTACAO" ? "Eleição em votação" : "Próxima eleição"}
            </h3>
            <p>
              {election.phase === "VOTACAO" ? (
                <Deadline at={election.votingEndsAt} prefix="fecha em" />
              ) : election.phase === "CANDIDATURA" ? (
                <Deadline at={election.votingStartsAt} prefix="votação abre em" />
              ) : (
                <Deadline at={election.candidacyAt} prefix="candidaturas em" />
              )}
            </p>
            <div className="pol-actions">
              <button type="button" className="pol-button accent" onClick={() => onSection("eleicao")}>
                Ver eleição
              </button>
            </div>
          </section>
        )}
      </div>

      <div className="pol-column">
        <section className="pol-section" aria-labelledby="pais-gabinete">
          <div className="pol-section-head">
            <h3 id="pais-gabinete">Gabinete</h3>
            <span className="pol-muted pol-small">
              {filled} de {CABINET.length} ministérios ocupados
            </span>
          </div>
          {isHead ? (
            <ul className="pol-list" aria-label="Ministérios">
              {CABINET.map((role) => (
                <AppointRow
                  key={role}
                  label={cabinetLabel[role]}
                  current={politics.cabinet[role] ?? null}
                  citizens={citizens}
                  unavailable={inCabinet}
                  busy={busy}
                  onSave={(accountId) =>
                    void apply(() => appointMinister(api, worldId, politics.countryId, role, accountId))
                  }
                />
              ))}
            </ul>
          ) : (
            <ul className="pol-list" aria-label="Ministérios">
              {CABINET.map((role) => {
                const minister = politics.cabinet[role];
                return (
                  <li key={role}>
                    <span className="pol-grow">{cabinetLabel[role]}</span>
                    <span className={minister ? undefined : "pol-muted"}>
                      {minister ? (minister.accountId === me.accountId ? `${minister.name} (você)` : minister.name) : "Vago"}
                    </span>
                  </li>
                );
              })}
            </ul>
          )}
          {isHead && <p className="pol-help">Você é o chefe de Estado: escolha um cidadão do país para cada ministério.</p>}
        </section>

        <section className="pol-section" aria-labelledby="pais-governadores">
          <h3 id="pais-governadores">Governadores</h3>
          {politics.governors.length === 0 ? (
            <p className="pol-muted">O país não tem províncias.</p>
          ) : canAppoint ? (
            <ul className="pol-list" aria-label="Governadores">
              {politics.governors.map((item) => (
                <AppointRow
                  key={item.provinceId}
                  label={item.provinceName}
                  current={item.governor}
                  citizens={citizens}
                  unavailable={new Map()}
                  busy={busy}
                  onSave={(accountId) =>
                    void apply(() => appointGovernor(api, worldId, politics.countryId, item.provinceId, accountId))
                  }
                />
              ))}
            </ul>
          ) : (
            <ul className="pol-list" aria-label="Governadores">
              {politics.governors.map((item) => (
                <li key={item.provinceId}>
                  <span className="pol-grow">{item.provinceName}</span>
                  <span className={item.governor ? undefined : "pol-muted"}>{item.governor?.name ?? "Vago"}</span>
                </li>
              ))}
            </ul>
          )}
        </section>

        <ErrorLine message={error} />

        {politics.academicRequests.length > 0 && (
          <section className="pol-well" aria-labelledby="pais-academica">
            <h3 id="pais-academica">Pedidos de carreira acadêmica</h3>
            <ul className="pol-list" aria-label="Pedidos de carreira acadêmica">
              {politics.academicRequests.map((request) => (
                <li key={request.player.accountId}>
                  <span className="pol-grow">
                    {request.player.name} quer estudar em {request.provinceName}
                    <span className="pol-muted pol-small">, pedido em {shortTime(request.requestedAt)}</span>
                  </span>
                  <span className="pol-actions">
                    <button
                      type="button"
                      className="pol-button accent"
                      disabled={busy}
                      onClick={() =>
                        void apply(() => answerAcademic(api, worldId, politics.countryId, request.player.accountId, true))
                      }
                    >
                      Aprovar
                    </button>
                    <button
                      type="button"
                      className="pol-button danger"
                      disabled={busy}
                      onClick={() =>
                        void apply(() => answerAcademic(api, worldId, politics.countryId, request.player.accountId, false))
                      }
                    >
                      Recusar
                    </button>
                  </span>
                </li>
              ))}
            </ul>
          </section>
        )}

        <section className="pol-section" aria-labelledby="pais-impostos">
          <div className="pol-section-head">
            <h3 id="pais-impostos">Impostos</h3>
            <button type="button" className="pol-button ghost" onClick={() => onSection("parlamento")}>
              Mudam por lei no parlamento
            </button>
          </div>
          <div className="pol-table-wrap">
            <table className="pol-table">
              <thead>
                <tr>
                  <th scope="col">Fábrica</th>
                  <th scope="col" className="num">
                    Imposto
                  </th>
                </tr>
              </thead>
              <tbody>
                {Object.entries(politics.taxes).map(([type, percent]) => (
                  <tr key={type}>
                    <td>{factoryLabel[type] ?? type}</td>
                    <td className="num">{percent}%</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </div>
  );
}
