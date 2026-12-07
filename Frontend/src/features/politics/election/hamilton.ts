/**
 * Método Hamilton (maior resto), a mesma conta do servidor
 * (Backend/.../domain/politics/Hamilton.java): cota = votos × cadeiras ÷ total;
 * cada partido leva a parte inteira e as cadeiras que sobram vão aos maiores
 * restos. Empate de restos: o mais votado; persistindo, a ordem de entrada (o
 * servidor desempata pelo partido mais antigo, que o cliente não conhece).
 */
export type HamiltonEntry = { partyId: string; votes: number };

export type HamiltonRow = {
  partyId: string;
  votes: number;
  /** votos × cadeiras ÷ total, com as casas decimais. */
  quota: number;
  /** Parte inteira da cota. */
  whole: number;
  /** Parte fracionária da cota (0 a 1). */
  remainder: number;
  /** Parte inteira mais a sobra, se ganhou uma. */
  seats: number;
  /** Ganhou uma das cadeiras que sobraram. */
  extra: boolean;
};

export type HamiltonResult = {
  rows: HamiltonRow[];
  total: number;
  /** Cadeiras que sobraram depois das partes inteiras. */
  leftover: number;
};

export function hamilton(entries: HamiltonEntry[], seats: number): HamiltonResult {
  const total = entries.reduce((sum, entry) => sum + entry.votes, 0);
  if (total <= 0 || seats <= 0) {
    const rows = entries.map((entry) => ({ ...entry, quota: 0, whole: 0, remainder: 0, seats: 0, extra: false }));
    return { rows, total, leftover: 0 };
  }
  // Conta em inteiros como no servidor: o resto é (votos × cadeiras) mod total.
  const exact = entries.map((entry, order) => {
    const product = entry.votes * seats;
    return { entry, order, whole: Math.floor(product / total), rest: product % total };
  });
  const given = exact.reduce((sum, item) => sum + item.whole, 0);
  const leftover = seats - given;
  const winners = new Set(
    exact
      .filter((item) => item.entry.votes > 0)
      .sort((a, b) => b.rest - a.rest || b.entry.votes - a.entry.votes || a.order - b.order)
      .slice(0, leftover)
      .map((item) => item.order),
  );
  const rows = exact.map((item) => ({
    partyId: item.entry.partyId,
    votes: item.entry.votes,
    quota: (item.entry.votes * seats) / total,
    whole: item.whole,
    remainder: item.rest / total,
    seats: item.whole + (winners.has(item.order) ? 1 : 0),
    extra: winners.has(item.order),
  }));
  return { rows, total, leftover };
}
