import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { travel } from "../economy/economyApi";
import { number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { attackWar, getWars } from "./armyApi";
import type { WarResult, WarSide, WarView, WarsView } from "./types";

type Props = { api: ApiClient; worldId: string; me: PlayerView; onPlayer: (player: PlayerView) => void };

const resultLabel: Record<WarResult, string> = {
  ATAQUE: "o atacante conquistou a província",
  DEFESA: "a defesa resistiu",
  EMPATE: "empate: cessar-fogo",
  SEM_EFEITO: "sem efeito: a província mudou de dono",
};

/**
 * Guerras do mundo (Docs/01, seção 9.3). Luta quem está na província do lado
 * escolhido: o ataque grátis da hora vem primeiro; depois, cada golpe custa
 * HP. O lado fica fixo depois do primeiro golpe.
 */
export function WarsPanel({ api, worldId, me, onPlayer }: Props) {
  const [wars, setWars] = useState<WarsView | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(() => {
    getWars(api, worldId).then(
      (view) => setWars(Array.isArray(view?.active) ? view : null),
      () => setWars(null),
    );
  }, [api, worldId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!wars) {
    return null;
  }

  const freeIn = secondsUntil(wars.freeAttackReadyAt, now);
  const freeReady = freeIn == null || freeIn <= 0;

  const hit = async (war: WarView, side: WarSide) => {
    const result = await run(() => attackWar(api, worldId, war.id, side));
    if (result) {
      setWars(result.wars);
      const player = await run(() => getMe(api, worldId));
      if (player) {
        onPlayer(player);
      }
      if (result.hit) {
        const lost = Object.values(result.hit.casualties).reduce((sum, value) => sum + value, 0);
        setNotice(
          `Golpe de ${number.format(result.hit.damage)} de dano, +${number.format(result.hit.xp)} XP` +
            (result.hit.free ? " (ataque grátis)" : ` (−${wars.attackHpCost} HP)`) +
            (lost > 0 ? `. Baixas: ${lost} unidade(s).` : "."),
        );
      }
    }
  };

  const goTo = async (provinceId: string) => {
    const result = await run(() => travel(api, worldId, provinceId));
    if (result) {
      onPlayer(result.player);
      setNotice("Viagem iniciada. Quando chegar, você pode lutar.");
    }
  };

  const reasonFor = (war: WarView, side: WarSide): string | null => {
    const zone = side === "ATAQUE" ? war.attackerProvince : war.targetProvince;
    const startsIn = secondsUntil(war.startsAt, now);
    if (startsIn != null && startsIn > 0) {
      return `Em preparação: a luta começa em ${formatDuration(startsIn)}.`;
    }
    if (war.mySide && war.mySide !== side) {
      return "Você já luta do outro lado.";
    }
    if (me.travel) {
      return "Em viagem não se luta.";
    }
    if (wars.location.id !== zone.id) {
      return `Para lutar deste lado, esteja em ${zone.name}.`;
    }
    if (!freeReady && me.hp < wars.attackHpCost) {
      return `O golpe custa ${wars.attackHpCost} HP; o grátis volta em ${formatDuration(freeIn ?? 0)}.`;
    }
    return null;
  };

  return (
    <div className="card" aria-label="Guerras">
      <h3>Guerras</h3>
      <p className="muted small">
        {freeReady
          ? "Ataque grátis pronto."
          : `Próximo ataque grátis em ${formatDuration(freeIn ?? 0)}; até lá, cada golpe custa ${wars.attackHpCost} HP.`}
      </p>
      {wars.active.length === 0 ? (
        <p className="muted">
          Nenhuma guerra em andamento. A guerra começa por lei de Autorização de guerra no parlamento.
        </p>
      ) : (
        <ul className="rows" aria-label="Guerras em andamento">
          {wars.active.map((war) => {
            const endsIn = secondsUntil(war.endsAt, now);
            return (
              <li
                key={war.id}
                className="card"
                aria-label={`${war.attackerProvince.name} contra ${war.targetProvince.name}`}
              >
                <div>
                  <strong>
                    {war.attackerProvince.name} ({war.attacker.name}) contra {war.targetProvince.name} (
                    {war.defender.name})
                  </strong>
                  <p className="small">
                    Ataque {number.format(war.attackDamage)} × defesa {number.format(war.defenseDamage)}
                    {endsIn != null && endsIn > 0 ? ` · termina em ${formatDuration(endsIn)}` : ""}
                  </p>
                  {war.mySide && (
                    <p className="muted small">
                      Você luta no {war.mySide === "ATAQUE" ? "ataque" : "defesa"}: {number.format(war.myDamage)} de
                      dano.
                    </p>
                  )}
                </div>
                {(["ATAQUE", "DEFESA"] as WarSide[]).map((side) => {
                  const reason = reasonFor(war, side);
                  const zone = side === "ATAQUE" ? war.attackerProvince : war.targetProvince;
                  const away = wars.location.id !== zone.id && !me.travel && !(war.mySide && war.mySide !== side);
                  return (
                    <div key={side}>
                      <button
                        type="button"
                        className="pol-button"
                        disabled={busy || reason != null}
                        onClick={() => void hit(war, side)}
                      >
                        {side === "ATAQUE" ? "Atacar" : "Defender"}
                      </button>
                      {reason && <span className="muted small"> {reason}</span>}
                      {away && (
                        <button
                          type="button"
                          className="link-button"
                          disabled={busy}
                          onClick={() => void goTo(zone.id)}
                        >
                          Viajar para {zone.name}
                        </button>
                      )}
                    </div>
                  );
                })}
              </li>
            );
          })}
        </ul>
      )}
      {wars.recent.length > 0 && (
        <>
          <h4>Últimas guerras</h4>
          <ul className="rows" aria-label="Últimas guerras">
            {wars.recent.map((war) => (
              <li key={war.id} className="small">
                {war.attackerProvince.name} contra {war.targetProvince.name}:{" "}
                {war.result ? resultLabel[war.result] : ""} ({number.format(war.attackDamage)} ×{" "}
                {number.format(war.defenseDamage)})
              </li>
            ))}
          </ul>
        </>
      )}
      {notice && (
        <p className="muted small" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
