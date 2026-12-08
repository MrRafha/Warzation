import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { money, number } from "./format";
import { ProgressBar } from "./ProgressBar";

/** Cabeçalho do jogador: nível e XP, HP com o contador da regeneração, dinheiro e localização (Docs/05, 3.1). */
export function PlayerStatus({
  me,
  onCountry,
  onMoney,
}: {
  me: PlayerView;
  onCountry?: () => void;
  /** Toque no saldo: histórico econômico de 48 h (Docs/06, T4). */
  onMoney?: () => void;
}) {
  const now = useNow();
  const nextHp = me.hp < me.maxHp ? secondsUntil(me.regen.nextAt, now) : null;
  const arrives = me.travel ? secondsUntil(me.travel.arrivesAt, now) : null;
  return (
    <div className="player-status">
      <ul className="player-card" aria-label="Seu jogador">
        <li>
          <span>Nível</span> {me.level}
        </li>
        <li>
          <span>HP</span> {me.hp}/{me.maxHp}
        </li>
        <li>
          <span>Dinheiro</span>{" "}
          {onMoney ? (
            <button type="button" className="link-button" aria-label={`${money.format(me.money)}: abrir o histórico`} onClick={onMoney}>
              {money.format(me.money)}
            </button>
          ) : (
            money.format(me.money)
          )}
        </li>
        <li>
          <span>Diamantes</span> {number.format(me.diamonds)}
        </li>
        <li>
          <span>Pílulas</span> {number.format(me.pills)}
        </li>
        <li>
          <span>Cidadania</span>{" "}
          {onCountry ? (
            <button type="button" className="link-button" onClick={onCountry}>
              {me.citizenship.name}
            </button>
          ) : (
            me.citizenship.name
          )}
        </li>
        <li>
          <span>Local</span> {me.location.name}
          {me.travel && arrives != null && ` → ${me.travel.to.name} em ${formatDuration(arrives)}`}
        </li>
      </ul>
      <ProgressBar label="XP" value={me.xp} max={me.xpToNextLevel} />
      <ProgressBar label="HP" value={me.hp} max={me.maxHp} />
      {nextHp != null && (
        <p className="muted small">
          +{me.regen.perTick} HP em {formatDuration(nextHp)}
        </p>
      )}
    </div>
  );
}
