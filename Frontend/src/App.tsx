import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { AdminPanel } from "./features/admin/AdminPanel";
import { ConnectionStatus } from "./features/connection/ConnectionStatus";
import { useBackendHealth } from "./features/connection/useBackendHealth";
import { MapScreen } from "./features/map/MapScreen";
import { loadScenarioFromApi } from "./features/map/scenario";
import { PlayerBar } from "./features/player/PlayerBar";
import { usePlayerSession } from "./features/player/usePlayerSession";
import type { AccountView } from "./features/world/types";
import { enterGame, getAccount, listWorlds } from "./features/world/worldApi";
import { LoginScreen } from "./features/auth/LoginScreen";
import { isTermsPath, TermsPage } from "./features/legal/TermsPage";
import { LoadingScreen } from "./features/states/States";
import { useWide } from "./features/world/frame/Frame";
import type { WorldView } from "./features/world/types";
import { WorldLobby } from "./features/world/WorldLobby";
import { WorldScreen } from "./features/world/WorldScreen";
import { createApiClient } from "./lib/apiClient";
import { readConfig, type AppConfig } from "./lib/config";
import { readStoredToken } from "./lib/playerSession";
import { RealtimeClient } from "./lib/realtimeClient";
import "./styles/app.css";

export function App() {
  const configResult = useMemo(() => readConfig(), []);

  // Termos e regras: página aberta, sem servidor nem login.
  if (isTermsPath(window.location.pathname)) {
    return <TermsPage />;
  }
  if (!configResult.ok) {
    return (
      <Layout
        status={
          <p className="config-error" role="alert">
            Configuração ausente: defina {configResult.missing.join(" e ")} em <code>Frontend/.env</code> (veja{" "}
            <code>.env.example</code>).
          </p>
        }
      />
    );
  }
  if (isAdminPath(window.location.pathname)) {
    return <AdminApp config={configResult.config} />;
  }
  return <ConnectedApp config={configResult.config} />;
}

/** Painel do admin (Docs/06, seção 8): rota própria, sem sessão de jogador. */
export function isAdminPath(pathname: string): boolean {
  return pathname === "/admin" || pathname.startsWith("/admin/");
}

function AdminApp({ config }: { config: AppConfig }) {
  const api = useMemo(() => createApiClient(config.apiBaseUrl), [config.apiBaseUrl]);
  const { health, retry } = useBackendHealth(api);
  return (
    <Layout
      status={<ConnectionStatus health={health} onRetry={retry} />}
      main={health.status === "online" ? <AdminPanel api={api} /> : null}
    />
  );
}

function ConnectedApp({ config }: { config: AppConfig }) {
  const api = useMemo(() => createApiClient(config.apiBaseUrl, undefined, readStoredToken), [config.apiBaseUrl]);
  const loadScenario = useCallback(() => loadScenarioFromApi(api), [api]);
  const { health, retry } = useBackendHealth(api);
  const { session, login, logout } = usePlayerSession(api);
  const online = health.status === "online";
  const token = session.status === "authenticated" ? session.token : null;
  const [account, setAccount] = useState<AccountView | null>(null);
  const [openWorldId, setOpenWorldId] = useState<string | null>(null);
  const [entering, setEntering] = useState(false);
  const [latest, setLatest] = useState<WorldView | null>(null);
  const wide = useWide();

  // Mundo mais recente, para a linha de boas-vindas do login.
  useEffect(() => {
    if (!online || token) {
      return;
    }
    let cancelled = false;
    listWorlds(api)
      .then((worlds) => {
        if (!cancelled && Array.isArray(worlds) && worlds.length > 0) {
          setLatest([...worlds].sort((a, b) => b.opensAt.localeCompare(a.opensAt))[0]);
        }
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [api, online, token]);

  // Conta da aba e o mundo ativo dela; quem já está num mundo cai direto nele.
  useEffect(() => {
    setAccount(null);
    setOpenWorldId(null);
    if (!token) {
      return;
    }
    let cancelled = false;
    getAccount(api)
      .then(async (found) => {
        if (cancelled) {
          return;
        }
        setAccount(found);
        if (found.activeWorldId) {
          setOpenWorldId(found.activeWorldId);
          return;
        }
        // Sem escolha de mundo: a conta entra sempre no mais recente (o servidor escolhe).
        setEntering(true);
        try {
          const result = await enterGame(api);
          if (!cancelled && result?.world?.id) {
            setAccount({ ...found, activeWorldId: result.world.id });
            setOpenWorldId(result.world.id);
          }
        } catch {
          // sem mundo aberto agora: fica a tela do lobby
        } finally {
          if (!cancelled) {
            setEntering(false);
          }
        }
      })
      .catch(() => {
        // sem a conta, o lobby continua funcionando só para leitura
      });
    return () => {
      cancelled = true;
    };
  }, [api, token]);

  const worldRealtime = useMemo(
    () => (openWorldId && token ? new RealtimeClient(config.wsUrl, undefined, token) : null),
    [config.wsUrl, openWorldId, token],
  );

  function enterWorld(worldId: string) {
    setAccount((current) => (current ? { ...current, activeWorldId: worldId } : current));
    setOpenWorldId(worldId);
  }

  function leftWorld() {
    setAccount((current) => (current ? { ...current, activeWorldId: null } : current));
    setOpenWorldId(null);
  }

  if (online && session.status === "anonymous") {
    return (
      <Layout
        bare
        status={null}
        main={
          <LoginScreen
            api={api}
            world={latest}
            wide={wide}
            onToken={(value) => void login(value)}
            tokenError={session.error}
            status={<ConnectionStatus health={health} onRetry={retry} />}
          />
        }
      />
    );
  }

  if (online && (session.status === "checking" || entering)) {
    return <Layout bare status={null} main={<LoadingScreen label={entering ? "Entrando no mundo mais recente" : "Entrando"} />} />;
  }

  return (
    <Layout
      world={online && !!openWorldId && !!account}
      status={
        <div className="status-column">
          <ConnectionStatus health={health} onRetry={retry} />
          {online && <PlayerBar session={session} onLogout={logout} />}
        </div>
      }
      main={
        online ? (
          openWorldId && account ? (
            <WorldScreen
              key={`${openWorldId}:${account.id}`}
              api={api}
              worldId={openWorldId}
              loadScenario={loadScenario}
              onBack={() => setOpenWorldId(null)}
              onLeft={leftWorld}
              onSignOut={logout}
              realtime={worldRealtime}
            />
          ) : (
            <MapScreen
              loadScenario={loadScenario}
              aside={
                <WorldLobby
                  key={account?.id ?? "anonimo"}
                  api={api}
                  accountId={account?.id ?? null}
                  activeWorldId={account?.activeWorldId ?? null}
                  onOpen={enterWorld}
                />
              }
            />
          )
        ) : (
          health.status === "offline" && (
            <p className="muted map-placeholder">O mapa aparece quando o Backend estiver conectado.</p>
          )
        )
      }
    />
  );
}

function Layout({
  status,
  main,
  world = false,
  bare = false,
}: {
  status: ReactNode;
  main?: ReactNode;
  world?: boolean;
  /** Tela cheia sem o cabeçalho do app (login, carregando). */
  bare?: boolean;
}) {
  return (
    <main className={world || bare ? "app-shell world-open" : "app-shell"}>
      <header className="topbar">
        <div>
          <p className="eyebrow">Política, economia e guerra</p>
          <h1>Warzation</h1>
        </div>
        {status}
      </header>

      {main}
    </main>
  );
}
