import { CountryChat } from "../chat/CountryChat";
import { FoundingCard } from "../founding/FoundingCard";
import { IndependenceCard } from "../independence/IndependenceCard";
import { MarketTab } from "../market/MarketTab";
import { PressTab } from "../press/PressTab";
import { TransferCard } from "../diplomacy/TransferCard";
import { ArmyTab } from "../military/ArmyTab";
import { getInbox } from "../chat/chatApi";
import { MessagesTab } from "../chat/MessagesTab";
import { useCallback, useEffect, useMemo, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { ConnectionState, RealtimeClient } from "../../lib/realtimeClient";
import { useDeadline } from "../../lib/time";
import { getRules } from "../economy/economyApi";
import { FirstClassStep } from "./FirstClassStep";
import { FactoriesTab } from "../economy/FactoriesTab";
import { NewBadgeNotice } from "../economy/Badges";
import { PlayerStatus } from "../economy/PlayerStatus";
import { PlayerProfile } from "../profile/PlayerProfile";
import { ProfileOpener } from "../profile/PlayerLink";
import { PlayerSearch } from "../profile/PlayerSearch";
import { ProfileSettings } from "../profile/ProfileSettings";
import { TasksCard } from "../tasks/TasksCard";
import { markExplored } from "../tasks/tasksApi";
import { ProfileTab } from "../economy/ProfileTab";
import { ProvinceActions } from "../economy/ProvinceActions";
import { SkillsTab } from "../economy/SkillsTab";
import type { RulesView } from "../economy/types";
import { WorkTab } from "../economy/WorkTab";
import { MapScreen } from "../map/MapScreen";
import { PoliticsTab } from "../politics/PoliticsTab";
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

const TABS = [
  { id: "inicio", label: "Início" },
  { id: "trabalho", label: "Trabalho" },
  { id: "fabricas", label: "Fábricas" },
  { id: "habilidades", label: "Habilidades" },
  { id: "mercado", label: "Mercado" },
  { id: "imprensa", label: "Imprensa" },
  { id: "guerra", label: "Guerra" },
  { id: "mapa", label: "Mapa" },
  { id: "politica", label: "Política" },
  { id: "mensagens", label: "Mensagens" },
  { id: "perfil", label: "Perfil" },
] as const;

type Tab = (typeof TABS)[number]["id"];

/** Prazo mais próximo que muda o estado do jogador: próximo HP, chegada da viagem ou fim do upgrade. */
function nextDeadline(me: PlayerView | null): string | null {
  if (!me) {
    return null;
  }
  const deadlines = [
    me.hp < me.maxHp ? me.regen.nextAt : null,
    me.travel?.arrivesAt ?? null,
    me.skills.upgrade?.endsAt ?? null,
  ].filter((value): value is string => value != null);
  return deadlines.sort((a, b) => Date.parse(a) - Date.parse(b))[0] ?? null;
}

/** Mundo aberto: cabeçalho do jogador e as telas da Etapa A1 em abas (Docs/05, seções 3 e 4). */
export function WorldScreen({ api, worldId, loadScenario, onBack, onLeft, realtime }: Props) {
  const [world, setWorld] = useState<WorldView | null>(null);
  const [map, setMap] = useState<WorldMapView | null>(null);
  const [me, setMe] = useState<PlayerView | null>(null);
  const [rules, setRules] = useState<RulesView | null>(null);
  // Cada aviso COUNTRY_CHAT do tempo real faz o chat do país buscar as mensagens de novo.
  const [chatSignal, setChatSignal] = useState(0);
  // Aviso INBOX: quantas mensagens não lidas, e a caixa busca de novo.
  const [inboxSignal, setInboxSignal] = useState(0);
  const [unread, setUnread] = useState(0);
  const [tab, setTab] = useState<Tab>("inicio");
  /** Perfil de jogador aberto por cima da aba; nulo mostra a aba. */
  const [profileId, setProfileId] = useState<string | null>(null);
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
    if (tab === "mapa") {
      markExplored(api, worldId, "MAPA");
    }
  }, [api, worldId, tab]);

  const reloadMe = useCallback(async () => {
    try {
      setMe(await getMe(api, worldId));
    } catch {
      // O próximo comando ou leitura mostra o erro.
    }
  }, [api, worldId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  useEffect(() => {
    getRules(api).then(setRules, () => setRules(null));
  }, [api]);

  // Quantas mensagens não lidas, para o selo da aba; depois o tempo real atualiza.
  useEffect(() => {
    getInbox(api, worldId).then(
      (inbox) => setUnread(typeof inbox?.unread === "number" ? inbox.unread : 0),
      () => setUnread(0),
    );
  }, [api, worldId]);

  // Contador zerou: pede o estado de novo ao servidor (Docs/05, seção 6).
  useDeadline(nextDeadline(me), reloadMe);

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
      } else if (message.type === "INBOX") {
        setUnread((message.payload as { unread?: number }).unread ?? 0);
        setInboxSignal((value) => value + 1);
      } else if (message.type === "COUNTRY_CHAT") {
        setChatSignal((value) => value + 1);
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
      {world?.notice && (
        <p className="admin-notice" role="status">
          <strong>Aviso do admin:</strong> {world.notice.text}
        </p>
      )}
      {live && <p className={`realtime-status ${live}`}>{REALTIME_LABEL[live]}</p>}
      {me && <PlayerStatus me={me} />}
      {me && <NewBadgeNotice me={me} />}
      {error && (
        <p className="lobby-error" role="alert">
          {error}
        </p>
      )}
    </section>
  );

  const nav = (
    <nav className="tab-bar" aria-label="Telas do mundo">
      {TABS.map((item) => (
        <button
          key={item.id}
          type="button"
          aria-current={tab === item.id ? "page" : undefined}
          onClick={() => {
            setTab(item.id);
            setProfileId(null);
          }}
        >
          {item.id === "mensagens" && unread > 0 ? `${item.label} (${unread})` : item.label}
        </button>
      ))}
    </nav>
  );

  let content = null;
  if (me && me.skills.playerClass.current == null) {
    content = <FirstClassStep api={api} worldId={worldId} me={me} rules={rules} onPlayer={setMe} />;
  } else if (tab === "mapa") {
    content = (
      <MapScreen
        loadScenario={loadScenario}
        overlay={overlay}
        renderSelected={(provinceId) =>
          me && (
            <>
              <ProvinceActions
                api={api}
                worldId={worldId}
                provinceId={provinceId}
                me={me}
                rules={rules}
                onPlayer={setMe}
              />
              <IndependenceCard api={api} worldId={worldId} provinceId={provinceId} onPlayer={setMe} />
            </>
          )
        }
      />
    );
  } else if (me && profileId) {
    content = (
      <PlayerProfile api={api} worldId={worldId} accountId={profileId} onClose={() => setProfileId(null)}
        onPlayer={setMe} />
    );
  } else if (me) {
    const props = { api, worldId, me, rules, onPlayer: setMe };
    if (tab === "trabalho") {
      content = <WorkTab {...props} />;
    } else if (tab === "fabricas") {
      content = <FactoriesTab {...props} />;
    } else if (tab === "habilidades") {
      content = <SkillsTab {...props} />;
    } else if (tab === "imprensa") {
      content = <PressTab api={api} worldId={worldId} myId={me.accountId} />;
    } else if (tab === "mercado") {
      content = <MarketTab api={api} worldId={worldId} me={me} onPlayer={setMe} />;
    } else if (tab === "guerra") {
      content = <ArmyTab api={api} worldId={worldId} me={me} onPlayer={setMe} />;
    } else if (tab === "politica") {
      content = <PoliticsTab {...props} />;
    } else if (tab === "mensagens") {
      content = (
        <MessagesTab
          api={api}
          worldId={worldId}
          me={me}
          rules={rules?.politics ?? null}
          signal={inboxSignal}
          onUnread={setUnread}
        />
      );
    } else if (tab === "perfil") {
      content = (
        <>
          <ProfileTab me={me} />
          <ProfileSettings api={api} worldId={worldId} accountId={me.accountId} />
          <PlayerSearch api={api} worldId={worldId} />
          <TransferCard api={api} worldId={worldId} onPlayer={setMe} />
        </>
      );
    } else {
      content = (
        <section className="tab-panel" aria-label="Início">
          <TasksCard api={api} worldId={worldId} onChanged={() => void reloadMe()} />
          {me.job ? (
            <p className="card">
              Você trabalha numa fábrica em {me.job.province.name}.{" "}
              <button type="button" className="link-button" onClick={() => setTab("trabalho")}>
                Ir trabalhar
              </button>
            </p>
          ) : (
            <p className="card">
              Sem emprego.{" "}
              <button type="button" className="link-button" onClick={() => setTab("trabalho")}>
                Procurar trabalho
              </button>
            </p>
          )}
          {world && (
            <ul className="country-slots card" aria-label="Países">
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
          <FoundingCard api={api} worldId={worldId} me={me} />
          <CountryChat api={api} worldId={worldId} me={me} rules={rules?.politics ?? null} signal={chatSignal} />
          <button type="button" className="link-button" onClick={() => void leave()} disabled={busy}>
            Sair do mundo
          </button>
        </section>
      );
    }
  }

  return (
    <ProfileOpener.Provider value={setProfileId}>
      <div className="world-screen">
        {header}
        {nav}
        {content}
      </div>
    </ProfileOpener.Provider>
  );
}
