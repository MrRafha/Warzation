import type { Candidate, Person } from "../types";
import { VACANT_COLOR } from "../labels";
import { PartyTag } from "../ui";

const decimal2 = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const decimal1 = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const integer = new Intl.NumberFormat("pt-BR");

/** "0,24" */
export const dec2 = (value: number) => decimal2.format(value);
/** "1.234" */
export const int = (value: number) => integer.format(value);
/** "40,8%"; zero se não há total. */
export const pct = (part: number, total: number) => `${decimal1.format(total > 0 ? (part * 100) / total : 0)}%`;

export const plural = (count: number, one: string, many: string) => `${int(count)} ${count === 1 ? one : many}`;

/** Quem votou em pelo menos uma das cédulas, sem repetir. */
export function distinctVoters(...lists: Candidate[][]): Person[] {
  const seen = new Map<string, Person>();
  lists.flat().forEach((candidate) => candidate.voters.forEach((voter) => seen.set(voter.accountId, voter)));
  return [...seen.values()];
}

/** Soma dos votos das candidaturas que contam. */
export const validTotal = (list: Candidate[]) =>
  list.filter((candidate) => candidate.valid).reduce((sum, candidate) => sum + candidate.votes, 0);

/** Relógio de traço (prazo grande). */
export function ClockIcon({ size = 16 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </svg>
  );
}

/** Triângulo de aviso. */
export function WarnIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <path d="M12 3l9 16H3z" />
      <path d="M12 10v4M12 17h.01" />
    </svg>
  );
}

/** Círculo de informação. */
export function InfoIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <circle cx="12" cy="12" r="9" />
      <path d="M12 11v5M12 8h.01" />
    </svg>
  );
}

export type SeatShare = { partyId: string; partyName: string; seats: number };

/**
 * Barra empilhada das cadeiras, com legenda em texto ao lado; a vaga aparece
 * contornada, sem cor de partido.
 */
export function SeatBar({
  shares,
  vacant,
  total,
  colors,
  label,
}: {
  shares: SeatShare[];
  vacant: number;
  total: number;
  colors: Map<string, string>;
  label: string;
}) {
  const parts = shares.filter((share) => share.seats > 0);
  const description = [
    ...parts.map((share) => `${share.partyName} ${share.seats}`),
    ...(vacant > 0 ? [plural(vacant, "vaga", "vagas")] : []),
  ].join(", ");
  return (
    <div className="pol-el-seatbar">
      <div className="pol-el-stack" role="img" aria-label={`${label}: ${description}`}>
        {parts.map((share) => (
          <span key={share.partyId} style={{ flexGrow: share.seats, background: colors.get(share.partyId) }} />
        ))}
        {vacant > 0 && <span className="vacant" style={{ flexGrow: vacant, borderColor: VACANT_COLOR }} />}
      </div>
      <ul className="pol-legend" aria-label={`Legenda, ${int(total)} cadeiras`}>
        {parts.map((share) => (
          <li key={share.partyId}>
            <PartyTag color={colors.get(share.partyId)}>{share.partyName}</PartyTag>
            <strong>{int(share.seats)}</strong>
          </li>
        ))}
        {vacant > 0 && (
          <li>
            <span className="pol-party-tag">
              <span className="pol-swatch pol-el-vacant-swatch" aria-hidden="true" />
              Vaga
            </span>
            <strong>{int(vacant)}</strong>
          </li>
        )}
      </ul>
    </div>
  );
}

export type QuotaRow = {
  partyId: string;
  partyName: string;
  votes: number;
  /** Nulo para a candidatura que não conta. */
  quota: number | null;
  remainder: number | null;
  seats: number;
  extra: boolean;
  invalid: boolean;
  /** Cadeiras ocupadas e vagas no parlamento em vigor (só no resultado). */
  occupied?: { filled: number; vacant: number };
};

/** Tabela do Hamilton: votos, cota, resto e cadeiras; a sobra fica em âmbar. */
export function QuotaTable({
  label,
  rows,
  total,
  seats,
  colors,
  withOccupied,
}: {
  label: string;
  rows: QuotaRow[];
  total: number;
  seats: number;
  colors: Map<string, string>;
  withOccupied: boolean;
}) {
  const given = rows.reduce((sum, row) => sum + row.seats, 0);
  const leftover = rows.filter((row) => row.extra).length;
  const filled = rows.reduce((sum, row) => sum + (row.occupied?.filled ?? 0), 0);
  return (
    <div className="pol-table-wrap">
      <table className="pol-table pol-el-quota" aria-label={label}>
        <thead>
          <tr>
            <th scope="col">Partido</th>
            <th scope="col" className="num">
              Votos
            </th>
            <th scope="col" className="num">
              Cota
            </th>
            <th scope="col" className="num">
              Resto
            </th>
            <th scope="col" className="num">
              Cadeiras
            </th>
            {withOccupied && (
              <th scope="col" className="num">
                Ocupadas
              </th>
            )}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.partyId} className={row.invalid ? "pol-el-invalid" : undefined}>
              <th scope="row">
                <PartyTag color={colors.get(row.partyId)}>{row.invalid ? <s>{row.partyName}</s> : row.partyName}</PartyTag>
                {row.invalid && (
                  <span className="pol-help pol-el-reason">Caiu no fim da votação, os votos não contam</span>
                )}
              </th>
              <td className="num pol-ink-2">{row.invalid ? <s>{int(row.votes)}</s> : int(row.votes)}</td>
              <td className="num pol-ink-2">{row.quota === null ? "" : dec2(row.quota)}</td>
              <td className={`num ${row.extra ? "pol-el-extra" : "pol-muted"}`}>
                {row.remainder === null ? "" : dec2(row.remainder)}
              </td>
              <td className="num pol-el-strong">{row.extra ? `${int(row.seats)} (+1)` : int(row.seats)}</td>
              {withOccupied && (
                <td className={`num ${row.occupied && row.occupied.vacant > 0 ? "pol-el-extra" : "pol-ink-2"}`}>
                  {row.occupied
                    ? row.occupied.vacant > 0
                      ? `${int(row.occupied.filled)}, ${plural(row.occupied.vacant, "vaga", "vagas")}`
                      : int(row.occupied.filled)
                    : ""}
                </td>
              )}
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <th scope="row" className="pol-muted">
              Total
            </th>
            <td className="num">{int(total)}</td>
            <td className="num">{total > 0 ? dec2(seats) : ""}</td>
            <td className="num pol-muted">{plural(leftover, "sobra", "sobras")}</td>
            <td className="num pol-el-strong">{int(given)}</td>
            {withOccupied && <td className="num">{int(filled)}</td>}
          </tr>
        </tfoot>
      </table>
    </div>
  );
}

/**
 * Frase da conta: "A cota de cada partido é votos × 50 ÷ 412; cada um leva a
 * parte inteira, o que soma 49 cadeiras, e a que sobra vai ao maior resto:
 * Aliança do Agreste, com 0,34."
 */
export function quotaSentence(rows: QuotaRow[], total: number, seats: number): string {
  const counted = rows.filter((row) => !row.invalid);
  const whole = counted.reduce((sum, row) => sum + row.seats - (row.extra ? 1 : 0), 0);
  const extras = counted
    .filter((row) => row.extra)
    .sort((a, b) => (b.remainder ?? 0) - (a.remainder ?? 0))
    .map((row) => `${row.partyName}, com ${dec2(row.remainder ?? 0)}`);
  const head = `A cota de cada partido é votos × ${int(seats)} ÷ ${int(total)}; cada um leva a parte inteira, o que soma ${plural(whole, "cadeira", "cadeiras")}`;
  if (extras.length === 0) {
    return `${head}, e não sobra cadeira.`;
  }
  if (extras.length === 1) {
    return `${head}, e a que sobra vai ao maior resto: ${extras[0]}.`;
  }
  return `${head}, e as ${int(extras.length)} que sobram vão aos maiores restos: ${extras.join("; ")}.`;
}
