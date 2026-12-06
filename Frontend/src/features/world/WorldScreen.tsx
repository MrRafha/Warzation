import { useCallback, useEffect, useMemo, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { ConnectionState, RealtimeClient } from "../../lib/realtimeClient";
import { MapScreen } from "../map/MapScreen";
import type { Scenario } from "../map/types";
import { getMe, getWorld, getWorldMap, leaveWorld } from "./worldApi";
import { buildWorldOverlay } from "./worldOverlay";
import { dayLabel } from "./types";
import type { PlayerView, WorldMapView, WorldSnapshot, WorldView } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  loadScenario: () => Promise<Scenario>;
  /** Volta ao lobby sem sair do mundo. */
  onBack: () => void;
  /** Chamado depois de sair do mundo. */
  onLeft: () => void;
  /** Canal em tempo real; sem ele, a tela só atualiza ao agir. */
  realtime?: RealtimeClient | null;
};

const REALTIME_LABEL: Record<ConnectionState, string> = {
  connecting: "conectando ao tempo real...",
  open: "ao vivo",
  reconnecting: "reconectando...",
  closed: "tempo real desconectado",
};

const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL", maximumFractionDigits: 0 });

/** Mundo aberto: cabeçalho com a temporada, cartão do jogador e o mapa por país (Docs/05, 4.2 e 4.6). */
export function WorldScreen({ api, worldId, loadScenario, onBack, onLeft, realtime }: Props) {
  const [world, setWorld] = useState<WorldView | null>(null);
  const [map, setMap] = useState<WorldMapView | null>(null);
  const [me, setMe] = useState<PlayerView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [live, setLive] = useState<ConnectionState | null>(null);

  const reload = useCallback(async () => {
    try {
      const [view, ownership, player] = await Promise.all([
        getWorld(api, worldId),
        getWorldMap(api, worldId),
        getMe(api, worldId),
      ]);
      setWorld(view);
      setMap(ownership);
      setMe(player);
      setError(null);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro ao carregar o mundo");
    }
  }, [api, worldId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  // O servidor envia mundo + mapa ao entrar no canal e a cada mudança confirmada.
  useEffect(() => {
    if (!realtime) {
      return;
    }
    const stopState = realtime.onStateChange(setLive);
    const stopMessages = realtime.onMessage((message) => {
      if (message.roomId !== worldId) {
        return;
      }
      if (message.type === "WORLD_STATE") {
        const snapshot = message.payload as WorldSnapshot;
        setWorld(snapshot.world);
        setMap(snapshot.map);
      } else if (message.type === "ERROR") {
        setError((message.payload as { message?: string }).message ?? "Erro no tempo real");
      }
    });
    realtime.joinWorld(worldId);
    realtime.connect();
    return () => {
      stopState();
      stopMessages();
      realtime.disconnect();
    };
  }, [realtime, worldId]);

  const overlay = useMemo(() => (map ? buildWorldOverlay(map, me) : undefined), [map, me]);

  async function leave() {
    setBusy(true);
    try {
      await leaveWorld(api, worldId);
      onLeft();
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro ao sair do mundo");
      setBusy(false);
    }
  }

  const header = (
    <section className="world-header" aria-labelledby="world-title">
      <button type="button" className="link-button" onClick={onBack}>
        ← Mundos
      </button>
      <h2 id="world-title">{world?.name ?? "Mundo"}</h2>
      {world && (
        <p className="muted">
          {dayLabel(world)} · {world.players}/{world.maxPlayers} jogadores
        </p>
      )}
      {live && <p className={`realtime-status ${live}`}>{REALTIME_LABEL[live]}</p>}
      {me && (
        <ul className="player-card" aria-label="Seu jogador">
          <li>
            <span>Nível</span> {me.level}
          </li>
          <li>
            <span>XP</span> {me.xp}
          </li>
          <li>
            <span>HP</span> {me.hp}/{me.maxHp}
          </li>
          <li>
            <span>Dinheiro</span> {money.format(me.money)}
          </li>
          <li>
            <span>Cidadania</span> {me.citizenship.name}
          </li>
          <li>
            <span>Local</span> {me.location.name}
          </li>
        </ul>
      )}
      {world && (
        <ul className="country-slots" aria-label="Países">
          {world.countries.map((country) => (
            <li key={country.id}>
              <span>{country.name}</span>
              <span className="muted">
                {country.players} {country.players === 1 ? "jogador" : "jogadores"} · {country.provinces} prov.
              </span>
            </li>
          ))}
        </ul>
      )}
      <button type="button" className="link-button" onClick={() => void leave()} disabled={busy}>
        Sair do mundo
      </button>
      {error && (
        <p className="lobby-error" role="alert">
          {error}
        </p>
      )}
    </section>
  );

  return <MapScreen loadScenario={loadScenario} aside={header} overlay={overlay} />;
}
