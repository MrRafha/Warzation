import { useCallback, useEffect, useState, type FormEvent } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { ErrorState } from "../states/States";
import { PlayerLink } from "../profile/PlayerLink";
import { getWarRoom, postWarChat, reportWarChat } from "./armyApi";
import type { WarRoomView, WarSide, WarView } from "./types";

/** Cores dos lados, tokens do design system: laranja ataque, azul defesa. */
const SIDE_COLOR: Record<WarSide, string> = { ATAQUE: "var(--attack)", DEFESA: "var(--defense)" };

/** O chat e os números da sala se atualizam enquanto ela está aberta. */
const REFRESH_MS = 15_000;

type Props = {
  api: ApiClient;
  worldId: string;
  war: WarView;
  title: string;
  /** Conta do jogador: a própria mensagem não tem ⚑. */
  myAccountId: string;
  onBack: () => void;
};

function hourLabel(iso: string): string {
  return new Date(iso).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}

/**
 * Sala da guerra (Docs/06, T2): placar com barra, pódio, danos por jogador e
 * por partido, gráfico de dano por hora e o chat da guerra.
 */
export function WarRoom({ api, worldId, war, title, myAccountId, onBack }: Props) {
  const [room, setRoom] = useState<WarRoomView | null>(null);
  const [view, setView] = useState<"jogadores" | "partidos">("jogadores");
  const [text, setText] = useState("");
  const [failed, setFailed] = useState(false);
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getWarRoom(api, worldId, war.id).then(
      (found) => {
        if (found && Array.isArray(found.fighters)) {
          setRoom(found);
          setFailed(false);
        } else {
          setFailed(true);
        }
      },
      () => setFailed(true),
    );
  }, [api, worldId, war.id]);

  useEffect(() => {
    load();
    const timer = window.setInterval(load, REFRESH_MS);
    return () => window.clearInterval(timer);
  }, [load]);

  const sideName = (side: WarSide) => (side === "ATAQUE" ? war.attacker.name : war.defender.name);
  const total = war.attackDamage + war.defenseDamage;
  const attackShare = total === 0 ? 50 : Math.round((war.attackDamage * 100) / total);

  async function send(event: FormEvent) {
    event.preventDefault();
    const body = text.trim();
    if (!body) {
      return;
    }
    const result = await run(() => postWarChat(api, worldId, war.id, body));
    if (result) {
      setRoom(result.room);
      setText("");
    }
  }

  return (
    <section className="war-room" aria-label="Sala da guerra">
      <button type="button" className="wars-link war-back" onClick={onBack}>
        ‹ Voltar às guerras
      </button>
      <div className="card war-score" aria-label="Placar">
        <h3 className="lbl">{title}</h3>
        <div className="war-score-sides">
          <div>
            <p className="lbl atk">{sideName("ATAQUE")} · ataque</p>
            <p className="fig atk war-score-n">{number.format(war.attackDamage)}</p>
          </div>
          <div>
            <p className="lbl def">{sideName("DEFESA")} · defesa</p>
            <p className="fig def war-score-n">{number.format(war.defenseDamage)}</p>
          </div>
        </div>
        <div
          className="war-score-bar"
          role="img"
          aria-label={`Ataque com ${attackShare}% do dano, defesa com ${100 - attackShare}%`}
        >
          <span style={{ width: `${attackShare}%`, background: SIDE_COLOR.ATAQUE }} />
          <span style={{ width: `${100 - attackShare}%`, background: SIDE_COLOR.DEFESA }} />
        </div>
      </div>

      {!room ? (
        failed ? (
          <ErrorState message="Não deu para carregar a sala da guerra." onRetry={load} />
        ) : (
          <p className="muted">Carregando a guerra...</p>
        )
      ) : (
        <>
          <Podium room={room} />
          <div role="tablist" aria-label="Danos" className="war-tabs">
            {(["jogadores", "partidos"] as const).map((id) => (
              <button key={id} type="button" role="tab" aria-selected={view === id} onClick={() => setView(id)}>
                {id === "jogadores" ? "Jogadores" : "Por partido"}
              </button>
            ))}
          </div>
          {view === "jogadores" ? (
            <ol className="war-list" aria-label="Danos por jogador">
              {room.fighters.map((fighter) => (
                <li key={fighter.accountId}>
                  <span className="war-side-dot" style={{ background: SIDE_COLOR[fighter.side] }} aria-hidden />
                  <PlayerLink accountId={fighter.accountId}>
                    {fighter.partyAcronym ? `[${fighter.partyAcronym}] ` : ""}
                    {fighter.name ?? fighter.accountId}
                  </PlayerLink>
                  <span className="muted small">{fighter.side === "ATAQUE" ? "ataque" : "defesa"}</span>
                  <strong>{number.format(fighter.damage)}</strong>
                </li>
              ))}
              {room.fighters.length === 0 && <li className="muted">Ninguém lutou ainda.</li>}
            </ol>
          ) : (
            <ol className="war-list" aria-label="Danos por partido">
              {room.parties.map((party) => (
                <li key={`${party.side}:${party.partyId ?? ""}`}>
                  <span className="war-side-dot" style={{ background: SIDE_COLOR[party.side] }} aria-hidden />
                  <span>
                    {party.acronym ? `[${party.acronym}] ` : ""}
                    {party.name}
                  </span>
                  <span className="muted small">
                    {party.side === "ATAQUE" ? "ataque" : "defesa"} · {party.fighters}{" "}
                    {party.fighters === 1 ? "lutador" : "lutadores"}
                  </span>
                  <strong>{number.format(party.damage)}</strong>
                </li>
              ))}
              {room.parties.length === 0 && <li className="muted">Ninguém lutou ainda.</li>}
            </ol>
          )}
          <HourChart room={room} sideName={sideName} />
          <WarChat
            room={room}
            text={text}
            busy={busy}
            myAccountId={myAccountId}
            onText={setText}
            onSend={send}
            onReport={(messageId) =>
              void run(() => reportWarChat(api, worldId, war.id, messageId)).then((found) => found && setRoom(found))
            }
          />
          <ErrorLine message={error} />
        </>
      )}
    </section>
  );
}

function Podium({ room }: { room: WarRoomView }) {
  const top = room.fighters.slice(0, 3);
  if (top.length === 0) {
    return null;
  }
  return (
    <ol className="war-podium" aria-label="Pódio">
      {top.map((fighter, index) => (
        <li key={fighter.accountId} className={`war-podium-${index + 1}`}>
          <span className="war-podium-place">{index + 1}º</span>
          <PlayerLink accountId={fighter.accountId}>{fighter.name ?? fighter.accountId}</PlayerLink>
          <span className="small">
            <span className="war-side-dot" style={{ background: SIDE_COLOR[fighter.side] }} aria-hidden />
            {number.format(fighter.damage)}
          </span>
        </li>
      ))}
    </ol>
  );
}

/** Barras agrupadas: dano de cada lado por hora, com legenda, dica ao passar o mouse e tabela. */
function HourChart({ room, sideName }: { room: WarRoomView; sideName: (side: WarSide) => string }) {
  const hours = room.hours.slice(-24);
  if (hours.length === 0) {
    return null;
  }
  const max = Math.max(1, ...hours.flatMap((h) => [h.attack, h.defense]));
  const height = 120;
  const bar = 8;
  const gap = 2;
  const group = bar * 2 + gap + 10;
  const width = Math.max(hours.length * group, 120);
  const scale = (value: number) => Math.max(value > 0 ? 2 : 0, Math.round((value / max) * (height - 4)));
  return (
    <figure className="war-chart" aria-labelledby="war-chart-title">
      <figcaption id="war-chart-title">
        <strong>Dano por hora</strong>
        <span className="war-legend">
          {(["ATAQUE", "DEFESA"] as WarSide[]).map((side) => (
            <span key={side}>
              <span className="war-side-dot" style={{ background: SIDE_COLOR[side] }} aria-hidden />
              {sideName(side)}
            </span>
          ))}
        </span>
      </figcaption>
      <div className="war-chart-scroll">
        <svg width={width} height={height + 18} role="img" aria-label="Gráfico de dano por hora">
          <line x1={0} x2={width} y1={height} y2={height} className="war-chart-axis" />
          {hours.map((h, i) => {
            const x = i * group + 5;
            return (
              <g key={h.hour}>
                {(["ATAQUE", "DEFESA"] as WarSide[]).map((side, k) => {
                  const value = side === "ATAQUE" ? h.attack : h.defense;
                  const size = scale(value);
                  return (
                    <rect
                      key={side}
                      x={x + k * (bar + gap)}
                      y={height - size}
                      width={bar}
                      height={size}
                      rx={2}
                      style={{ fill: SIDE_COLOR[side] }}
                    >
                      <title>{`${hourLabel(h.hour)} · ${sideName(side)}: ${number.format(value)}`}</title>
                    </rect>
                  );
                })}
                {(i % 3 === 0 || hours.length <= 6) && (
                  <text x={x + bar} y={height + 14} textAnchor="middle" className="war-chart-label">
                    {hourLabel(h.hour)}
                  </text>
                )}
              </g>
            );
          })}
        </svg>
      </div>
      <details className="small">
        <summary>Ver em tabela</summary>
        <table className="war-chart-table">
          <thead>
            <tr>
              <th scope="col">Hora</th>
              <th scope="col">{sideName("ATAQUE")}</th>
              <th scope="col">{sideName("DEFESA")}</th>
            </tr>
          </thead>
          <tbody>
            {hours.map((h) => (
              <tr key={h.hour}>
                <td>{hourLabel(h.hour)}</td>
                <td>{number.format(h.attack)}</td>
                <td>{number.format(h.defense)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}

type ChatProps = {
  room: WarRoomView;
  text: string;
  busy: boolean;
  myAccountId: string;
  onText: (text: string) => void;
  onSend: (event: FormEvent) => void;
  onReport: (messageId: string) => void;
};

function WarChat({ room, text, busy, myAccountId, onText, onSend, onReport }: ChatProps) {
  const { chat } = room;
  // Denunciar pede confirmação (Docs/06, seção 1.5): o primeiro toque marca, o segundo envia.
  const [confirming, setConfirming] = useState<string | null>(null);
  return (
    <section className="war-chat" aria-labelledby="war-chat-title">
      <h4 id="war-chat-title">Chat da guerra</h4>
      <ul aria-label="Mensagens da guerra">
        {chat.messages.map((message) => (
          <li key={message.id}>
            <PlayerLink accountId={message.author.accountId}>
              {message.author.name ?? message.author.accountId}
            </PlayerLink>
            <span className="muted small"> {hourLabel(message.postedAt)}</span>
            {message.author.accountId !== myAccountId &&
              (message.reportedByMe ? (
                <span className="muted small war-chat-report"> ⚑ denunciada</span>
              ) : confirming === message.id ? (
                <span className="war-chat-report">
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => {
                      setConfirming(null);
                      onReport(message.id);
                    }}
                  >
                    Confirmar denúncia
                  </button>{" "}
                  <button type="button" className="link-button" onClick={() => setConfirming(null)}>
                    Cancelar
                  </button>
                </span>
              ) : (
                <button
                  type="button"
                  className="link-button war-chat-report"
                  aria-label={`Denunciar mensagem de ${message.author.name ?? message.author.accountId}`}
                  onClick={() => setConfirming(message.id)}
                >
                  ⚑
                </button>
              ))}
            <p>{message.body}</p>
          </li>
        ))}
        {chat.messages.length === 0 && <li className="muted">Ninguém escreveu ainda.</li>}
      </ul>
      {chat.open ? (
        <form className="war-chat-form" onSubmit={onSend}>
          <label htmlFor="war-chat-text" className="frame-sr-only">
            Mensagem para a guerra
          </label>
          <input
            id="war-chat-text"
            value={text}
            maxLength={1000}
            placeholder="Escreva para quem está nesta guerra"
            onChange={(event) => onText(event.target.value)}
          />
          <button type="submit" className="pol-button" disabled={busy || !text.trim()}>
            Enviar
          </button>
        </form>
      ) : (
        <p className="muted small">A guerra acabou: o chat está fechado.</p>
      )}
    </section>
  );
}
