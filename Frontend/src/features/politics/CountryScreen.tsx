import { factoryLabel } from "../economy/format";
import type { PlayerView } from "../world/types";
import { CABINET, cabinetLabel, governmentLabel } from "./labels";
import type { PoliticsSection } from "./PoliticsTab";
import type { PoliticsView } from "./types";
import { Deadline } from "./ui";

type Props = {
  me: PlayerView;
  politics: PoliticsView;
  onSection: (section: PoliticsSection) => void;
};

/** País: forma de governo, chefe de Estado, gabinete, governadores e impostos (Docs/01, seções 8.1 e 8.6). */
export function CountryScreen({ me, politics, onSection }: Props) {
  const election = politics.election;
  const filled = CABINET.filter((role) => politics.cabinet[role]).length;
  const seats = politics.parliament?.seats ?? 0;
  const isHead = politics.head?.accountId === me.accountId;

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
        </section>

        <section className="pol-section" aria-labelledby="pais-governadores">
          <h3 id="pais-governadores">Governadores</h3>
          {politics.governors.length === 0 ? (
            <p className="pol-muted">O país não tem províncias.</p>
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
