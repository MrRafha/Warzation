import { useCallback, useEffect, useId, useState, type ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { number } from "../economy/format";
import type { WorldView } from "../world/types";
import {
  getMetrics,
  getMetricsHistory,
  saveMetrics,
  type AdminCall,
  type Metrics,
  type MetricsSnapshot,
  type Rate,
} from "./adminApi";
import { isLive, messageOf, when } from "./adminFormat";

type Props = { api: ApiClient; call: AdminCall; worlds: WorldView[] };

const percent = (value: number | null) => (value == null ? "—" : `${number.format(value)}%`);
const rate = (value: Rate) =>
  value.total === 0 ? "sem grupo ainda" : `${percent(value.percent)} (${value.count} de ${value.total})`;
const plain = (value: number | null) => (value == null ? "—" : number.format(value));

/**
 * Métricas de linha de base do portão da A5 (Docs/06, seção 8, parte 2):
 * os números da tabela de pontos fracos da análise que o clone já mede. O
 * servidor guarda uma foto por dia sozinho; o botão guarda a de hoje agora.
 */
export function MetricsView({ api, call, worlds }: Props) {
  const id = useId();
  const [worldId, setWorldId] = useState(() => (worlds.find(isLive) ?? worlds[0])?.id ?? "");
  const [metrics, setMetrics] = useState<Metrics | null>(null);
  const [history, setHistory] = useState<MetricsSnapshot[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    if (!worldId) {
      return;
    }
    try {
      const [current, saved] = await Promise.all([
        call((token) => getMetrics(api, token, worldId)),
        call((token) => getMetricsHistory(api, token, worldId)),
      ]);
      setMetrics(current);
      setHistory(saved);
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    }
  }, [api, call, worldId]);

  useEffect(() => {
    setMetrics(null);
    setHistory(null);
    void load();
  }, [load]);

  async function snapshot() {
    setBusy(true);
    try {
      await call((token) => saveMetrics(api, token, worldId));
      await load();
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  if (worlds.length === 0) {
    return <p className="pol-muted">Nenhum mundo ainda. As métricas aparecem depois de abrir um.</p>;
  }

  return (
    <div className="pol-section">
      <div className="pol-section-head">
        <div className="pol-field admin-world-pick">
          <label htmlFor={`${id}-mundo`}>Mundo</label>
          <select id={`${id}-mundo`} value={worldId} onChange={(event) => setWorldId(event.target.value)}>
            {worlds.map((world) => (
              <option key={world.id} value={world.id}>
                {world.name}
              </option>
            ))}
          </select>
        </div>
        {metrics && <span className="pol-muted">Calculadas em {when(metrics.takenAt)} (dias em UTC)</span>}
      </div>
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
      {!metrics ? (
        !error && <p className="pol-muted">Calculando…</p>
      ) : (
        <div className="admin-metrics">
          <Group title="Jogadores">
            <Fact label="Entraram no mundo" value={number.format(metrics.players.joined)} />
            <Fact label="No mundo agora" value={number.format(metrics.players.inWorld)} />
            <Fact label="Abriram o jogo hoje" value={number.format(metrics.players.activeToday)} />
            <Fact label="Abriram nos últimos 7 dias" value={number.format(metrics.players.activeLast7Days)} />
          </Group>
          <Group title="Retenção" note="Voltou exatamente no dia N depois de entrar.">
            <Fact label="Dia 1" value={rate(metrics.retention.d1)} />
            <Fact label="Dia 7" value={rate(metrics.retention.d7)} />
            <Fact label="Dia 30" value={rate(metrics.retention.d30)} />
            <Fact
              label="Novatos com cargo"
              value={rate(metrics.newcomersWithOffice)}
              hint="Entraram há até 30 dias; chefe de Estado, primeiro-ministro, ministro, governador ou deputado."
            />
          </Group>
          <Group title="Guerra" note="Dano somado por jogador em todas as guerras.">
            <Fact label="Jogadores com dano" value={number.format(metrics.damage.fighters)} />
            <Fact label="Média do top 10%" value={number.format(metrics.damage.top10Average)} />
            <Fact label="Mediana" value={number.format(metrics.damage.median)} />
            <Fact
              label="Top 10% ÷ mediana"
              value={metrics.damage.ratio == null ? "—" : `${number.format(metrics.damage.ratio)}×`}
            />
            <Fact label="XP de guerra por jogador" value={plain(metrics.warXpPerPlayer)} />
            <Fact
              label="Conquistas sem dano de ataque"
              value={`${number.format(metrics.wars.conquestsWithoutAttackers)} de ${number.format(metrics.wars.conquestsClosed)}`}
            />
            <Fact label="Revoltas vencidas" value={number.format(metrics.wars.revoltsWon)} />
          </Group>
          <Group title="Países">
            <Fact label="Felicidade média" value={percent(metrics.happiness.allCountries)} />
            <Fact
              label={`Felicidade dos países em guerra (${metrics.happiness.countriesAtWar})`}
              value={percent(metrics.happiness.atWar)}
            />
            <Fact label="Países com chefe de Estado" value={number.format(metrics.power.countriesWithHead)} />
            <Fact label="Partidos diferentes no poder" value={number.format(metrics.power.distinctParties)} />
          </Group>
        </div>
      )}

      <section className="pol-section" aria-labelledby={`${id}-fotos`}>
        <div className="pol-section-head">
          <h3 id={`${id}-fotos`}>Fotos diárias</h3>
          <div className="pol-actions">
            <button type="button" className="pol-button primary" disabled={busy} onClick={() => void snapshot()}>
              Guardar foto agora
            </button>
            {history && history.length > 0 && (
              <button type="button" className="pol-button ghost" onClick={() => download(history, worldId)}>
                Baixar CSV
              </button>
            )}
          </div>
        </div>
        <p className="pol-help">
          O servidor guarda a primeira foto de cada dia sozinho. Guardar agora substitui a de hoje.
        </p>
        {!history ? null : history.length === 0 ? (
          <p className="pol-muted">Nenhuma foto guardada ainda.</p>
        ) : (
          <div className="pol-table-wrap">
            <table className="pol-table" aria-labelledby={`${id}-fotos`}>
              <thead>
                <tr>
                  <th scope="col">Dia</th>
                  <th scope="col">No mundo</th>
                  <th scope="col">Ativos no dia</th>
                  <th scope="col">Dia 1</th>
                  <th scope="col">Dia 7</th>
                  <th scope="col">Novatos com cargo</th>
                  <th scope="col">Top 10% ÷ mediana</th>
                  <th scope="col">Partidos no poder</th>
                </tr>
              </thead>
              <tbody>
                {[...history].reverse().map((shot) => (
                  <tr key={shot.takenOn}>
                    <td>{shot.takenOn}</td>
                    <td>{number.format(shot.data.players.inWorld)}</td>
                    <td>{number.format(shot.data.players.activeToday)}</td>
                    <td>{percent(shot.data.retention.d1.percent)}</td>
                    <td>{percent(shot.data.retention.d7.percent)}</td>
                    <td>{percent(shot.data.newcomersWithOffice.percent)}</td>
                    <td>{shot.data.damage.ratio == null ? "—" : `${number.format(shot.data.damage.ratio)}×`}</td>
                    <td>{number.format(shot.data.power.distinctParties)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

function Group({ title, note, children }: { title: string; note?: string; children: ReactNode }) {
  const id = useId();
  return (
    <section className="pol-section" aria-labelledby={id}>
      <h3 id={id}>{title}</h3>
      {note && <p className="pol-help">{note}</p>}
      <dl className="pol-facts">{children}</dl>
    </section>
  );
}

function Fact({ label, value, hint }: { label: string; value: string; hint?: string }) {
  return (
    <div title={hint}>
      <dt>{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}

/** Colunas planas, uma linha por dia: abre direto numa planilha. */
export function toCsv(history: MetricsSnapshot[]): string {
  const columns: Array<[string, (m: Metrics) => number | null]> = [
    ["entraram", (m) => m.players.joined],
    ["no_mundo", (m) => m.players.inWorld],
    ["ativos_no_dia", (m) => m.players.activeToday],
    ["ativos_7_dias", (m) => m.players.activeLast7Days],
    ["retencao_d1_pct", (m) => m.retention.d1.percent],
    ["retencao_d7_pct", (m) => m.retention.d7.percent],
    ["retencao_d30_pct", (m) => m.retention.d30.percent],
    ["novatos_com_cargo_pct", (m) => m.newcomersWithOffice.percent],
    ["dano_top10_media", (m) => m.damage.top10Average],
    ["dano_mediana", (m) => m.damage.median],
    ["dano_razao", (m) => m.damage.ratio],
    ["xp_guerra_por_jogador", (m) => m.warXpPerPlayer],
    ["conquistas_fechadas", (m) => m.wars.conquestsClosed],
    ["conquistas_sem_ataque", (m) => m.wars.conquestsWithoutAttackers],
    ["revoltas_vencidas", (m) => m.wars.revoltsWon],
    ["felicidade_media_pct", (m) => m.happiness.allCountries],
    ["felicidade_em_guerra_pct", (m) => m.happiness.atWar],
    ["paises_com_chefe", (m) => m.power.countriesWithHead],
    ["partidos_no_poder", (m) => m.power.distinctParties],
  ];
  const header = ["dia", ...columns.map(([name]) => name)].join(",");
  const rows = history.map((shot) =>
    [shot.takenOn, ...columns.map(([, read]) => read(shot.data) ?? "")].join(","),
  );
  return [header, ...rows].join("\n") + "\n";
}

function download(history: MetricsSnapshot[], worldId: string) {
  const url = URL.createObjectURL(new Blob([toCsv(history)], { type: "text/csv;charset=utf-8" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `metricas-${worldId}.csv`;
  link.click();
  URL.revokeObjectURL(url);
}
