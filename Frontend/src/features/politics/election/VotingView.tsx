import { useState } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import type { PlayerView } from "../../world/types";
import { vote } from "../politicsApi";
import type { Candidate, ElectionKind, ElectionView, PoliticsRules, PoliticsView } from "../types";
import { Deadline, PartyTag, shortTime } from "../ui";
import { hamilton } from "./hamilton";
import {
  QuotaTable,
  SeatBar,
  WarnIcon,
  distinctVoters,
  int,
  pct,
  plural,
  quotaSentence,
  validTotal,
  type QuotaRow,
} from "./shared";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  election: ElectionView;
  colors: Map<string, string>;
  onPolitics: (politics: PoliticsView) => void;
};

const KINDS: ElectionKind[] = ["PRESIDENCIAL", "PARLAMENTAR"];

/** Por que o jogador não vota; nulo se pode. */
export function voteBlock(me: PlayerView, politics: PoliticsView, rules: PoliticsRules | null): string | null {
  if (me.citizenship.id !== politics.countryId) {
    return `Só cidadãos do país votam nesta eleição.`;
  }
  if (rules && me.level < rules.voteLevel) {
    return `Votar exige nível ${rules.voteLevel}; você está no ${me.level}.`;
  }
  return null;
}

/** Eleição em votação: prazo e participação, cédulas e parcial, lista pública. */
export function VotingView({ api, worldId, me, rules, politics, election, colors, onPolitics }: Props) {
  const { busy, error, run } = useCommand();
  const [picks, setPicks] = useState<Partial<Record<ElectionKind, string>>>({});
  const mine = politics.myVotes;
  const block = voteBlock(me, politics, rules);
  const voters = distinctVoters(election.presidential, election.parliamentary);
  const myLastVote = [...election.presidential, ...election.parliamentary]
    .flatMap((candidate) => candidate.voters)
    .filter((voter) => voter.accountId === me.accountId)
    .map((voter) => voter.at)
    .sort()
    .pop();
  const lists: Record<ElectionKind, Candidate[]> = {
    PRESIDENCIAL: election.presidential,
    PARLAMENTAR: election.parliamentary,
  };
  const nameOf = (kind: ElectionKind, partyId: string | undefined) => {
    const candidate = lists[kind].find((item) => item.partyId === partyId);
    if (!candidate) {
      return null;
    }
    return kind === "PRESIDENCIAL" ? (candidate.candidate?.name ?? candidate.partyName) : candidate.partyName;
  };
  const pending = KINDS.filter((kind) => !mine[kind] && picks[kind]);
  const votedBoth = KINDS.every((kind) => mine[kind]);

  async function confirm() {
    const ok = await run(async () => {
      for (const kind of pending) {
        const result = await vote(api, worldId, politics.countryId, kind, picks[kind] as string);
        onPolitics(result.politics);
      }
      return true;
    });
    if (ok) {
      setPicks({});
    }
  }

  let reason = "";
  if (block) {
    reason = block;
  } else if (pending.length === 0) {
    reason = KINDS.some((kind) => mine[kind])
      ? "Escolha na cédula que falta para confirmar."
      : "Escolha um candidato, um partido ou os dois para confirmar.";
  } else if (KINDS.some((kind) => !mine[kind] && !picks[kind])) {
    reason = "Dá para votar só numa cédula: a outra fica aberta até o fim da votação.";
  }

  let you: { text: string; tone: string };
  if (block) {
    you = { text: block, tone: "pol-el-warn" };
  } else if (votedBoth) {
    you = { text: "Já votou nas duas cédulas", tone: "pol-el-accent" };
  } else if (mine.PRESIDENCIAL) {
    you = { text: "Votou para presidente; falta o parlamento", tone: "" };
  } else if (mine.PARLAMENTAR) {
    you = { text: "Votou para o parlamento; falta presidente", tone: "" };
  } else {
    you = { text: `Nível ${me.level}, pode votar e ainda não votou`, tone: "" };
  }

  const presTotal = validTotal(election.presidential);
  const parlTotal = validTotal(election.parliamentary);
  const counted = election.parliamentary.filter((candidate) => candidate.valid);
  const partial = hamilton(
    counted.map((candidate) => ({ partyId: candidate.partyId, votes: candidate.votes })),
    election.seats,
  );
  const rows: QuotaRow[] = counted.map((candidate, index) => {
    const row = partial.rows[index];
    return {
      partyId: candidate.partyId,
      partyName: candidate.partyName,
      votes: candidate.votes,
      quota: row.quota,
      remainder: row.remainder,
      seats: row.seats,
      extra: row.extra,
      invalid: false,
    };
  });

  return (
    <div className="pol-layout pol-three">
      <div className="pol-column">
        <div>
          <h2>Eleição</h2>
          <p className="pol-ink-2 pol-small">Presidente e parlamento, no mesmo dia</p>
        </div>
        <section className="pol-well" aria-labelledby="pol-el-prazo">
          <div>
            <h3 id="pol-el-prazo" className="pol-el-label">
              A votação fecha em
            </h3>
            <p className="pol-figure pol-el-countdown">
              <Deadline at={election.votingEndsAt} />
            </p>
            <p className="pol-ink-2 pol-small">Às {shortTime(election.votingEndsAt)}</p>
          </div>
          <dl className="pol-facts">
            <div>
              <dt>Votaram até agora</dt>
              <dd>
                <strong>{int(voters.length)}</strong>
              </dd>
            </div>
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
              <dd className={you.tone}>{you.text}</dd>
            </div>
          </dl>
        </section>
        <dl className="pol-el-pairs">
          <dt>Candidatos</dt>
          <dd>
            {politics.governmentForm === "REPUBLICA_PARLAMENTARISTA"
              ? "Um por partido, o vice ou o membro de maior nível"
              : "Um por partido, o líder"}
          </dd>
          <dt>Voto</dt>
          <dd>Um por cédula, sem troca</dd>
          <dt>Abriu</dt>
          <dd>{shortTime(election.votingStartsAt)}</dd>
        </dl>
      </div>

      <div className="pol-column pol-el-main">
        <div className="pol-el-ballots">
          {politics.governmentForm === "MONARQUIA_CONSTITUCIONAL" && election.presidential.length === 0 ? (
            <p className="pol-muted">Na monarquia só há eleição parlamentar: o monarca é vitalício.</p>
          ) : (
          <Ballot
            kind="PRESIDENCIAL"
            title="Presidente"
            help="O mais votado vence. Empate vai a sorteio."
            candidates={election.presidential}
            total={presTotal}
            colors={colors}
            mine={mine.PRESIDENCIAL}
            pick={picks.PRESIDENCIAL}
            disabled={block !== null || busy}
            onPick={(partyId) => setPicks((current) => ({ ...current, PRESIDENCIAL: partyId }))}
          />
          )}
          <Ballot
            kind="PARLAMENTAR"
            title="Parlamento"
            help={`Voto no partido. Ele divide as ${election.seats} cadeiras.`}
            candidates={election.parliamentary}
            total={parlTotal}
            colors={colors}
            mine={mine.PARLAMENTAR}
            pick={picks.PARLAMENTAR}
            disabled={block !== null || busy}
            onPick={(partyId) => setPicks((current) => ({ ...current, PARLAMENTAR: partyId }))}
          />
        </div>

        {votedBoth ? (
          <section className="pol-well accent pol-el-done" role="status" aria-labelledby="pol-el-votou">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M5 12l5 5 9-10" />
            </svg>
            <div className="pol-el-stackgap">
              <h3 id="pol-el-votou">Você votou{myLastVote ? ` às ${timeOf(myLastVote)}` : ""}</h3>
              <p>
                Presidente: <strong>{nameOf("PRESIDENCIAL", mine.PRESIDENCIAL)}</strong>. Parlamento:{" "}
                <strong>{nameOf("PARLAMENTAR", mine.PARLAMENTAR)}</strong>.
              </p>
              <p className="pol-ink-2 pol-small">
                O voto é definitivo e já aparece na lista pública. O resultado sai às {shortTime(election.votingEndsAt)}.
              </p>
            </div>
          </section>
        ) : (
          <section className="pol-well pol-el-confirm" aria-label="Confirmar os votos">
            <div>
              <div className="pol-muted pol-small">Seu voto para presidente</div>
              <PickName voted={nameOf("PRESIDENCIAL", mine.PRESIDENCIAL)} picked={nameOf("PRESIDENCIAL", picks.PRESIDENCIAL)} />
            </div>
            <div>
              <div className="pol-muted pol-small">Seu voto para o parlamento</div>
              <PickName voted={nameOf("PARLAMENTAR", mine.PARLAMENTAR)} picked={nameOf("PARLAMENTAR", picks.PARLAMENTAR)} />
            </div>
            <button
              type="button"
              className="pol-button primary"
              disabled={busy || block !== null || pending.length === 0}
              aria-describedby="pol-el-aviso pol-el-motivo"
              onClick={() => void confirm()}
            >
              {busy ? "Votando..." : "Confirmar os votos"}
            </button>
            <div className="pol-el-confirm-foot">
              <p id="pol-el-aviso" className="pol-el-warnline">
                <WarnIcon />O voto é definitivo e público: não dá para trocar, e seu nome entra na lista de quem votou em
                quem.
              </p>
              <p id="pol-el-motivo" className="pol-help">
                {reason}
              </p>
              <ErrorLine message={error} />
            </div>
          </section>
        )}

        <section className="pol-section" aria-labelledby="pol-el-parcial">
          <div className="pol-section-head">
            <h3 id="pol-el-parcial">Parcial das cadeiras</h3>
            <span className="pol-help">
              Com {plural(parlTotal, "voto", "votos")}. Muda até o fechamento.
            </span>
          </div>
          {parlTotal === 0 ? (
            <p className="pol-muted">Ninguém votou para o parlamento ainda.</p>
          ) : (
            <>
              <SeatBar
                shares={rows.map((row) => ({ partyId: row.partyId, partyName: row.partyName, seats: row.seats }))}
                vacant={0}
                total={election.seats}
                colors={colors}
                label={`Parcial de ${election.seats} cadeiras`}
              />
              <QuotaTable
                label="Parcial pelo método Hamilton"
                rows={rows}
                total={parlTotal}
                seats={election.seats}
                colors={colors}
                withOccupied={false}
              />
              <p className="pol-help">
                Parcial pelo método Hamilton, só com as candidaturas válidas. {quotaSentence(rows, parlTotal, election.seats)}
              </p>
            </>
          )}
        </section>
      </div>

      <PublicList election={election} colors={colors} me={me} />
    </div>
  );
}

function PickName({ voted, picked }: { voted: string | null; picked: string | null }) {
  if (voted) {
    return (
      <div className="pol-el-strong">
        {voted} <span className="pol-chip accent">seu voto</span>
      </div>
    );
  }
  return <div className={picked ? "pol-el-strong" : "pol-muted"}>{picked ?? "Ainda não escolhido"}</div>;
}

function Ballot({
  kind,
  title,
  help,
  candidates,
  total,
  colors,
  mine,
  pick,
  disabled,
  onPick,
}: {
  kind: ElectionKind;
  title: string;
  help: string;
  candidates: Candidate[];
  total: number;
  colors: Map<string, string>;
  mine: string | undefined;
  pick: string | undefined;
  disabled: boolean;
  onPick: (partyId: string) => void;
}) {
  const presidential = kind === "PRESIDENCIAL";
  const name = presidential ? "pol-el-pres" : "pol-el-parl";
  return (
    <fieldset className="pol-choices">
      <legend>{title}</legend>
      <p className="pol-help pol-el-legend-help">{help}</p>
      {mine && <p className="pol-help">Você já votou nesta cédula; o voto não muda.</p>}
      {candidates.length === 0 && <p className="pol-muted">Nenhuma candidatura.</p>}
      {candidates.map((candidate) => {
        const isMine = mine === candidate.partyId;
        const locked = disabled || mine !== undefined || !candidate.valid;
        return (
          <label key={candidate.partyId} className={`pol-choice${locked ? " pol-el-locked" : ""}`}>
            <input
              type="radio"
              name={name}
              value={candidate.partyId}
              checked={mine !== undefined ? isMine : pick === candidate.partyId}
              disabled={locked}
              onChange={() => onPick(candidate.partyId)}
            />
            <span className="pol-grow pol-el-choice-body">
              {presidential ? (
                <>
                  <span className="pol-el-strong">
                    {candidate.candidate?.name ?? "Sem candidato"}
                    {isMine && <span className="pol-chip accent">seu voto</span>}
                  </span>
                  <span className="pol-small pol-muted">
                    <PartyTag color={colors.get(candidate.partyId)}>{candidate.partyName}</PartyTag>
                  </span>
                  {!candidate.valid && (
                    <span className="pol-help">O partido não tem candidato; não recebe voto.</span>
                  )}
                </>
              ) : (
                <span className="pol-el-strong">
                  <PartyTag color={colors.get(candidate.partyId)}>{candidate.partyName}</PartyTag>
                  {isMine && <span className="pol-chip accent">seu voto</span>}
                </span>
              )}
            </span>
            <span className="pol-el-choice-count">
              <span>{plural(candidate.votes, "voto", "votos")}</span>
              {presidential && candidate.valid && <span className="pol-small pol-muted">{pct(candidate.votes, total)}</span>}
            </span>
          </label>
        );
      })}
    </fieldset>
  );
}

/** Hora local do voto: "07:18". */
function timeOf(iso: string): string {
  return new Intl.DateTimeFormat("pt-BR", { hour: "2-digit", minute: "2-digit" }).format(new Date(iso));
}

/** Quem votou em quem: uma linha por eleitor, com as duas cédulas. */
function PublicList({ election, colors, me }: { election: ElectionView; colors: Map<string, string>; me: PlayerView }) {
  type Ballots = { accountId: string; name: string; at: string; pres?: Candidate; parl?: Candidate };
  const byVoter = new Map<string, Ballots>();
  const add = (list: Candidate[], key: "pres" | "parl") =>
    list.forEach((candidate) =>
      candidate.voters.forEach((voter) => {
        const entry = byVoter.get(voter.accountId) ?? { accountId: voter.accountId, name: voter.name, at: voter.at };
        entry[key] = candidate;
        if (Date.parse(voter.at) > Date.parse(entry.at)) {
          entry.at = voter.at;
        }
        byVoter.set(voter.accountId, entry);
      }),
    );
  add(election.presidential, "pres");
  add(election.parliamentary, "parl");
  const rows = [...byVoter.values()].sort(
    (a, b) => Date.parse(b.at) - Date.parse(a.at) || a.name.localeCompare(b.name, "pt-BR"),
  );

  return (
    <section className="pol-section pol-el-public" aria-labelledby="pol-el-lista">
      <div>
        <h3 id="pol-el-lista">Quem votou em quem</h3>
        <p className="pol-help">Lista pública, do voto mais recente ao mais antigo</p>
      </div>
      {rows.length === 0 ? (
        <p className="pol-muted">Ninguém votou ainda.</p>
      ) : (
        <div className="pol-table-wrap">
          <table className="pol-table" aria-labelledby="pol-el-lista">
            <thead>
              <tr>
                <th scope="col">Eleitor</th>
                <th scope="col">Presidente</th>
                <th scope="col">Parlamento</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.accountId} className={row.accountId === me.accountId ? "pol-el-me" : undefined}>
                  <th scope="row" className="pol-el-strong">
                    {row.name}
                    {row.accountId === me.accountId && <span className="pol-muted">, você</span>}
                    <span className="pol-muted pol-small pol-el-when"> às {timeOf(row.at)}</span>
                  </th>
                  <td>
                    {row.pres ? (
                      <PartyTag color={colors.get(row.pres.partyId)}>
                        {row.pres.candidate?.name ?? row.pres.partyName}
                      </PartyTag>
                    ) : (
                      <span className="pol-muted">não votou</span>
                    )}
                  </td>
                  <td>
                    {row.parl ? (
                      <PartyTag color={colors.get(row.parl.partyId)}>{row.parl.partyName}</PartyTag>
                    ) : (
                      <span className="pol-muted">não votou</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
