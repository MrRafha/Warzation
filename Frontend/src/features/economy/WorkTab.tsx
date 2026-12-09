import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { factoriesIn, getFactory, leaveJob, takeJob, usePills, work } from "./economyApi";
import { factoryLabel, isFull, money, number, ownerLabel, resourceName, slotsLabel, wageLabel } from "./format";
import { AutoWorkCard } from "./AutoWorkCard";
import { FactoryIcon } from "./FactoryIcon";
import type { FactoryView, RulesView, WorkView } from "./types";
import { ErrorLine, useCommand } from "./useCommand";
import "../../styles/business.css";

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

  return (
    <section className="tab-panel biz" aria-labelledby="work-title">
      <h2 id="work-title" className="screen-title">
        Trabalho
      </h2>
      {me.job && factory ? (
        <section className="biz-job" aria-label="Seu emprego">
          <div className="biz-job-head">
            <span className="lbl brand">Seu emprego</span>
            <span className="sm mut">
              Caixa <span className="fig ink">{money.format(factory.cash)}</span>
            </span>
          </div>
          <div className="biz-job-row">
            <FactoryIcon type={factory.type} custom={factory} />
            <div className="biz-job-info">
              <p>
                {factory.name} · Nv {factory.level}{" "}
                <span className="sm mut">· {ownerLabel(factory)}</span>
              </p>
              <p className="sm">
                <span className="fig">{wageLabel(factory.wage)}</span>{" "}
                <span className="mut">· {factory.province.name}</span>
              </p>
            </div>
            <button type="button" className="btn" onClick={() => void doWork()} disabled={busy || !!blocked}>
              Trabalhar
            </button>
          </div>
          {factory.state && (
            <p className="sm mut">
              Fábrica do Estado: {100 - factory.wage.value}% do turno vai para o tesouro do país
              {factory.resource ? ", e o Estado compra a produção" : ""}. Para ganhar mais, junte para abrir a sua.
            </p>
          )}
          {blocked && <p className="sm notice">{blocked}</p>}
          <AutoWorkCard api={api} worldId={worldId} blocked={placeBlocked} />
          <button type="button" className="biz-link sm" onClick={() => void quit()} disabled={busy}>
            Sair do emprego
          </button>
        </section>
      ) : me.job ? (
        <p className="mut">Carregando a fábrica...</p>
      ) : null}

      <p className="biz-hp sm">
        <span className="mut">{me.job ? "Custo do turno" : `Vagas em ${me.location.name}`}</span>
        <span>
          Vida <span className="fig">{me.hp}</span>
          <span className="mut">/{me.maxHp}</span> · <span className="mut">{hpCost} por turno</span>
        </span>
      </p>

      {!me.job &&
        (offers.length === 0 ? (
          <p className="card biz-empty mut">Nenhuma fábrica nesta província. Abra uma em Fábricas ou viaje pelo Mapa.</p>
        ) : (
          <ul className="card biz-offers" aria-label="Fábricas com vaga">
            {offers.map((offer) => (
              <li key={offer.id}>
                <FactoryIcon type={offer.type} custom={offer} />
                <div className="biz-job-info">
                  <p>
                    {offer.name} · {factoryLabel[offer.type] ?? offer.type} Nv {offer.level}{" "}
                    <span className="sm mut">· {ownerLabel(offer)}</span>
                  </p>
                  <p className="sm">
                    <span className="fig">{wageLabel(offer.wage)}</span>{" "}
                    <span className="mut">· {slotsLabel(offer)}</span>
                  </p>
                </div>
                <button
                  type="button"
                  className="btn2"
                  onClick={() => void join(offer.id)}
                  disabled={busy || isFull(offer)}
                >
                  Empregar-se
                </button>
              </li>
            ))}
          </ul>
        ))}

      {last && (
        <section className="card biz-box" aria-label="Último turno">
          <h3 className="lbl">Último turno</h3>
          <p>
            Produziu {number.format(last.produced)} {resourceName[last.unit] ?? last.unit}; sua parte{" "}
            {number.format(last.workerShare)}
            {last.wagePaid > 0 && `, salário ${money.format(last.wagePaid)}`}. +{last.xpGained} XP, −{last.hpSpent} HP
            {last.diamonds > 0 && `, +${last.diamonds} diamantes`}.
          </p>
          {last.quotaLeft != null && (
            <p className="sm mut">
              {last.unit === "MONEY" && !factory?.resource ? "Diamantes restantes hoje na província" : "Cota restante hoje na província"}:{" "}
              {number.format(last.quotaLeft)}
            </p>
          )}
        </section>
      )}

      <section className="card biz-box biz-pills" aria-label="Pílulas">
        <div>
          <h3 className="lbl">Pílulas</h3>
          <p className="sm">
            <span className="fig">{me.pills}</span> <span className="mut">· cada uma devolve 1 HP.</span>
            {pillWait ? <span className="mut"> Próxima em {formatDuration(pillWait)}.</span> : null}
          </p>
        </div>
        <button
          type="button"
          className="btn2"
          onClick={() => void pills()}
          disabled={busy || pillAmount <= 0 || !!pillWait}
        >
          Usar {Math.max(0, pillAmount)} pílula(s)
        </button>
      </section>
      <ErrorLine message={error} />
    </section>
  );
}
