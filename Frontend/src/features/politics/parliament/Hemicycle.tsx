import { VACANT_COLOR } from "../labels";
import "../../../styles/politics-parliament.css";

export type HemicycleBench = { partyId: string; label: string; seats: number; filled: number };

type Props = {
  benches: HemicycleBench[];
  colors: Map<string, string>;
  /** Partido da cadeira do jogador, se ele for deputado. */
  mySeatPartyId?: string | null;
};

type Spot = { x: number; y: number; angle: number; radius: number; row: number };

const OUTER = 216;
const TOP = 40;
const INK = "var(--ink)";
const INK_2 = "var(--ink)";
const MUTED = "var(--ink-muted)";
const RAISED_2 = "var(--surface-200)";

/** Fileiras conforme o tamanho: 4 para 50 cadeiras, 8 para 200. */
function rowCount(total: number): number {
  return Math.min(total, Math.max(3, Math.round(Math.sqrt(total / 3.2))));
}

/**
 * Posições das cadeiras em semicírculo: cada fileira recebe cadeiras na
 * proporção do raio (maior resto) e a lista sai da esquerda para a direita,
 * da frente para trás em cada ângulo.
 */
function layout(total: number) {
  const rows = rowCount(total);
  const inner = rows <= 4 ? 96 : 80;
  const radii = Array.from({ length: rows }, (_, k) => (rows === 1 ? OUTER : inner + ((OUTER - inner) * k) / (rows - 1)));
  const sum = radii.reduce((a, b) => a + b, 0);
  const raw = radii.map((r) => (total * r) / sum);
  const counts = raw.map(Math.floor);
  const rest = total - counts.reduce((a, b) => a + b, 0);
  raw
    .map((value, index) => ({ index, remainder: value - Math.floor(value) }))
    .sort((a, b) => b.remainder - a.remainder)
    .slice(0, rest)
    .forEach(({ index }) => (counts[index] += 1));

  const pitch = (Math.PI * sum) / Math.max(1, total);
  const gap = rows > 1 ? (OUTER - inner) / (rows - 1) : 32;
  const diameter = Math.min(24, 0.82 * Math.min(pitch, gap));
  const cx = OUTER + 12;
  const cy = TOP + OUTER + 12;
  const spots: Spot[] = [];
  radii.forEach((radius, row) => {
    const n = counts[row];
    for (let i = 0; i < n; i++) {
      const angle = n === 1 ? Math.PI / 2 : Math.PI - (Math.PI * i) / (n - 1);
      spots.push({ x: cx + radius * Math.cos(angle), y: cy - radius * Math.sin(angle), angle, radius, row });
    }
  });
  spots.sort((p, q) => (Math.abs(q.angle - p.angle) > 1e-9 ? q.angle - p.angle : p.radius - q.radius));
  return { spots, diameter, cx, cy, width: 2 * cx, height: cy + 12 };
}

/** "Movimento Caatinga 21 (1 vaga)" para o rótulo acessível. */
function benchText(bench: HemicycleBench): string {
  const vacant = bench.seats - bench.filled;
  if (vacant <= 0) {
    return `${bench.label} ${bench.seats}`;
  }
  return `${bench.label} ${bench.seats} (${vacant} ${vacant === 1 ? "vaga" : "vagas"})`;
}

/** Maioria absoluta: metade das cadeiras mais uma. */
export function majorityOf(seats: number): number {
  return Math.floor(seats / 2) + 1;
}

/**
 * Hemiciclo do parlamento desenhado em SVG: partidos em fatias da esquerda
 * para a direita na ordem dada, cadeira vaga só com contorno, a cadeira do
 * jogador com anel e um traço na cadeira que completa a maioria absoluta.
 */
export function Hemicycle({ benches, colors, mySeatPartyId }: Props) {
  const total = benches.reduce((sum, bench) => sum + bench.seats, 0);
  if (total <= 0) {
    return null;
  }
  const { spots, diameter, cx, cy, width, height } = layout(total);
  const r = diameter / 2;
  const majority = majorityOf(total);

  // Cadeira de cada posição: ocupadas do partido primeiro, depois as vagas dele.
  const owners: Array<{ partyId: string; vacant: boolean }> = [];
  benches.forEach((bench) => {
    for (let i = 0; i < bench.seats; i++) {
      owners.push({ partyId: bench.partyId, vacant: i >= bench.filled });
    }
  });
  // A do jogador: a primeira ocupada do partido dele na fileira da frente (ou a primeira ocupada).
  let mine = -1;
  if (mySeatPartyId) {
    const ofMine = spots.map((_, i) => i).filter((i) => owners[i].partyId === mySeatPartyId && !owners[i].vacant);
    mine = ofMine.find((i) => spots[i].row === 0) ?? ofMine[0] ?? -1;
  }
  const myBench = benches.find((bench) => bench.partyId === mySeatPartyId);

  // Traço depois da cadeira que completa a maioria, contando da esquerda.
  let tick = null;
  if (total > 1 && majority < total) {
    const angle = (spots[majority - 1].angle + spots[majority].angle) / 2;
    const r0 = OUTER + r + 4;
    const r1 = r0 + 14;
    const rl = r1 + 6;
    tick = {
      x1: cx + r0 * Math.cos(angle),
      y1: cy - r0 * Math.sin(angle),
      x2: cx + r1 * Math.cos(angle),
      y2: cy - r1 * Math.sin(angle),
      lx: cx + rl * Math.cos(angle),
      ly: cy - rl * Math.sin(angle),
    };
  }

  const label =
    `Hemiciclo de ${total} cadeiras, da esquerda para a direita: ${benches.map(benchText).join(", ")}. ` +
    `A maioria absoluta é ${majority} cadeiras.` +
    (mine >= 0 && myBench ? ` Sua cadeira está na bancada ${myBench.label}.` : "");

  return (
    <figure className="pol-parl-figure">
      <svg
        className="pol-hemicycle"
        viewBox={`0 0 ${width.toFixed(0)} ${height.toFixed(0)}`}
        role="img"
        aria-label={label}
      >
        {spots.map((spot, i) => {
          const owner = owners[i];
          return (
            <g key={i}>
              {owner.vacant ? (
                <circle cx={spot.x} cy={spot.y} r={r - 0.75} style={{ fill: RAISED_2 }} stroke={VACANT_COLOR} strokeWidth={1.5} />
              ) : (
                <circle cx={spot.x} cy={spot.y} r={r} fill={colors.get(owner.partyId) ?? VACANT_COLOR} />
              )}
              {i === mine ? <circle cx={spot.x} cy={spot.y} r={r + 3} fill="none" style={{ stroke: INK }} strokeWidth={2} /> : null}
            </g>
          );
        })}
        {tick ? (
          <>
            <line x1={tick.x1} y1={tick.y1} x2={tick.x2} y2={tick.y2} style={{ stroke: INK }} strokeWidth={2} strokeLinecap="round" />
            <text x={tick.lx} y={tick.ly} style={{ fill: INK_2 }} fontSize={13} textAnchor="middle">
              {majority}ª
            </text>
          </>
        ) : null}
        <text x={cx} y={cy - 26} style={{ fill: INK }} fontSize={36} fontWeight={600} textAnchor="middle" className="pol-parl-hemi-number">
          {majority}
        </text>
        <text x={cx} y={cy - 8} style={{ fill: MUTED }} fontSize={13} textAnchor="middle">
          cadeiras são a maioria
        </text>
        <text x={cx} y={cy + 8} style={{ fill: MUTED }} fontSize={13} textAnchor="middle">
          absoluta
        </text>
      </svg>
      <figcaption className="pol-parl-caption">
        {mine >= 0 ? (
          <span>
            <span className="pol-parl-mark-mine" aria-hidden="true" />
            Sua cadeira
          </span>
        ) : null}
        {tick ? (
          <span>
            <span className="pol-parl-mark-tick" aria-hidden="true" />A {majority}ª cadeira, contando da esquerda
          </span>
        ) : null}
        {benches.some((bench) => bench.seats > bench.filled) ? (
          <span>
            <span className="pol-parl-mark-vacant" aria-hidden="true" />
            Vaga
          </span>
        ) : null}
      </figcaption>
    </figure>
  );
}
