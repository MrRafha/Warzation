import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { travel } from "../economy/economyApi";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { PlayerLink } from "../profile/PlayerLink";
import { attackWar, ceasefire, getWars, joinOperation, startAuto, startRevolt, stopAuto } from "./armyApi";
import { WarRoom } from "./WarRoom";
import type { AutoMode, CeasefireAction, EventWarView, WarResult, WarSide, WarView, WarsView } from "./types";

/** Contribuição: quem mais causou dano, com link para o perfil (Oyuncu Profili). */
function Contribution({ top }: { top: WarView["top"] }) {
  if (top.length === 0) return null;
  return (
    <details className="small">
      <summary>Contribuição ({top.length})</summary>
      <ol aria-label="Contribuição">
        {top.map((fighter) => (
          <li key={fighter.accountId}>
            <PlayerLink accountId={fighter.accountId}>{fighter.name ?? fighter.accountId}</PlayerLink>
            {" "}({fighter.side === "ATAQUE" ? "ataque" : "defesa"}): {number.format(fighter.damage)} de dano em{" "}
            {fighter.hits} golpes
          </li>
        ))}
      </ol>
    </details>
  );
}

function eventResult(event: EventWarView): string {
  if (event.result === "EMPATE") return "Empate: o prêmio foi repartido entre todos que lutaram.";
  const winner = event.result === "ATAQUE" ? event.attackLabel : event.defenseLabel;
  const mine = event.mySide == null ? "" : event.result === event.mySide ? " Seu lado venceu." : " Seu lado perdeu.";
  return `Venceu ${winner}.${mine}`;
}

type EventWarProps = {
  event: EventWarView;
  now: number;
  busy: boolean;
  freeReady: boolean;
  hpCost: number;
  hp: number;
  onHit: (side: WarSide) => void;
};

/** Uma guerra de evento (Docs/01, seção 9.4). */
function EventWar({ event, now, busy, freeReady, hpCost, hp, onHit }: EventWarProps) {
  const [choosing, setChoosing] = useState<WarSide | null>(null);
  const endsIn = secondsUntil(event.endsAt, now);
  const open = event.closedAt == null && (endsIn == null || endsIn > 0);
  const label = (side: WarSide) => (side === "ATAQUE" ? event.attackLabel : event.defenseLabel);
  const canHit = !busy && (freeReady || hp >= hpCost);
  return (
    <li className="card" aria-label={event.name}>
      <strong>{event.name}</strong>
      <p className="small">
        {event.attackLabel} {number.format(event.attackDamage)} × {event.defenseLabel}{" "}
        {number.format(event.defenseDamage)} · XP ×{event.xpMultiplier}
        {event.prizeMoney > 0 ? ` · prêmio ${money.format(event.prizeMoney)}` : ""}
        {open && endsIn != null ? ` · termina em ${formatDuration(endsIn)}` : ""}
      </p>
      {event.mySide && (
        <p className="muted small">
          Você luta por {label(event.mySide)}: {number.format(event.myDamage)} de dano.
        </p>
      )}
      {!open && <p className="small">{eventResult(event)}</p>}
      {open && event.mySide && (
        <button type="button" className="pol-button" disabled={!canHit} onClick={() => onHit(event.mySide!)}>
          Golpear por {label(event.mySide)}
        </button>
      )}
      {open && !event.mySide && choosing == null && (
        <div>
          {(["ATAQUE", "DEFESA"] as WarSide[]).map((side) => (
            <button key={side} type="button" className="link-button" disabled={!canHit}
              onClick={() => setChoosing(side)}>
              Lutar por {label(side)}
            </button>
          ))}
        </div>
      )}
      {open && !event.mySide && choosing != null && (
        <div role="group" aria-label="Confirmar lado">
          <p className="small">Lutar por {label(choosing)}? O lado não muda até o fim do evento.</p>
          <button type="button" className="pol-button" disabled={!canHit}
            onClick={() => {
              onHit(choosing);
              setChoosing(null);
            }}>
            Confirmar
          </button>{" "}
          <button type="button" className="link-button" onClick={() => setChoosing(null)}>
            Cancelar
          </button>
        </div>
      )}
      <Contribution top={event.top} />
    </li>
  );
}

type Props = { api: ApiClient; worldId: string; me: PlayerView; onPlayer: (player: PlayerView) => void };

const modeLabel: Record<AutoMode, string> = {
  NORMAL: "Normal: o grátis da hora e mais um com HP; não usa pílula",
  FOCO_TOTAL: "Foco total: a cada 10 min, completa o HP com pílulas",
};

const ceasefireNotice: Record<CeasefireAction, string> = {
  PROPOR: "Cessar-fogo proposto: o outro lado aceita ou recusa.",
  ACEITAR: "Cessar-fogo assinado: a guerra acabou sem vencedor.",
  RECUSAR: "Cessar-fogo recusado.",
  RETIRAR: "Proposta de cessar-fogo retirada.",
};

/** Botões do cessar-fogo para quem negocia: propor; retirar a própria; aceitar ou recusar a do outro lado. */
function ceasefireButtons(war: WarView): [CeasefireAction, string][] {
  if (!war.ceasefireBy) {
    return [["PROPOR", "Propor cessar-fogo"]];
  }
  if (war.ceasefireBy === war.negotiatorFor) {
    return [["RETIRAR", "Retirar proposta de cessar-fogo"]];
  }
  return [
    ["ACEITAR", "Aceitar cessar-fogo"],
    ["RECUSAR", "Recusar cessar-fogo"],
  ];
}

function sideLabel(war: WarView, side: WarSide): string {
  const labels: Record<WarView["kind"], [string, string]> = {
    CONQUISTA: ["Atacar", "Defender"],
    OPERACAO: ["Atacar", "Defender"],
    REVOLTA: ["Lutar pelos rebeldes", "Lutar pelo governo"],
    INDEPENDENCIA: ["Lutar pela independência", "Lutar pelo Estado"],
    EVENTO: ["Atacar", "Defender"],
  };
  return labels[war.kind][side === "ATAQUE" ? 0 : 1];
}

function title(war: WarView): string {
  if (war.kind === "INDEPENDENCIA") {
    return `Independência de ${war.targetProvince.name} (${war.defender.name})`;
  }
  return war.kind === "REVOLTA"
    ? `Revolta em ${war.attacker.name}`
    : `${war.attackerProvince.name} (${war.attacker.name}) contra ${war.targetProvince.name} (${war.defender.name})`;
}

const resultLabel: Record<WarResult, string> = {
  ATAQUE: "o atacante venceu",
  DEFESA: "a defesa resistiu",
  EMPATE: "empate: cessar-fogo",
  SEM_EFEITO: "sem efeito: a província mudou de dono",
  CESSAR_FOGO: "cessar-fogo assinado",
};

/**
 * Guerras do mundo (Docs/01, seção 9.3). Luta quem está na província do lado
 * escolhido: o ataque grátis da hora vem primeiro; depois, cada golpe custa
 * HP. O lado fica fixo depois do primeiro golpe.
 */
export function WarsPanel({ api, worldId, me, onPlayer }: Props) {
  const [wars, setWars] = useState<WarsView | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [mode, setMode] = useState<AutoMode>("NORMAL");
  /** Guerra aberta na sala (Docs/06, T2); nula mostra a lista. */
  const [roomId, setRoomId] = useState<string | null>(null);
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

  const hit = async (warId: string, side: WarSide) => {
    const result = await run(() => attackWar(api, worldId, warId, side));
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

  const refresh = async (command: () => Promise<WarsView>, message: string) => {
    const result = await run(command);
    if (result) {
      setWars(result);
      setNotice(message);
      const player = await run(() => getMe(api, worldId));
      if (player) {
        onPlayer(player);
      }
    }
  };

  /** Lado travado, viagem ou fora da zona: valem para o golpe e para o automático. */
  const zoneReason = (war: WarView, side: WarSide): string | null => {
    const zone = side === "ATAQUE" ? war.attackerProvince : war.targetProvince;
    if (war.mySide && war.mySide !== side) {
      return "Você já luta do outro lado.";
    }
    if (war.kind === "REVOLTA") {
      return wars.country?.id === war.attacker.id ? null : "Na revolta só luta quem é cidadão do país.";
    }
    if (war.kind === "INDEPENDENCIA") {
      return null;
    }
    if (me.travel) {
      return "Em viagem não se luta.";
    }
    if (wars.location.id !== zone.id) {
      return `Para lutar deste lado, esteja em ${zone.name}.`;
    }
    return null;
  };

  const preparing = (war: WarView) => {
    const startsIn = secondsUntil(war.startsAt, now);
    return startsIn != null && startsIn > 0;
  };

  const reasonFor = (war: WarView, side: WarSide): string | null => {
    const startsIn = secondsUntil(war.startsAt, now);
    if (startsIn != null && startsIn > 0) {
      return `Em preparação: a luta começa em ${formatDuration(startsIn)}.`;
    }
    const zone = zoneReason(war, side);
    if (zone) {
      return zone;
    }
    if (!freeReady && me.hp < wars.attackHpCost) {
      return `O golpe custa ${wars.attackHpCost} HP; o grátis volta em ${formatDuration(freeIn ?? 0)}.`;
    }
    return null;
  };

  const roomWar = roomId ? [...wars.active, ...wars.recent].find((war) => war.id === roomId) : undefined;
  if (roomWar) {
    return (
      <div className="card">
        <WarRoom api={api} worldId={worldId} war={roomWar} title={title(roomWar)}
          myAccountId={me.accountId} onBack={() => setRoomId(null)} />
      </div>
    );
  }

  return (
    <div className="card" aria-label="Guerras">
      <h3>Guerras</h3>
      <p className="muted small">
        {freeReady
          ? "Ataque grátis pronto."
          : `Próximo ataque grátis em ${formatDuration(freeIn ?? 0)}; até lá, cada golpe custa ${wars.attackHpCost} HP.`}
      </p>
      {wars.country && (
        <div aria-label="Felicidade do povo">
          <p className="small">
            Felicidade do povo em {wars.country.name}: <strong>{wars.country.happiness.value}</strong> (impostos −
            {wars.country.happiness.taxes}, guerras −{wars.country.happiness.wars}
            {wars.country.happiness.bonus > 0 ? `, bônus +${wars.country.happiness.bonus}` : ""}). Abaixo de{" "}
            {wars.country.revoltBelow}, qualquer cidadão pode abrir revolta.
          </p>
          <button
            type="button"
            className="pol-button"
            disabled={busy || wars.country.revoltProblem != null}
            onClick={() =>
              void refresh(
                () => startRevolt(api, worldId),
                "Revolta aberta: 5 minutos de preparação e 24 horas de luta. Sua força foi o primeiro golpe.",
              )
            }
          >
            Abrir revolta
          </button>
          {wars.country.revoltProblem && <span className="muted small"> Não dá: {wars.country.revoltProblem}.</span>}
        </div>
      )}
      {wars.auto ? (
        <p className="small" role="status" aria-label="Automático">
          {wars.auto.kind === "OPERACAO"
            ? `Na operação militar de ${wars.auto.province.name}`
            : `Automático (${wars.auto.mode === "FOCO_TOTAL" ? "foco total" : "normal"}) no ${
                wars.auto.side === "ATAQUE" ? "ataque" : "defesa"
              } em ${wars.auto.province.name}`}{" "}
          até {new Date(wars.auto.until).toLocaleString("pt-BR")}. Sair da província encerra.{" "}
          <button
            type="button"
            className="link-button"
            disabled={busy}
            onClick={() => void refresh(() => stopAuto(api, worldId), "Automático desligado.")}
          >
            Desligar
          </button>
        </p>
      ) : null}
      <div className="pol-field">
        <label htmlFor="auto-mode">Modo do automático</label>
        <select id="auto-mode" value={mode} onChange={(event) => setMode(event.target.value as AutoMode)}>
          {(Object.keys(modeLabel) as AutoMode[]).map((value) => (
            <option key={value} value={value}>
              {modeLabel[value]}
            </option>
          ))}
        </select>
        <span className="pol-help">
          Dura 24 h e é grátis; só um automático ou operação por vez. Pílulas: {wars.pills}.
        </span>
      </div>
      {wars.active.length === 0 ? (
        <p className="muted">
          Nenhuma guerra em andamento. A guerra começa por lei de Autorização de guerra no parlamento.
        </p>
      ) : (
        <ul className="rows" aria-label="Guerras em andamento">
          {wars.active.map((war) => {
            const endsIn = secondsUntil(war.endsAt, now);
            return (
              <li key={war.id} className="card" aria-label={title(war)}>
                <div>
                  <strong>{title(war)}</strong>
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
                  <Contribution top={war.top} />
                  <button type="button" className="link-button" onClick={() => setRoomId(war.id)}>
                    Abrir a guerra
                  </button>
                  {war.kind === "CONQUISTA" && war.ceasefireBy && (
                    <p className="small" role="status">
                      {war.ceasefireBy === war.attacker.id ? war.attacker.name : war.defender.name} propôs cessar-fogo.
                    </p>
                  )}
                  {war.kind === "CONQUISTA" && war.negotiatorFor && (
                    <div aria-label="Cessar-fogo">
                      {ceasefireButtons(war).map(([action, label]) => (
                        <button
                          key={action}
                          type="button"
                          className="link-button"
                          disabled={busy || (action === "PROPOR" && preparing(war))}
                          onClick={() =>
                            void refresh(() => ceasefire(api, worldId, war.id, action), ceasefireNotice[action])
                          }
                        >
                          {label}
                        </button>
                      ))}
                      {!war.ceasefireBy && preparing(war) && (
                        <span className="muted small"> Na preparação não há cessar-fogo.</span>
                      )}
                    </div>
                  )}
                </div>
                {(["ATAQUE", "DEFESA"] as WarSide[]).map((side) => {
                  const reason = reasonFor(war, side);
                  const zone = side === "ATAQUE" ? war.attackerProvince : war.targetProvince;
                  const away =
                    war.kind === "CONQUISTA" &&
                    wars.location.id !== zone.id &&
                    !me.travel &&
                    !(war.mySide && war.mySide !== side);
                  return (
                    <div key={side}>
                      <button
                        type="button"
                        className="pol-button"
                        disabled={busy || reason != null}
                        onClick={() => void hit(war.id, side)}
                      >
                        {sideLabel(war, side)}
                      </button>
                      <button
                        type="button"
                        className="link-button"
                        disabled={busy || zoneReason(war, side) != null}
                        onClick={() =>
                          void refresh(
                            () => startAuto(api, worldId, war.id, side, mode),
                            "Automático ligado: os golpes saem sozinhos enquanto você fica na província.",
                          )
                        }
                      >
                        Automático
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
      {(wars.events ?? []).length > 0 && (
        <div aria-label="Guerras de evento">
          <h4>Guerras de evento</h4>
          <p className="muted small">
            De qualquer lugar, sem efeito no mapa. Escolha um lado: ele não muda até o fim. O prêmio vai para o lado
            que causar mais dano, repartido pela porcentagem do dano de cada um.
          </p>
          <ul className="rows">
            {wars.events.map((event) => (
              <EventWar key={event.id} event={event} now={now} busy={busy} freeReady={freeReady}
                hpCost={wars.attackHpCost} hp={me.hp} onHit={(side) => void hit(event.id, side)} />
            ))}
          </ul>
        </div>
      )}
      <div aria-label="Operação militar">
        <h4>Operação militar em {wars.location.name}</h4>
        <p className="muted small">
          Sempre aberta em cada província, sem efeito no mapa: por 24 h, um golpe por hora com o ataque grátis, só por
          XP. Usar o grátis à mão adia o golpe da operação.
        </p>
        {wars.operation && (
          <p className="small">
            Dano da operação: {number.format(wars.operation.damage)}; o seu: {number.format(wars.operation.myDamage)}.
          </p>
        )}
        {wars.operation && <Contribution top={wars.operation.top} />}
        {wars.auto?.kind !== "OPERACAO" && (
          <button
            type="button"
            className="pol-button"
            disabled={busy || me.travel != null}
            onClick={() =>
              void refresh(() => joinOperation(api, worldId), "Você entrou na operação militar desta província.")
            }
          >
            Entrar na operação
          </button>
        )}
      </div>
      {wars.recent.length > 0 && (
        <>
          <h4>Últimas guerras</h4>
          <ul className="rows" aria-label="Últimas guerras">
            {wars.recent.map((war) => (
              <li key={war.id} className="small">
                {title(war)}: {war.result ? resultLabel[war.result] : ""} ({number.format(war.attackDamage)} ×{" "}
                {number.format(war.defenseDamage)}){" "}
                <button type="button" className="link-button" onClick={() => setRoomId(war.id)}>
                  Abrir
                </button>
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
