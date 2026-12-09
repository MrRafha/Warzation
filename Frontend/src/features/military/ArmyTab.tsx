import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { money, number, percentOf, resourceName } from "../economy/format";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { dismissUnits, getArmy, moveUnits, trainUnits } from "./armyApi";
import { WarsPanel } from "./WarsPanel";
import { ErrorState } from "../states/States";
import "../../styles/military.css";
import type { ArmyResult, ArmyTarget, ArmyView, UnitType, UnitView } from "./types";

export const unitLabel: Record<UnitType, string> = {
  INFANTARIA: "Infantaria",
  TANQUE: "Tanque",
  NAVIO: "Navio de guerra",
  CACA: "Caça",
  MISSIL: "Míssil balístico",
};

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  onPlayer: (player: PlayerView) => void;
  /**
   * "guerras": a tela Guerras, com o cartão do Quartel em cima e as guerras
   * embaixo (Docs/06, L6). "quartel": a tela do Quartel, sem as guerras.
   */
  mode?: "guerras" | "quartel";
  /** Abre a tela do Quartel (no modo "guerras"). */
  onOpenQuartel?: () => void;
};

type Move = "RESERVE" | "MAIN" | "DISMISS";

function cost(unit: UnitView, amount: number): string {
  const parts = [money.format(unit.money * amount)];
  for (const [resource, perUnit] of Object.entries(unit.resources)) {
    parts.push(`${number.format((perUnit ?? 0) * amount)} ${resourceName[resource] ?? resource}`);
  }
  return parts.join(" + ");
}

/**
 * Quartel (Docs/01, seção 9.1): o exército principal luta, a reserva repõe as
 * baixas. Treinar é na hora, com dinheiro e recursos do armazém; dispensar
 * não devolve nada.
 */
export function ArmyTab({ api, worldId, me, onPlayer, mode = "quartel", onOpenQuartel }: Props) {
  const [army, setArmy] = useState<ArmyView | null>(null);
  const [unit, setUnit] = useState<UnitType>("INFANTARIA");
  const [amount, setAmount] = useState("1");
  const [target, setTarget] = useState<ArmyTarget>("MAIN");
  const [moveUnit, setMoveUnit] = useState<UnitType>("INFANTARIA");
  const [moveAmount, setMoveAmount] = useState("1");
  const [move, setMove] = useState<Move>("RESERVE");
  const [failed, setFailed] = useState(false);
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    setFailed(false);
    getArmy(api, worldId).then(
      (view) => {
        const valid = Array.isArray(view?.units);
        setArmy(valid ? view : null);
        setFailed(!valid);
      },
      () => setFailed(true),
    );
  }, [api, worldId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!army && mode === "guerras") {
    return (
      <section className="tab-panel" aria-label="Guerras">
        {failed ? (
          <ErrorState message="Não deu para carregar o exército." onRetry={load} />
        ) : (
          <p className="card muted">Carregando o exército...</p>
        )}
        <WarsPanel api={api} worldId={worldId} me={me} onPlayer={onPlayer} />
      </section>
    );
  }

  if (!army) {
    return (
      <section className="tab-panel" aria-labelledby="army-title">
        <h2 id="army-title" className="screen-title">Quartel</h2>
        {failed ? (
          <ErrorState message="Não deu para carregar o exército." onRetry={load} />
        ) : (
          <p className="muted">Carregando o exército...</p>
        )}
      </section>
    );
  }

  const apply = async (action: () => Promise<ArmyResult>, refreshPlayer: boolean) => {
    const result = await run(action);
    if (result) {
      setArmy(result.army);
      if (refreshPlayer) {
        const player = await run(() => getMe(api, worldId));
        if (player) {
          onPlayer(player);
        }
      }
    }
  };

  const chosen = army.units.find((item) => item.unit === unit) ?? army.units[0];
  const count = Math.floor(Number(amount));
  const stock: Record<string, number> = {
    COURO: me.warehouse.couro,
    TRM: me.warehouse.trm,
    PETROLEO: me.warehouse.petroleo,
    OURO: me.warehouse.ouro,
  };
  const room = target === "MAIN" ? army.capacity - army.mainUnits : army.reserveCapacity - army.reserveUnits;
  let blocked: string | null = null;
  if (!chosen.unlocked) {
    blocked = `Pede Quartel nível ${chosen.quartelLevel}; o seu é ${army.quartelLevel}.`;
  } else if (!Number.isFinite(count) || count < 1) {
    blocked = "Diga quantas unidades.";
  } else if (count > room) {
    blocked = `${target === "MAIN" ? "O exército principal" : "A reserva"} só tem lugar para ${number.format(Math.max(0, room))}.`;
  } else if (chosen.money * count > me.money) {
    blocked = `Faltam ${money.format(chosen.money * count - me.money)}.`;
  } else {
    const missing = Object.entries(chosen.resources).find(
      ([resource, perUnit]) => (perUnit ?? 0) * count > (stock[resource] ?? 0),
    );
    if (missing) {
      blocked = `Falta ${resourceName[missing[0]] ?? missing[0]} no armazém.`;
    }
  }

  const moving = army.units.find((item) => item.unit === moveUnit) ?? army.units[0];
  const moveCount = Math.floor(Number(moveAmount));
  let moveBlocked: string | null = null;
  const source = move === "MAIN" ? moving.reserve : moving.main;
  if (!Number.isFinite(moveCount) || moveCount < 1) {
    moveBlocked = "Diga quantas unidades.";
  } else if (moveCount > source) {
    moveBlocked = `Você tem ${number.format(source)} ${move === "MAIN" ? "na reserva" : "no exército principal"}.`;
  } else if (move === "RESERVE" && moveCount > army.reserveCapacity - army.reserveUnits) {
    moveBlocked = "A reserva está cheia.";
  } else if (move === "MAIN" && moveCount > army.capacity - army.mainUnits) {
    moveBlocked = "O exército principal está cheio.";
  }

  const summary =
    mode === "guerras" && onOpenQuartel ? (
      <button type="button" className="card army-link" aria-label="Abrir o quartel" onClick={onOpenQuartel}>
        <span>
          <span className="lbl">Quartel</span>
          <span className="sm">
            Poder militar <span className="fig">{number.format(army.power)}</span> ·{" "}
            <span className="mut">
              {number.format(army.mainUnits)}/{number.format(army.capacity)} vagas
            </span>
          </span>
        </span>
        <span className="mut" aria-hidden="true">
          ›
        </span>
      </button>
    ) : (
      <section className="card army-summary" aria-label="Resumo do exército">
        <div>
          <p className="lbl">Força total</p>
          <p className="army-power fig">
            <span className="frame-sr-only">Poder militar </span>
            {number.format(army.power)}
          </p>
          <p className="sm mut">Quartel nível {army.quartelLevel}</p>
        </div>
        <div className="army-cap">
          <p className="lbl">Capacidade</p>
          <p className="fig sm">
            {number.format(army.mainUnits)} / {number.format(army.capacity)}
          </p>
          <div className="army-bar">
            <div style={{ width: `${army.capacity > 0 ? Math.min(100, (army.mainUnits / army.capacity) * 100) : 0}%` }} />
          </div>
          <p className="sm mut">
            Reserva {number.format(army.reserveUnits)} / {number.format(army.reserveCapacity)}
          </p>
        </div>
        {army.discountBp > 0 && (
          <p className="sm mut army-note">Suprimento: {percentOf(army.discountBp)} a menos no treino.</p>
        )}
        <p className="sm mut army-note">
          Só o exército principal luta. A reserva repõe as baixas do mesmo tipo. Cada nível de Quartel dá +1 de
          capacidade.
        </p>
      </section>
    );

  if (mode === "guerras") {
    return (
      <section className="tab-panel army" aria-label="Guerras">
        {summary}
        <WarsPanel api={api} worldId={worldId} me={me} onPlayer={onPlayer} />
      </section>
    );
  }

  return (
    <section className="tab-panel army" aria-labelledby="army-title">
      <h2 id="army-title" className="screen-title">Quartel</h2>
      {summary}

      <section className="card army-units" aria-label="Unidades">
        <div className="army-row head">
          <span className="lbl">Unidade</span>
          <span className="lbl">Principal</span>
          <span className="lbl">Reserva</span>
          <span className="lbl">Força</span>
        </div>
        <ul>
          {army.units.map((item) => (
            <li key={item.unit} className="army-row" aria-label={unitLabel[item.unit]}>
              <span>
                {unitLabel[item.unit]}
                <span className="sm mut">
                  {item.unlocked ? `Cada uma: ${cost(item, 1)}` : `Libera com Quartel nível ${item.quartelLevel}`}
                </span>
              </span>
              <span className="fig">{number.format(item.main)}</span>
              <span className="fig mut">{number.format(item.reserve)}</span>
              <span className="fig sm mut">{item.unlocked ? number.format(item.power * item.main) : "—"}</span>
            </li>
          ))}
        </ul>
      </section>

      <section className="card army-form" aria-label="Treinar">
        <h3 className="lbl">Treinar</h3>
        <div className="army-fields">
          <label className="sm mut">
            Unidade
            <select value={unit} onChange={(event) => setUnit(event.target.value as UnitType)}>
              {army.units.map((item) => (
                <option key={item.unit} value={item.unit}>
                  {unitLabel[item.unit]}
                </option>
              ))}
            </select>
          </label>
          <label className="sm mut">
            Quantidade
            <input type="number" min={1} value={amount} onChange={(event) => setAmount(event.target.value)} />
          </label>
          <label className="sm mut">
            Para
            <select value={target} onChange={(event) => setTarget(event.target.value as ArmyTarget)}>
              <option value="MAIN">o exército principal</option>
              <option value="RESERVE">a reserva</option>
            </select>
          </label>
        </div>
        {count >= 1 && chosen.unlocked && (
          <p className="sm army-cost">
            <span className="mut">Custo</span>
            <span className="fig">{cost(chosen, count)}</span>
          </p>
        )}
        <button
          type="button"
          className="btn"
          disabled={busy || blocked != null}
          onClick={() => void apply(() => trainUnits(api, worldId, unit, count, target), true)}
        >
          Treinar
        </button>
        {blocked && <p className="sm mut">{blocked}</p>}
      </section>

      <section className="card army-form" aria-label="Mover ou dispensar">
        <h3 className="lbl">Mover ou dispensar</h3>
        <div className="army-fields">
          <label className="sm mut">
            Unidade
            <select value={moveUnit} onChange={(event) => setMoveUnit(event.target.value as UnitType)}>
              {army.units.map((item) => (
                <option key={item.unit} value={item.unit}>
                  {unitLabel[item.unit]}
                </option>
              ))}
            </select>
          </label>
          <label className="sm mut">
            Quantidade
            <input type="number" min={1} value={moveAmount} onChange={(event) => setMoveAmount(event.target.value)} />
          </label>
          <label className="sm mut">
            Ação
            <select value={move} onChange={(event) => setMove(event.target.value as Move)}>
              <option value="RESERVE">Mandar para a reserva</option>
              <option value="MAIN">Trazer para o exército principal</option>
              <option value="DISMISS">Dispensar (não devolve o custo)</option>
            </select>
          </label>
        </div>
        <button
          type="button"
          className="btn2"
          disabled={busy || moveBlocked != null}
          onClick={() =>
            void apply(
              () =>
                move === "DISMISS"
                  ? dismissUnits(api, worldId, moveUnit, moveCount)
                  : moveUnits(api, worldId, moveUnit, moveCount, move),
              false,
            )
          }
        >
          Aplicar
        </button>
        {moveBlocked && <p className="sm mut">{moveBlocked}</p>}
      </section>
      <ErrorLine message={error} />
    </section>
  );
}
