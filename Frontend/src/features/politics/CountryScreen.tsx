import { useEffect, useMemo, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { factoryLabel } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { AppointRow } from "./country/AppointRow";
import { CrownSection } from "./country/CrownSection";
import { VisasSection } from "./country/VisasSection";
import { CABINET, cabinetLabel, governmentLabel, isParliamentary, rulerOf } from "./labels";
import type { PoliticsSection } from "./PoliticsTab";
import { answerAcademic, appointGovernor, appointMinister, getCitizens } from "./politicsApi";
import type { CabinetRole, Citizen, PoliticsRules, PoliticsView, VoteResult } from "./types";
import { Deadline, shortTime } from "./ui";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  politics: PoliticsView;
  onPolitics: (politics: PoliticsView) => void;
  onSection: (section: PoliticsSection) => void;
  rules?: PoliticsRules | null;
};

/**
 * País: forma de governo, chefe de Estado, gabinete, governadores e impostos
 * (Docs/01, seções 8.1 e 8.6). O chefe de Estado nomeia os ministros; ele ou o
 * ministro do Interior, os governadores; ele ou o da Educação aprova a carreira
 * acadêmica.
 */
export function CountryScreen({ api, worldId, me, politics, onPolitics, onSection, rules = null }: Props) {
  const election = politics.election;
  const filled = CABINET.filter((role) => politics.cabinet[role]).length;
  const seats = politics.parliament?.seats ?? 0;
  const parliamentary = isParliamentary(politics.governmentForm);
  const isHead = politics.head?.accountId === me.accountId;
  const isPrimeMinister = politics.primeMinister?.accountId === me.accountId;
  // Quem exerce os poderes do chefe de Estado: o primeiro-ministro no parlamentarismo e na monarquia.
  const isRuler = rulerOf(politics)?.accountId === me.accountId;
  const isInterior = politics.cabinet.INTERIOR?.accountId === me.accountId;
  // No parlamentarismo, o presidente nomeia só o Ministro do Interior; o primeiro-ministro, os demais.
  const appoints = (role: CabinetRole) =>
    politics.governmentForm === "REPUBLICA_PARLAMENTARISTA" && role === "INTERIOR" ? isHead : isRuler;
  const appointsSome = CABINET.some(appoints);
  const canAppoint = isRuler || isInterior;
  const kingdom = politics.governmentForm === "MONARQUIA_CONSTITUCIONAL";
  const crown = kingdom && (isHead || politics.monarchy?.regent?.accountId === me.accountId);
  const needsCitizens = canAppoint || appointsSome || crown;
  const { busy, error, run } = useCommand();
  const [citizens, setCitizens] = useState<Citizen[]>([]);

  useEffect(() => {
    if (!needsCitizens) {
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
  }, [api, worldId, politics.countryId, needsCitizens]);

  // Um cargo de gabinete por pessoa, e o chefe de Estado já tem o dele.
  const inCabinet = useMemo(() => {
    const taken = new Map<string, string>();
    if (politics.head) {
      taken.set(politics.head.accountId, kingdom ? "monarca" : parliamentary ? "presidente" : "chefe de Estado");
    }
    if (politics.primeMinister) {
      taken.set(politics.primeMinister.accountId, "primeiro-ministro");
    }
    [politics.monarchy?.heir1, politics.monarchy?.heir2].forEach(
      (heir) => heir && taken.set(heir.accountId, "herdeiro"),
    );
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
            {politics.happiness && (
              <div>
                <dt>Felicidade do povo</dt>
                <dd>{politics.happiness.value} de 100</dd>
              </div>
            )}
            <div>
              <dt>
                {kingdom
                  ? "Monarca"
                  : politics.governmentForm === "DITADURA"
                    ? "Ditador"
                    : parliamentary
                      ? "Presidente"
                      : "Chefe de Estado"}
              </dt>
              <dd>{politics.head ? (isHead ? `${politics.head.name} (você)` : politics.head.name) : "Vago"}</dd>
            </div>
            {parliamentary && (
              <div>
                <dt>Primeiro-ministro</dt>
                <dd>
                  {politics.primeMinister
                    ? isPrimeMinister
                      ? `${politics.primeMinister.name} (você)`
                      : politics.primeMinister.name
                    : "Vago"}
                </dd>
              </div>
            )}
            {politics.formLockedUntil && Date.parse(politics.formLockedUntil) > Date.now() && (
              <div>
                <dt>Nova troca de forma</dt>
                <dd>
                  <Deadline at={politics.formLockedUntil} prefix="libera em" />
                </dd>
              </div>
            )}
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

        <CrownSection
          api={api}
          worldId={worldId}
          myAccountId={me.accountId}
          politics={politics}
          rules={rules}
          citizens={citizens}
          busy={busy}
          apply={(action) => void apply(action)}
        />

        {election && (
          <section className="pol-well" aria-labelledby="pais-eleicao">
            <h3 id="pais-eleicao">{election.phase === "VOTACAO" ? "Eleição em votação" : "Próxima eleição"}</h3>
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
        <nav className="pol-shortcuts" aria-label="Atalhos do país">
          <button type="button" className="pol-button" onClick={() => onSection("parlamento")}>
            Parlamento
          </button>
          <button type="button" className="pol-button" onClick={() => onSection("diplomacia")}>
            Diplomacia
          </button>
          <button type="button" className="pol-button" onClick={() => onSection("eleicao")}>
            Eleições
          </button>
          <button type="button" className="pol-button" onClick={() => onSection("partido")}>
            Partidos
          </button>
        </nav>
        <section className="pol-section" aria-labelledby="pais-gabinete">
          <div className="pol-section-head">
            <h3 id="pais-gabinete">Gabinete</h3>
            <span className="pol-muted pol-small">
              {filled} de {CABINET.length} ministérios ocupados
            </span>
          </div>
          <ul className="pol-list" aria-label="Ministérios">
            {CABINET.map((role) => {
              const minister = politics.cabinet[role];
              return appoints(role) ? (
                <AppointRow
                  key={role}
                  label={cabinetLabel[role]}
                  current={minister ?? null}
                  citizens={citizens}
                  unavailable={inCabinet}
                  busy={busy}
                  onSave={(accountId) =>
                    void apply(() => appointMinister(api, worldId, politics.countryId, role, accountId))
                  }
                />
              ) : (
                <li key={role}>
                  <span className="pol-grow">{cabinetLabel[role]}</span>
                  <span className={minister ? undefined : "pol-muted"}>
                    {minister
                      ? minister.accountId === me.accountId
                        ? `${minister.name} (você)`
                        : minister.name
                      : "Vago"}
                  </span>
                </li>
              );
            })}
          </ul>
          {appointsSome && (
            <p className="pol-help">
              {isPrimeMinister
                ? politics.governmentForm === "REPUBLICA_PARLAMENTARISTA"
                  ? "Você é o primeiro-ministro: escolha os ministros. O do Interior é escolha do presidente."
                  : "Você é o primeiro-ministro: escolha um cidadão do país para cada ministério."
                : parliamentary
                  ? "No parlamentarismo, o presidente nomeia e demite o Ministro do Interior."
                  : "Você é o chefe de Estado: escolha um cidadão do país para cada ministério."}
            </p>
          )}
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
                        void apply(() =>
                          answerAcademic(api, worldId, politics.countryId, request.player.accountId, true),
                        )
                      }
                    >
                      Aprovar
                    </button>
                    <button
                      type="button"
                      className="pol-button danger"
                      disabled={busy}
                      onClick={() =>
                        void apply(() =>
                          answerAcademic(api, worldId, politics.countryId, request.player.accountId, false),
                        )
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

        <VisasSection api={api} worldId={worldId} countryId={politics.countryId} />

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
