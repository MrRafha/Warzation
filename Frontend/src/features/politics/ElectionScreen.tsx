import { useCallback } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { useDeadline, useNow } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { CandidacyView } from "./election/CandidacyView";
import { ResultView } from "./election/ResultView";
import { VotingView } from "./election/VotingView";
import { partyColors } from "./labels";
import { getPolitics } from "./politicsApi";
import type { PoliticsRules, PoliticsView } from "./types";
import { Deadline, shortTime } from "./ui";
import "../../styles/politics-election.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  onPolitics: (politics: PoliticsView) => void;
};

/**
 * Eleição do país (Docs/01, seções 8.1 e 8.4): em votação, as cédulas, a
 * parcial pelo Hamilton e a lista pública; com candidaturas abertas, quem
 * concorre; depois, o resultado da última eleição e a data da próxima.
 */
export function ElectionScreen({ api, worldId, me, rules, politics, onPolitics }: Props) {
  const now = useNow(30_000);
  const election = politics.election;
  const previous = politics.previous;
  const voting = election?.phase === "VOTACAO";
  const candidacyOpen =
    election?.phase === "CANDIDATURA" && Date.parse(election.candidacyAt) <= now;

  // Quando a votação abre ou fecha, o servidor decide: pede a política de novo.
  const reload = useCallback(() => {
    getPolitics(api, worldId, politics.countryId)
      .then(onPolitics)
      .catch(() => undefined);
  }, [api, worldId, politics.countryId, onPolitics]);
  useDeadline(election ? (voting ? election.votingEndsAt : election.votingStartsAt) : null, reload);

  const ids = [election, previous]
    .flatMap((item) => (item ? [...item.presidential, ...item.parliamentary] : []))
    .map((candidate) => candidate.partyId)
    .concat(politics.parliament?.parties.map((bench) => bench.partyId) ?? []);
  const colors = partyColors(ids, me.party?.id);

  if (election && voting) {
    return (
      <VotingView
        api={api}
        worldId={worldId}
        me={me}
        rules={rules}
        politics={politics}
        election={election}
        colors={colors}
        onPolitics={onPolitics}
      />
    );
  }

  const next = election && !candidacyOpen ? election : null;
  return (
    <div className="pol-el-screen">
      {politics.governmentForm === "DITADURA" && (
        <section className="pol-well warn" aria-labelledby="pol-el-ditadura">
          <h2 id="pol-el-ditadura">Eleições suspensas</h2>
          <p>Na ditadura não há eleição. Ela volta quando o ditador declarar a república: as candidaturas abrem na hora.</p>
        </section>
      )}
      {election && candidacyOpen && (
        <CandidacyView me={me} rules={rules} politics={politics} election={election} colors={colors} />
      )}
      {previous ? (
        <ResultView me={me} rules={rules} politics={politics} previous={previous} next={next} colors={colors} />
      ) : next ? (
        <section className="pol-section" aria-labelledby="pol-el-prox-only">
          <h2 id="pol-el-prox-only">Eleição</h2>
          <p className="pol-ink-2">Nenhuma eleição encerrada ainda.</p>
          <dl className="pol-el-pairs">
            <dt>Candidaturas</dt>
            <dd>{shortTime(next.candidacyAt)}</dd>
            <dt>Votação</dt>
            <dd>
              {shortTime(next.votingStartsAt)} até {shortTime(next.votingEndsAt)}
            </dd>
          </dl>
          <p>
            <Deadline at={next.candidacyAt} prefix="Candidaturas abrem em" doneLabel="Candidaturas abertas" />
          </p>
        </section>
      ) : (
        !election && (
          <section className="pol-section" aria-labelledby="pol-el-none">
            <h2 id="pol-el-none">Eleição</h2>
            <p className="pol-muted">Nenhuma eleição marcada neste país ainda.</p>
          </section>
        )
      )}
    </div>
  );
}
