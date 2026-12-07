import type { PlayerView } from "../../world/types";
import type { ElectionView, PoliticsRules, PoliticsView } from "../types";
import { Deadline, PartyTag, shortTime } from "../ui";
import { voteBlock } from "./VotingView";

type Props = {
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  election: ElectionView;
  colors: Map<string, string>;
};

/** Candidaturas abertas: quando a votação começa e quem concorre. Ainda sem voto. */
export function CandidacyView({ me, rules, politics, election, colors }: Props) {
  const block = voteBlock(me, politics, rules);
  const parliamentary = politics.governmentForm === "REPUBLICA_PARLAMENTARISTA";
  return (
    <div className="pol-layout">
      <div className="pol-column">
        <div>
          <h2>Eleição</h2>
          <p className="pol-ink-2 pol-small">Candidaturas abertas; presidente e parlamento, no mesmo dia</p>
        </div>
        <section className="pol-well" aria-labelledby="pol-el-abre">
          <div>
            <h3 id="pol-el-abre" className="pol-el-label">
              A votação abre em
            </h3>
            <p className="pol-figure pol-el-countdown">
              <Deadline at={election.votingStartsAt} doneLabel="abrindo" />
            </p>
            <p className="pol-ink-2 pol-small">
              Às {shortTime(election.votingStartsAt)}, até {shortTime(election.votingEndsAt)}
            </p>
          </div>
          <dl className="pol-facts">
            {rules && (
              <div>
                <dt>Quem vota</dt>
                <dd>
                  Cidadão do país com nível {rules.voteLevel} ou mais
                </dd>
              </div>
            )}
            <div>
              <dt>Você</dt>
              <dd className={block ? "pol-el-warn" : undefined}>{block ?? "Pode votar quando a votação abrir"}</dd>
            </div>
          </dl>
        </section>
      </div>

      <div className="pol-column">
        <section className="pol-section" aria-labelledby="pol-el-cand-pres">
          <div>
            <h3 id="pol-el-cand-pres">Candidatos a presidente</h3>
            <p className="pol-help">
              {parliamentary
                ? "No parlamentarismo, o presidente é simbólico: o candidato é o vice de cada partido (sem vice, o membro de maior nível), nunca o líder nem o primeiro-ministro. A lista congela quando a votação abre."
                : "O candidato é o líder de cada partido. A lista congela quando a votação abre."}
            </p>
          </div>
          {election.presidential.length === 0 ? (
            <p className="pol-muted">
              {politics.governmentForm === "MONARQUIA_CONSTITUCIONAL"
                ? "Na monarquia só há eleição parlamentar: o monarca é vitalício."
                : "Nenhum partido com sede no país concorre ainda."}
            </p>
          ) : (
            <ul className="pol-list" aria-labelledby="pol-el-cand-pres">
              {election.presidential.map((candidate) => (
                <li key={candidate.partyId}>
                  <span className="pol-grow pol-el-choice-body">
                    <span className="pol-el-strong">{candidate.candidate?.name ?? "Sem candidato"}</span>
                    <span className="pol-small pol-muted">
                      <PartyTag color={colors.get(candidate.partyId)}>{candidate.partyName}</PartyTag>
                    </span>
                  </span>
                  {!candidate.candidate && (
                    <span className="pol-help">
                      {parliamentary ? "O partido não tem quem possa concorrer" : "O partido não tem líder cidadão do país"}
                    </span>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="pol-section" aria-labelledby="pol-el-cand-parl">
          <div>
            <h3 id="pol-el-cand-parl">Partidos no parlamento</h3>
            <p className="pol-help">Os partidos com sede no país dividem as {election.seats} cadeiras pelo voto.</p>
          </div>
          {election.parliamentary.length === 0 ? (
            <p className="pol-muted">Nenhum partido com sede no país concorre ainda.</p>
          ) : (
            <ul className="pol-list" aria-labelledby="pol-el-cand-parl">
              {election.parliamentary.map((candidate) => (
                <li key={candidate.partyId}>
                  <PartyTag color={colors.get(candidate.partyId)}>{candidate.partyName}</PartyTag>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
