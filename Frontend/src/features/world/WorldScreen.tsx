import { CountryChat } from "../chat/CountryChat";
import { FoundingCard } from "../founding/FoundingCard";
import { IndependenceCard } from "../independence/IndependenceCard";
import { MarketTab } from "../market/MarketTab";
import { AuctionsSection } from "../market/AuctionsSection";
import { MoneyHistory } from "../economy/MoneyHistory";
import { ProvincePeople } from "../map/ProvincePeople";
import { CountryPage, PartyPage } from "../politics/PublicPages";
import { PressTab } from "../press/PressTab";
import { ArmyTab } from "../military/ArmyTab";
import { getInbox } from "../chat/chatApi";
import { MessagesTab } from "../chat/MessagesTab";
import { useCallback, useEffect, useMemo, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { ConnectionState, RealtimeClient } from "../../lib/realtimeClient";
import { useDeadline } from "../../lib/time";
import { getRules } from "../economy/economyApi";
import { FirstClassStep } from "./FirstClassStep";
import { HomeSkeleton } from "../states/States";
import { FoundationScreen } from "../founding/FoundationScreen";
import { NotificationsScreen, useUnreadNotifications } from "../notifications/NotificationsScreen";
import { markTourDone, tourDone, TutorialTour } from "./TutorialTour";
import { FactoriesTab } from "../economy/FactoriesTab";
import { NewBadgeNotice } from "../economy/Badges";
import { PlayerProfile } from "../profile/PlayerProfile";
import { ProfileOpener } from "../profile/PlayerLink";
import { IdentityCard } from "../profile/IdentityCard";
import { ProfileSettings } from "../profile/ProfileSettings";
import { TasksCard } from "../tasks/TasksCard";
import { getTasks, markExplored } from "../tasks/tasksApi";
import {
  BottomTabs,
  ChatButton,
  ChatDock,
  ChatPanel,
  INNER,
  ResourceChips,
  SideMenu,
  SearchField,
  SideRail,
  TopBarExtras,
  TOP_ICONS,
  TopBar,
  useWide,
  TopButton,
  type ChatRoom,
  type InnerId,
  type TabId,
} from "./frame/Frame";
import { GlobalSearch } from "./frame/GlobalSearch";
import { LevelUpDialog, useLevelUp } from "./frame/LevelUp";
import { HomeScreen } from "../home/HomeScreen";
import { WarehouseCard } from "../economy/WarehouseCard";
import { money, number } from "../economy/format";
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
import type { PlayerView, WorldMapView, WorldSnapshot, WorldView } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  loadScenario: () => Promise<Scenario>;
  /** Volta ao lobby sem sair do mundo. */
  onBack: () => void;
  /** Chamado depois de sair do mundo. */
  onLeft: () => void;
  /** Sair da conta (encerra a sessão neste navegador). */
  onSignOut?: () => void;
  /** Canal em tempo real; sem ele, a tela só atualiza ao agir. */
  realtime?: RealtimeClient | null;
};

const REALTIME_LABEL: Record<ConnectionState, string> = {
  connecting: "conectando ao tempo real...",
  open: "ao vivo",
  reconnecting: "reconectando...",
  closed: "tempo real desconectado",
};

/** Telas de Negócios: trabalho e fábricas lado a lado em abas internas. */
type BusinessView = "trabalho" | "fabricas";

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
export function WorldScreen({ api, worldId, loadScenario, onBack, onLeft, onSignOut, realtime }: Props) {
  const [world, setWorld] = useState<WorldView | null>(null);
  const [map, setMap] = useState<WorldMapView | null>(null);
  const [me, setMe] = useState<PlayerView | null>(null);
  const { levelUp, closeLevelUp } = useLevelUp(me?.level);
  const [rules, setRules] = useState<RulesView | null>(null);
  // Cada aviso COUNTRY_CHAT do tempo real faz o chat do país buscar as mensagens de novo.
  const [chatSignal, setChatSignal] = useState(0);
  // Aviso INBOX: quantas mensagens não lidas, e a caixa busca de novo.
  const [inboxSignal, setInboxSignal] = useState(0);
  const [unread, setUnread] = useState(0);
  const [tab, setTab] = useState<TabId>("inicio");
  /** Tela interna aberta pelo menu ou pela barra de cima; nula mostra a aba. */
  const [inner, setInner] = useState<InnerId | null>(null);
  const [business, setBusiness] = useState<BusinessView>("trabalho");
  const [menuOpen, setMenuOpen] = useState(false);
  const [tour, setTour] = useState<number | null>(null);
  const [notifCount, setNotifCount] = useUnreadNotifications(api, worldId);
  const wide = useWide();
  const [missionsLeft, setMissionsLeft] = useState(0);
  /** Central de chat flutuante (M4): sala aberta, ou nula fechada. */
  const [chatRoom, setChatRoom] = useState<ChatRoom | null>(null);
  /** Avisos do chat do país chegados com a sala do país fechada. */
  const [countryNew, setCountryNew] = useState(0);
  const countryOpen = chatRoom === "pais";
  const [searchOpen, setSearchOpen] = useState(false);
  /** Província que o mapa abre selecionada (vinda da busca). */
  const [mapFocus, setMapFocus] = useState<string | null>(null);
  /** Perfil de jogador aberto por cima da aba; nulo mostra a aba. */
  const [profileId, setProfileId] = useState<string | null>(null);
  /** Página de outro país ou partido (Docs/06, T5), por cima da tela. */
  const [page, setPage] = useState<{ kind: "pais" | "partido"; id: string } | null>(null);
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
    if (tab === "mapa" && !inner) {
      markExplored(api, worldId, "MAPA");
    }
  }, [api, worldId, tab, inner]);

  // Sala do país aberta: as novas foram vistas.
  useEffect(() => {
    if (countryOpen) {
      setCountryNew(0);
    }
  }, [countryOpen, chatSignal]);

  /** Missões do dia ainda não resgatadas: o contador do menu (Docs/06, seção 1.3). */
  const reloadMissions = useCallback(() => {
    try {
      getTasks(api, worldId).then(
        (tasks) => setMissionsLeft(tasks?.daily?.filter((task) => !task.claimed).length ?? 0),
        () => setMissionsLeft(0),
      );
    } catch {
      setMissionsLeft(0);
    }
  }, [api, worldId]);

  useEffect(() => {
    reloadMissions();
  }, [reloadMissions]);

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
        setCountryNew((value) => value + 1);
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

  function openTab(next: TabId) {
    if (next !== "mapa") {
      setMapFocus(null);
    }
    setTab(next);
    setInner(null);
    setProfileId(null);
    setPage(null);
  }

  function open(id: InnerId | TabId) {
    setMenuOpen(false);
    setProfileId(null);
    setPage(null);
    if (id in INNER) {
      setInner(id as InnerId);
    } else {
      openTab(id as TabId);
    }
  }

  /** País: o próprio abre a página do país com as ações; outro abre só para ler. */
  function openCountry(countryId: string) {
    if (me && countryId === me.citizenship.id) {
      open("pais");
    } else {
      setProfileId(null);
      setPage({ kind: "pais", id: countryId });
    }
  }

  /** Partido: o próprio abre a tela do partido; outro abre só para ler. */
  function openParty(partyId: string) {
    if (me?.party?.id === partyId) {
      open("partido");
    } else {
      setProfileId(null);
      setPage({ kind: "partido", id: partyId });
    }
  }

  // Avisos que valem para todas as telas: aviso do admin, tempo real, insígnia nova e erros.
  const notices = (
    <div className="frame-notices">
      {world?.notice && (
        <p className="admin-notice" role="status">
          <strong>Aviso do admin:</strong> {world.notice.text}
        </p>
      )}
      {live && live !== "open" && <p className={`realtime-status ${live}`}>{REALTIME_LABEL[live]}</p>}
      {me && <NewBadgeNotice me={me} />}
      {error && (
        <p className="lobby-error" role="alert">
          {error}
        </p>
      )}
    </div>
  );

  const firstClass = me != null && me.skills.playerClass.current == null;
  let top = null;
  let content = null;
  if (firstClass && me) {
    top = <TopBar title="Perfil" />;
    content = (
      <>
        <ProfileTab me={me} />
        <FirstClassStep
          api={api}
          worldId={worldId}
          me={me}
          rules={rules}
          onPlayer={(player) => {
            setMe(player);
            if (!tourDone(player.accountId)) {
              setTour(0);
            }
          }}
        />
      </>
    );
  } else if (me && profileId) {
    top = <TopBar title="Perfil do jogador" onBack={() => setProfileId(null)} />;
    content = (
      <PlayerProfile api={api} worldId={worldId} accountId={profileId} onClose={() => setProfileId(null)}
        onPlayer={setMe} />
    );
  } else if (me && page) {
    top = <TopBar title={page.kind === "pais" ? "País" : "Partido"} onBack={() => setPage(null)} />;
    content =
      page.kind === "pais" ? (
        <CountryPage key={page.id} api={api} worldId={worldId} countryId={page.id} onParty={openParty} />
      ) : (
        <PartyPage key={page.id} api={api} worldId={worldId} partyId={page.id} />
      );
  } else if (me && inner) {
    top = <TopBar title={INNER[inner]} onBack={() => setInner(null)} />;
    const props = { api, worldId, me, rules, onPlayer: setMe };
    if (inner === "missoes") {
      content = <TasksCard api={api} worldId={worldId} onChanged={() => { void reloadMe(); reloadMissions(); }} />;
    } else if (inner === "quartel") {
      content = <ArmyTab api={api} worldId={worldId} me={me} onPlayer={setMe} />;
    } else if (inner === "mercado") {
      content = <MarketTab api={api} worldId={worldId} me={me} onPlayer={setMe} />;
    } else if (inner === "fundacao") {
      content = <FoundationScreen api={api} worldId={worldId} me={me} />;
    } else if (inner === "notificacoes") {
      content = (
        <NotificationsScreen
          api={api}
          worldId={worldId}
          onUnread={setNotifCount}
          onOpen={(screen) => {
            if (screen === "guerras" || screen === "negocios" || screen === "imprensa" || screen === "perfil" || screen === "inicio") {
              openTab(screen);
            } else {
              open(screen as InnerId);
            }
          }}
        />
      );
    } else if (inner === "historico") {
      content = <MoneyHistory api={api} worldId={worldId} />;
    } else if (inner === "leiloes") {
      content = <AuctionsSection api={api} worldId={worldId} />;
    } else if (inner === "mensagens") {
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
    } else if (inner === "declarar") {
      // Declarar guerra abre a proposta de autorização de guerra no parlamento (Docs/06, L5).
      content = (
        <PoliticsTab key="declarar" {...props} initialSection="parlamento" proposeKind="AUTORIZACAO_DE_GUERRA" />
      );
    } else {
      const section = inner === "parlamento" ? "parlamento" : inner === "eleicoes" ? "eleicao"
        : inner === "partido" ? "partido" : inner === "diplomacia" ? "diplomacia" : "pais";
      content = <PoliticsTab key={section} {...props} initialSection={section} />;
    }
  } else if (tab === "mapa") {
    top = (
      <TopBar title="Mapa">
        {!wide && map && <span className="sm mut frame-top-note">{map.provinces.length} províncias</span>}
      </TopBar>
    );
    content = (
      <MapScreen
        key={mapFocus ?? "mapa"}
        initialSelectedId={mapFocus}
        loadScenario={loadScenario}
        overlay={overlay}
        renderSelected={(provinceId) =>
          me && (
            <>
              <ProvincePeople
                api={api}
                worldId={worldId}
                provinceId={provinceId}
                countryId={map?.provinces.find((p) => p.id === provinceId)?.countryId ?? null}
                countryName={
                  map?.countries.find((c) => c.id === map?.provinces.find((p) => p.id === provinceId)?.countryId)
                    ?.name ?? null
                }
                onCountry={openCountry}
                onParty={openParty}
              />
              <ProvinceActions
                api={api}
                worldId={worldId}
                provinceId={provinceId}
                me={me}
                rules={rules}
                onPlayer={setMe}
              />
              {/* A declaração é de quem está na província (Docs/01, independência). */}
              {me.location.id === provinceId && (
                <IndependenceCard api={api} worldId={worldId} provinceId={provinceId} onPlayer={setMe} />
              )}
            </>
          )
        }
      />
    );
  } else if (me) {
    const props = { api, worldId, me, rules, onPlayer: setMe };
    if (tab === "negocios") {
      top = (
        <TopBar title="Negócios">
          <button
            type="button"
            className="frame-wallet"
            aria-label={`Saldo ${money.format(me.money)}: abrir o histórico econômico`}
            onClick={() => open("historico")}
          >
            {money.format(me.money)} · {number.format(me.diamonds)} diamantes
          </button>
        </TopBar>
      );
      content = (
        <>
          <WarehouseCard me={me} onMarket={() => open("mercado")} onAuctions={() => open("leiloes")} />
          <nav className="frame-subtabs" aria-label="Seções de Negócios">
            <button type="button" aria-current={business === "trabalho" ? "page" : undefined}
              onClick={() => setBusiness("trabalho")}>
              Fábricas da região
            </button>
            <button type="button" aria-current={business === "fabricas" ? "page" : undefined}
              onClick={() => setBusiness("fabricas")}>
              Minhas fábricas
            </button>
          </nav>
          {business === "trabalho" ? <WorkTab {...props} /> : <FactoriesTab {...props} />}
        </>
      );
    } else if (tab === "imprensa") {
      top = <TopBar title="Imprensa" />;
      content = <PressTab api={api} worldId={worldId} myId={me.accountId} />;
    } else if (tab === "guerras") {
      top = (
        <TopBar title="Guerras">
          <button type="button" className="btn sm" onClick={() => open("declarar")}>
            Declarar guerra
          </button>
        </TopBar>
      );
      content = (
        <ArmyTab api={api} worldId={worldId} me={me} onPlayer={setMe} mode="guerras"
          onOpenQuartel={() => open("quartel")} />
      );
    } else if (tab === "perfil") {
      top = <TopBar title="Perfil" />;
      content = (
        <>
          <ProfileTab me={me} onCountry={() => open("pais")} onParty={() => open("partido")} />
          <SkillsTab {...props} />
          <IdentityCard api={api} worldId={worldId} me={me} rules={rules} onPlayer={setMe} />
          <ProfileSettings api={api} worldId={worldId} accountId={me.accountId} />
        </>
      );
    } else {
      top = (
        <TopBar
          title={
            <>
              <span id="world-title">Início</span>
            </>
          }
        >
          {!wide && (
            <>
              <TopButton label="Buscar" onClick={() => setSearchOpen(true)}>
                {TOP_ICONS.busca}
              </TopButton>
              <TopButton label="Notificações" count={notifCount} onClick={() => open("notificacoes")}>
                {TOP_ICONS.sino}
              </TopButton>
              <TopButton label="Mensagens" count={unread} onClick={() => open("mensagens")}>
                {TOP_ICONS.mensagens}
              </TopButton>
              <TopButton label="Menu" count={missionsLeft} onClick={() => setMenuOpen(true)}>
                {TOP_ICONS.menu}
              </TopButton>
            </>
          )}
        </TopBar>
      );
      content = (
        <>
          <HomeScreen
            api={api}
            worldId={worldId}
            me={me}
            onCountry={() => open("pais")}
            onMoney={() => open("historico")}
            onWork={() => openTab("negocios")}
            wide={wide}
            extra={<FoundingCard api={api} worldId={worldId} me={me} />}
            chatPreview={
              wide ? null : (
                <button type="button" className="card home-chat" onClick={() => setChatRoom("pais")}>
                  <span className="lbl">Chat · {me.citizenship.name}</span>
                  <span className="sm mut">Abrir o chat do país</span>
                  {countryNew > 0 && <span className="frame-badge">{countryNew}</span>}
                </button>
              )
            }
          />
          <button type="button" className="link-button home-back" onClick={onBack}>
            Voltar à tela de entrada
          </button>
        </>
      );
    }
  }

  const extras =
    wide && me ? (
      <>
        <SearchField onOpen={() => setSearchOpen(true)} />
        <ResourceChips me={me} onOpen={() => open("historico")} />
        <span className="frame-top-buttons">
          <TopButton label="Notificações" count={notifCount} onClick={() => open("notificacoes")}>
            {TOP_ICONS.sino}
          </TopButton>
          <TopButton label="Mensagens" count={unread} onClick={() => open("mensagens")}>
            {TOP_ICONS.mensagens}
          </TopButton>
        </span>
      </>
    ) : null;
  const chatBody =
    me &&
    ((wide ? (chatRoom ?? "pais") : chatRoom) === "pais" ? (
      <CountryChat api={api} worldId={worldId} me={me} rules={rules?.politics ?? null} signal={chatSignal} />
    ) : (
      <MessagesTab
        api={api}
        worldId={worldId}
        me={me}
        rules={rules?.politics ?? null}
        signal={inboxSignal}
        onUnread={setUnread}
      />
    ));

  return (
    <ProfileOpener.Provider value={setProfileId}>
      <TopBarExtras.Provider value={extras}>
      <div
        className={`world-screen frame${tab === "mapa" && !inner && !profileId && !page ? " frame-map" : ""}${wide && !firstClass ? " frame-wide" : ""}`}
      >
        {top}
        {notices}
        <main className="frame-body">{content ?? (me ? null : <HomeSkeleton worldName={world?.name} />)}</main>
        {tour != null && me && (
          <TutorialTour
            step={tour}
            onStep={setTour}
            onTab={openTab}
            onClose={() => {
              markTourDone(me.accountId);
              setTour(null);
            }}
          />
        )}
        {!firstClass && !wide && (
          <BottomTabs active={inner || profileId || page ? null : tab} onSelect={openTab} />
        )}
        {!firstClass && wide && (
          <SideRail
            me={me}
            active={inner || profileId || page ? null : tab}
            missionsLeft={missionsLeft}
            unread={unread}
            onSelect={openTab}
            onOpen={open}
            onLeave={() => void leave()}
            onSignOut={onSignOut}
            leaving={busy}
          />
        )}
        {!firstClass && wide && me && (
          <ChatDock room={chatRoom ?? "pais"} onRoom={setChatRoom} countryNew={countryNew} dmUnread={unread}>
            {chatBody}
          </ChatDock>
        )}
        {!firstClass && !wide && me && (
          <ChatButton unread={unread + countryNew} onClick={() => setChatRoom((room) => (room ? null : "pais"))} />
        )}
        {!wide && chatRoom && me && (
          <ChatPanel
            room={chatRoom}
            onRoom={setChatRoom}
            countryNew={countryNew}
            dmUnread={unread}
            onClose={() => setChatRoom(null)}
          >
            {chatBody}
          </ChatPanel>
        )}
        {levelUp && <LevelUpDialog from={levelUp.from} to={levelUp.to} onClose={closeLevelUp} />}
        {searchOpen && me && (
          <GlobalSearch
            api={api}
            worldId={worldId}
            loadScenario={loadScenario}
            map={map}

            onClose={() => setSearchOpen(false)}
            onPlayer={(accountId) => {
              setSearchOpen(false);
              setInner(null);
              setProfileId(accountId);
            }}
            onProvince={(provinceId) => {
              setSearchOpen(false);
              openTab("mapa");
              setMapFocus(provinceId);
            }}
            onCountry={(countryId) => {
              setSearchOpen(false);
              openCountry(countryId);
            }}
            onParty={(partyId) => {
              setSearchOpen(false);
              openParty(partyId);
            }}
          />
        )}
        {menuOpen && me && (
          <SideMenu
            me={me}
            missionsLeft={missionsLeft}
            unread={unread}
            onClose={() => setMenuOpen(false)}
            onOpen={open}
            onLeave={() => void leave()}
            onSignOut={onSignOut}
            leaving={busy}
          />
        )}
      </div>
      </TopBarExtras.Provider>
    </ProfileOpener.Provider>
  );
}
