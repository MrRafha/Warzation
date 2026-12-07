import type { PlayerView } from "../../world/types";
import { Hemicycle } from "../parliament/Hemicycle";
import { CABINET } from "../labels";
import type { ElectionView, PoliticsRules, PoliticsView } from "../types";
import { Deadline, PartyTag, shortTime } from "../ui";
import { hamilton } from "./hamilton";
import { InfoIcon, QuotaTable, SeatBar, distinctVoters, int, pct, plural, quotaSentence, validTotal, type QuotaRow } from "./shared";

type Props = {
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  previous: ElectionView;
  /** Próxima eleição, quando as candidaturas ainda não abriram. */
  next: ElectionView | null;
  colors: Map<string, string>;
};

/** Resultado da última eleição: presidente, barras, Hamilton e cadeiras. */
export function ResultView({ me, rules, politics, previous, next, colors }: Props) {
  const president = previous.president;
  const winner = president
    ? previous.presidential.find((candidate) => candidate.candidate?.accountId === president.accountId)
    : undefined;
  const presTotal = validTotal(previous.presidential);
  const parlTotal = validTotal(previous.parliamentary);
  const voters = distinctVoters(previous.presidential, previous.parliamentary);
  const isHead = president !== null && politics.head?.accountId === president.accountId;
  const vacantMinistries = CABINET.filter((role) => !politics.cabinet[role]).length;

  let subtitle: string;
  if (!president) {
    subtitle = politics.head
      ? `Sem votos válidos para presidente, ${politics.head.name} continua chefe de Estado`
      : "Sem votos válidos para presidente; o cargo de chefe de Estado está vago";
  } else if (isHead) {
    subtitle =
      president.accountId === me.accountId
        ? `Você é o chefe de Estado do país`
        : `Chefe de Estado do país`;
  } else {
    subtitle = politics.head
      ? `Eleito presidente; hoje o chefe de Estado é ${politics.head.name}`
      : "Eleito presidente; hoje o cargo de chefe de Estado está vago";
  }

  // Hamilton com as candidaturas que contam; as cadeiras são as do servidor.
  const counted = previous.parliamentary.filter((candidate) => candidate.valid);
  const quota = hamilton(
    counted.map((candidate) => ({ partyId: candidate.partyId, votes: candidate.votes })),
    previous.seats,
  );
  const benches = politics.parliament?.parties ?? [];
  const rows: QuotaRow[] = previous.parliamentary.map((candidate) => {
    const index = counted.indexOf(candidate);
    const computed = index >= 0 ? quota.rows[index] : null;
    const seats = candidate.valid ? (candidate.seats ?? computed?.seats ?? 0) : 0;
    const bench = benches.find((item) => item.partyId === candidate.partyId);
    return {
      partyId: candidate.partyId,
      partyName: candidate.partyName,
      votes: candidate.votes,
      quota: computed ? computed.quota : null,
      remainder: computed ? computed.remainder : null,
      seats,
      extra: computed !== null && seats > computed.whole,
      invalid: !candidate.valid,
      occupied: bench ? { filled: bench.seats - bench.vacant, vacant: bench.vacant } : undefined,
    };
  });
  const withOccupied = benches.length > 0;
  const vacantBenches = benches.filter((bench) => bench.vacant > 0);
  const shares = withOccupied
    ? benches.map((bench) => ({ partyId: bench.partyId, partyName: bench.partyName, seats: bench.seats - bench.vacant }))
    : rows.map((row) => ({ partyId: row.partyId, partyName: row.partyName, seats: row.seats }));
  const vacant = benches.reduce((sum, bench) => sum + bench.vacant, 0);
  const seatTotal = withOccupied ? (politics.parliament?.seats ?? previous.seats) : previous.seats;
  const maxVotes = Math.max(1, ...previous.presidential.map((candidate) => candidate.votes));

  return (
    <div className="pol-layout pol-el-result">
      <div className="pol-column pol-el-result-aside">
        <div className="pol-el-stackgap">
          <h2>{president ? president.name : "Ninguém eleito presidente"}</h2>
          <p className={isHead && president?.accountId === me.accountId ? "pol-el-accent" : "pol-ink-2"}>{subtitle}</p>
          <dl className="pol-el-pairs">
            {winner && (
              <>
                <dt>Partido</dt>
                <dd>
                  <PartyTag color={colors.get(winner.partyId)}>{winner.partyName}</PartyTag>
                </dd>
                <dt>Votos</dt>
                <dd>
                  {int(winner.votes)} de {int(presTotal)}, {pct(winner.votes, presTotal)}
                </dd>
              </>
            )}
            <dt>Encerrada</dt>
            <dd>{shortTime(previous.votingEndsAt)}</dd>
            <dt>Votaram</dt>
            <dd>{plural(voters.length, "eleitor", "eleitores")}</dd>
          </dl>
        </div>

        {isHead && politics.governmentForm === "REPUBLICA" && vacantMinistries > 0 && (
          <section className="pol-well warn" aria-labelledby="pol-el-min">
            <h3 id="pol-el-min">
              {vacantMinistries === CABINET.length
                ? `Os ${CABINET.length} ministérios estão vagos`
                : `${vacantMinistries} de ${CABINET.length} ministérios estão vagos`}
            </h3>
            <p className="pol-ink-2 pol-small">O chefe de Estado nomeia os ministros; os cargos esperam nomeação.</p>
          </section>
        )}

        {next && (
          <section className="pol-section pol-el-next" aria-labelledby="pol-el-prox">
            <h3 id="pol-el-prox" className="pol-el-h-small">
              Próxima eleição
            </h3>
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
        )}
      </div>

      <div className="pol-column pol-el-result-main">
        <section className="pol-section" aria-labelledby="pol-el-pres">
          <div className="pol-section-head">
            <h3 id="pol-el-pres">Presidente</h3>
            <span className="pol-help">{plural(presTotal, "voto", "votos")}. O mais votado vence.</span>
          </div>
          {previous.presidential.length === 0 ? (
            <p className="pol-muted">
              {politics.governmentForm === "MONARQUIA_CONSTITUCIONAL"
                ? "Na monarquia só há eleição parlamentar: o monarca é vitalício."
                : "Nenhum candidato concorreu."}
            </p>
          ) : (
            <div className="pol-table-wrap">
              <table className="pol-table pol-el-bars" aria-label="Resultado para presidente">
                <thead>
                  <tr>
                    <th scope="col">Candidato</th>
                    <th scope="col">
                      <span className="pol-el-sr">Proporção</span>
                    </th>
                    <th scope="col" className="num">
                      Votos
                    </th>
                    <th scope="col" className="num">
                      %
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {previous.presidential.map((candidate) => {
                    const won = president !== null && candidate.candidate?.accountId === president.accountId;
                    const name = candidate.candidate?.name ?? "Sem candidato";
                    return (
                      <tr key={candidate.partyId} className={candidate.valid ? undefined : "pol-el-invalid"}>
                        <th scope="row">
                          <span className="pol-el-strong">{candidate.valid ? name : <s>{name}</s>}</span>{" "}
                          {won && <span className="pol-chip accent">eleito</span>}
                          <span className="pol-small pol-muted pol-el-block">
                            <PartyTag color={colors.get(candidate.partyId)}>{candidate.partyName}</PartyTag>
                          </span>
                          {!candidate.valid && (
                            <span className="pol-help pol-el-block">Caiu no fim da votação, os votos não contam</span>
                          )}
                        </th>
                        <td aria-hidden="true" className="pol-el-barcell">
                          <span className="pol-track tall">
                            <span
                              style={{
                                width: `${(candidate.votes * 100) / maxVotes}%`,
                                background: candidate.valid ? colors.get(candidate.partyId) : "var(--pol-raised-2)",
                              }}
                            />
                          </span>
                        </td>
                        <td className="num pol-el-strong">{candidate.valid ? int(candidate.votes) : <s>{int(candidate.votes)}</s>}</td>
                        <td className="num pol-ink-2">{candidate.valid ? pct(candidate.votes, presTotal) : ""}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="pol-section" aria-labelledby="pol-el-parl">
          <div className="pol-section-head">
            <h3 id="pol-el-parl">Parlamento, {previous.seats} cadeiras</h3>
            <span className="pol-help">{plural(parlTotal, "voto", "votos")} em partido, divididos pelo método Hamilton</span>
          </div>
          {parlTotal === 0 ? (
            <p className="pol-muted">Sem votos válidos para o parlamento; o parlamento anterior continua.</p>
          ) : (
            <>
              <QuotaTable
                label="Resultado pelo método Hamilton"
                rows={rows}
                total={parlTotal}
                seats={previous.seats}
                colors={colors}
                withOccupied={withOccupied}
              />
              <p className="pol-ink-2">{quotaSentence(rows, parlTotal, previous.seats)}</p>
            </>
          )}
          {vacantBenches.map((bench) => (
            <p key={bench.partyId} className="pol-el-note">
              <InfoIcon />
              <span>
                {bench.partyName} tem {plural(bench.seats, "cadeira", "cadeiras")}, mas faltaram membros cidadãos com
                nível {rules ? `${rules.seatLevel} ou mais` : "suficiente"}: só {int(bench.seats - bench.vacant)}{" "}
                {bench.seats - bench.vacant === 1 ? "ocupa" : "ocupam"} cadeira.{" "}
                {bench.vacant === 1 ? "A que falta fica vaga" : `As ${int(bench.vacant)} que faltam ficam vagas`} até
                outro membro cidadão do partido chegar ao nível.
              </span>
            </p>
          ))}
          {benches.length > 0 ? (
            <Hemicycle
              benches={benches.map((bench) => ({
                partyId: bench.partyId,
                label: bench.partyName,
                seats: bench.seats,
                filled: bench.seats - bench.vacant,
              }))}
              colors={colors}
              mySeatPartyId={
                benches.find((bench) => bench.deputies.some((deputy) => deputy.accountId === me.accountId))?.partyId ??
                null
              }
            />
          ) : (withOccupied || parlTotal > 0) && (
            <SeatBar
              shares={shares}
              vacant={vacant}
              total={seatTotal}
              colors={colors}
              label={`Parlamento de ${seatTotal} cadeiras`}
            />
          )}
        </section>
      </div>
    </div>
  );
}
