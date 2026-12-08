import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { factoriesIn, getFactory, leaveJob, takeJob, usePills, work } from "./economyApi";
import { factoryLabel, money, number, resourceName, wageLabel } from "./format";
import { AutoWorkCard } from "./AutoWorkCard";
import { ProgressBar } from "./ProgressBar";
import type { FactoryView, RulesView, WorkView } from "./types";
import { ErrorLine, useCommand } from "./useCommand";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

/** Salário fixo primeiro, do maior para o menor; depois porcentagem. */
function byWage(a: FactoryView, b: FactoryView) {
  if (a.wage.mode !== b.wage.mode) {
    return a.wage.mode === "FIXED" ? -1 : 1;
  }
  return b.wage.value - a.wage.value;
}

/** Trabalho (Docs/05, 4.3): fábrica do emprego, turno, pílulas e armazém. */
export function WorkTab({ api, worldId, me, rules, onPlayer }: Props) {
  const now = useNow();
  const [factory, setFactory] = useState<FactoryView | null>(null);
  const [offers, setOffers] = useState<FactoryView[]>([]);
  const [last, setLast] = useState<WorkView | null>(null);
  const { busy, error, run } = useCommand();
  const jobId = me.job?.factoryId ?? null;

  useEffect(() => {
    let alive = true;
    if (jobId) {
      void run(() => getFactory(api, worldId, jobId)).then((found) => alive && setFactory(found));
    } else {
      setFactory(null);
      void run(() => factoriesIn(api, worldId, me.location.id)).then(
        (found) => alive && setOffers([...(found ?? [])].sort(byWage)),
      );
    }
    return () => {
      alive = false;
    };
  }, [api, worldId, jobId, me.location.id, run]);

  const hpCost = rules?.economy.workHpCost ?? me.maxHp;
  const pillWait = secondsUntil(me.pillReadyAt, now);
  const pillAmount = Math.min(me.pills, me.maxHp - me.hp);

  let placeBlocked: string | null = null;
  if (me.travel) {
    placeBlocked = "Em viagem";
  } else if (me.job && me.location.id !== me.job.province.id) {
    placeBlocked = `Viaje até ${me.job.province.name} para trabalhar`;
  }
  let blocked = placeBlocked;
  if (!blocked && me.hp < hpCost) {
    blocked = `Precisa de ${hpCost} HP`;
  }

  async function doWork() {
    const result = await run(() => work(api, worldId));
    if (result) {
      onPlayer(result.player);
      if (result.factory) {
        setFactory(result.factory);
      }
      setLast(result.work);
    }
  }

  async function join(factoryId: string) {
    const result = await run(() => takeJob(api, worldId, factoryId));
    if (result) {
      onPlayer(result.player);
    }
  }

  async function quit() {
    const result = await run(() => leaveJob(api, worldId));
    if (result) {
      setLast(null);
      onPlayer(result.player);
    }
  }

  async function pills() {
    const result = await run(() => usePills(api, worldId, pillAmount));
    if (result) {
      onPlayer(result.player);
    }
  }

  const w = me.warehouse;
  return (
    <section className="tab-panel" aria-labelledby="work-title">
      <h2 id="work-title">Trabalho</h2>
      {me.job && factory ? (
        <div className="card">
          <h3>
            Fábrica de {factoryLabel[factory.type] ?? factory.type} · nível {factory.level}
          </h3>
          <dl className="facts">
            <dt>Dono</dt>
            <dd>{factory.owner.name}</dd>
            <dt>Província</dt>
            <dd>{factory.province.name}</dd>
            <dt>Salário</dt>
            <dd>{wageLabel(factory.wage)}</dd>
            <dt>Caixa</dt>
            <dd>{money.format(factory.cash)}</dd>
            <dt>Custo do turno</dt>
            <dd>{hpCost} HP</dd>
          </dl>
          <div className="actions">
            <button type="button" className="primary-button" onClick={() => void doWork()} disabled={busy || !!blocked}>
              Trabalhar
            </button>
            <button type="button" className="link-button" onClick={() => void quit()} disabled={busy}>
              Sair do emprego
            </button>
          </div>
          {blocked && <p className="muted small">{blocked}</p>}
          <AutoWorkCard api={api} worldId={worldId} blocked={placeBlocked} />
        </div>
      ) : me.job ? (
        <p className="muted">Carregando a fábrica...</p>
      ) : (
        <div className="card">
          <h3>Fábricas em {me.location.name}</h3>
          {offers.length === 0 ? (
            <p className="muted">Nenhuma fábrica nesta província. Abra uma em Fábricas ou viaje pelo Mapa.</p>
          ) : (
            <ul className="rows" aria-label="Fábricas com vaga">
              {offers.map((offer) => (
                <li key={offer.id}>
                  <span>
                    {factoryLabel[offer.type] ?? offer.type} nv. {offer.level} · {offer.owner.name} ·{" "}
                    {wageLabel(offer.wage)} · {offer.workers}/{offer.slots} vagas
                  </span>
                  <button
                    type="button"
                    className="primary-button"
                    onClick={() => void join(offer.id)}
                    disabled={busy || offer.workers >= offer.slots}
                  >
                    Empregar-se
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {last && (
        <div className="card" aria-label="Último turno">
          <h3>Último turno</h3>
          <p>
            Produziu {number.format(last.produced)} {resourceName[last.unit] ?? last.unit}; sua parte{" "}
            {number.format(last.workerShare)}
            {last.wagePaid > 0 && `, salário ${money.format(last.wagePaid)}`}. +{last.xpGained} XP, −{last.hpSpent} HP
            {last.diamonds > 0 && `, +${last.diamonds} diamantes`}.
          </p>
          {last.quotaLeft != null && (
            <p className="muted small">
              {last.unit === "MONEY" ? "Diamantes restantes hoje na província" : "Cota restante hoje na província"}:{" "}
              {number.format(last.quotaLeft)}
            </p>
          )}
        </div>
      )}

      <div className="card">
        <h3>Pílulas</h3>
        <p>
          {me.pills} pílula(s); cada uma devolve 1 HP.
          {pillWait ? ` Próxima em ${formatDuration(pillWait)}.` : ""}
        </p>
        <button
          type="button"
          className="primary-button"
          onClick={() => void pills()}
          disabled={busy || pillAmount <= 0 || !!pillWait}
        >
          Usar {Math.max(0, pillAmount)} pílula(s)
        </button>
      </div>

      <div className="card">
        <h3>Armazém</h3>
        <p className="muted small">Cada recurso cabe até {number.format(w.capacity)} unidades.</p>
        {(
          [
            ["Couro", w.couro],
            ["TRM", w.trm],
            ["Petróleo", w.petroleo],
            ["Ouro", w.ouro],
          ] as const
        ).map(([label, value]) => (
          <ProgressBar key={label} label={label} value={value} max={w.capacity} />
        ))}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
