import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { money, number, percentOf, resourceName } from "../economy/format";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { dismissUnits, getArmy, moveUnits, trainUnits } from "./armyApi";
import { WarsPanel } from "./WarsPanel";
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
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getArmy(api, worldId).then(
      (view) => setArmy(Array.isArray(view?.units) ? view : null),
      () => setArmy(null),
    );
  }, [api, worldId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!army && mode === "guerras") {
    return (
      <section className="tab-panel" aria-label="Guerras">
        <p className="card muted">Carregando o exército...</p>
        <WarsPanel api={api} worldId={worldId} me={me} onPlayer={onPlayer} />
      </section>
    );
  }

  if (!army) {
    return (
      <section className="tab-panel" aria-labelledby="army-title">
        <h2 id="army-title" className="screen-title">Quartel</h2>
        <p className="muted">Carregando o exército...</p>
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

  const summary = (
      <div className="card" aria-label="Resumo do exército">
        <p>
          <strong>Poder militar {number.format(army.power)}</strong> · Quartel nível {army.quartelLevel}
        </p>
        <p className="muted small">
          Exército principal {number.format(army.mainUnits)} de {number.format(army.capacity)} · reserva{" "}
          {number.format(army.reserveUnits)} de {number.format(army.reserveCapacity)}
          {army.discountBp > 0 ? ` · Suprimento: ${percentOf(army.discountBp)} a menos no treino` : ""}
        </p>
        <p className="muted small">
          Só o exército principal luta. A reserva repõe as baixas do mesmo tipo. Cada nível de Quartel dá +1 de
          capacidade.
        </p>
        {mode === "guerras" && onOpenQuartel && (
          <button type="button" className="link-button" onClick={onOpenQuartel}>
            Abrir o quartel
          </button>
        )}
      </div>
  );

  if (mode === "guerras") {
    return (
      <section className="tab-panel" aria-label="Guerras">
        {summary}
        <WarsPanel api={api} worldId={worldId} me={me} onPlayer={onPlayer} />
      </section>
    );
  }

  return (
    <section className="tab-panel" aria-labelledby="army-title">
      <h2 id="army-title" className="screen-title">Quartel</h2>
      {summary}

      <ul className="rows" aria-label="Unidades">
        {army.units.map((item) => (
          <li key={item.unit} className="card" aria-label={unitLabel[item.unit]}>
            <div>
              <strong>{unitLabel[item.unit]}</strong> · poder {item.power}
              <p className="muted small">
                {item.unlocked ? `Cada uma: ${cost(item, 1)}` : `Libera com Quartel nível ${item.quartelLevel}`}
              </p>
            </div>
            <p className="small">
              {number.format(item.main)} no principal · {number.format(item.reserve)} na reserva
            </p>
          </li>
        ))}
      </ul>

      <div className="card" aria-label="Treinar">
        <h3>Treinar</h3>
        <label>
          Unidade{" "}
          <select value={unit} onChange={(event) => setUnit(event.target.value as UnitType)}>
            {army.units.map((item) => (
              <option key={item.unit} value={item.unit}>
                {unitLabel[item.unit]}
              </option>
            ))}
          </select>
        </label>{" "}
        <label>
          Quantidade <input type="number" min={1} value={amount} onChange={(event) => setAmount(event.target.value)} />
        </label>{" "}
        <label>
          Para{" "}
          <select value={target} onChange={(event) => setTarget(event.target.value as ArmyTarget)}>
            <option value="MAIN">o exército principal</option>
            <option value="RESERVE">a reserva</option>
          </select>
        </label>
        {count >= 1 && chosen.unlocked && <p className="muted small">Custo: {cost(chosen, count)}</p>}
        <button
          type="button"
          className="primary-button"
          disabled={busy || blocked != null}
          onClick={() => void apply(() => trainUnits(api, worldId, unit, count, target), true)}
        >
          Treinar
        </button>
        {blocked && <p className="muted small">{blocked}</p>}
      </div>

      <div className="card" aria-label="Mover ou dispensar">
        <h3>Mover ou dispensar</h3>
        <label>
          Unidade{" "}
          <select value={moveUnit} onChange={(event) => setMoveUnit(event.target.value as UnitType)}>
            {army.units.map((item) => (
              <option key={item.unit} value={item.unit}>
                {unitLabel[item.unit]}
              </option>
            ))}
          </select>
        </label>{" "}
        <label>
          Quantidade{" "}
          <input type="number" min={1} value={moveAmount} onChange={(event) => setMoveAmount(event.target.value)} />
        </label>{" "}
        <label>
          Ação{" "}
          <select value={move} onChange={(event) => setMove(event.target.value as Move)}>
            <option value="RESERVE">Mandar para a reserva</option>
            <option value="MAIN">Trazer para o exército principal</option>
            <option value="DISMISS">Dispensar (não devolve o custo)</option>
          </select>
        </label>{" "}
        <button
          type="button"
          className="link-button"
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
        {moveBlocked && <p className="muted small">{moveBlocked}</p>}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
