import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { AdminPanel } from "./features/admin/AdminPanel";
import { ConnectionStatus } from "./features/connection/ConnectionStatus";
import { useBackendHealth } from "./features/connection/useBackendHealth";
import { MapScreen } from "./features/map/MapScreen";
import { loadScenarioFromApi } from "./features/map/scenario";
import { PlayerBar } from "./features/player/PlayerBar";
import { usePlayerSession } from "./features/player/usePlayerSession";
import type { AccountView } from "./features/world/types";
import { getAccount } from "./features/world/worldApi";
import { WorldLobby } from "./features/world/WorldLobby";
import { WorldScreen } from "./features/world/WorldScreen";
import { createApiClient } from "./lib/apiClient";
import { readConfig, type AppConfig } from "./lib/config";
import { readStoredToken } from "./lib/playerSession";
import { RealtimeClient } from "./lib/realtimeClient";
import "./styles/app.css";

export function App() {
  const configResult = useMemo(() => readConfig(), []);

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

  // Conta da aba e o mundo ativo dela; quem já está num mundo cai direto nele.
  useEffect(() => {
    setAccount(null);
    setOpenWorldId(null);
    if (!token) {
      return;
    }
    let cancelled = false;
    getAccount(api)
      .then((found) => {
        if (!cancelled) {
          setAccount(found);
          setOpenWorldId(found.activeWorldId);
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

  return (
    <Layout
      world={online && !!openWorldId && !!account}
      status={
        <div className="status-column">
          <ConnectionStatus health={health} onRetry={retry} />
          {online && <PlayerBar session={session} onLogin={login} onLogout={logout} />}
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

function Layout({ status, main, world = false }: { status: ReactNode; main?: ReactNode; world?: boolean }) {
  return (
    <main className={world ? "app-shell world-open" : "app-shell"}>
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
