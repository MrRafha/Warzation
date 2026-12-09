import { useCallback, useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { EMPTY_ICONS, EmptyState, Skeleton } from "../states/States";
import {
  getNotifications,
  markAllRead,
  markRead,
  type NotificationItem,
  type NotificationKind,
  type NotificationsView,
} from "./notificationsApi";
import "../../styles/notifications.css";

const ICON: Record<NotificationKind, ReactNode> = {
  GUERRA: <path d="M5 5l14 14M19 5L5 19M15 19l4-4M5 15l4 4" />,
  MENSAGEM: <path d="M4 6h16v12H4zM4 7l8 6 8-6" />,
  DINHEIRO: (
    <>
      <rect x="3" y="7" width="18" height="10" />
      <circle cx="12" cy="12" r="2.5" />
    </>
  ),
  LEI: <path d="M12 4v16M5 8h14M7 8l-3 7h6zM17 8l-3 7h6z" />,
  MISSAO: <path d="M5 12l4 4 10-10" />,
  LEILAO: <path d="M14 4l6 6-3 3-6-6zM11 7l-7 7 3 3 7-7M4 20h9" />,
  IMPRENSA: <path d="M5 4h11v16H5zM16 8h3v10a2 2 0 0 1-2 2M8 8h5M8 12h5M8 16h3" />,
  PARTIDO: (
    <>
      <circle cx="12" cy="10" r="5" />
      <path d="M9 14l-2 7 5-3 5 3-2-7" />
    </>
  ),
};

const TONE: Record<NotificationKind, string> = {
  GUERRA: "atk",
  MENSAGEM: "def",
  DINHEIRO: "money",
  LEI: "trm",
  MISSAO: "pos",
  LEILAO: "brand",
  IMPRENSA: "def",
  PARTIDO: "trm",
};

type Filter = "todas" | "naolidas" | "guerra" | "dinheiro";

function dayGroup(at: string, now: Date): string {
  const date = new Date(at);
  const start = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  if (date.getTime() >= start) return "hoje";
  if (date.getTime() >= start - 86_400_000) return "ontem";
  return "antes";
}

function when(at: string, now: Date): string {
  const minutes = Math.max(0, Math.round((now.getTime() - new Date(at).getTime()) / 60_000));
  if (minutes < 1) return "agora";
  if (minutes < 60) return `há ${minutes} min`;
  if (minutes < 24 * 60) return `há ${Math.round(minutes / 60)} h`;
  return new Date(at).toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });
}

/** Contador de não lidas para o sino; sem a rota no servidor, fica em zero. */
export function useUnreadNotifications(api: ApiClient, worldId: string, signal = 0): [number, (count: number) => void] {
  const [count, setCount] = useState(0);
  useEffect(() => {
    let alive = true;
    getNotifications(api, worldId).then(
      (view) => alive && setCount(typeof view?.unread === "number" ? view.unread : 0),
      () => alive && setCount(0),
    );
    return () => {
      alive = false;
    };
  }, [api, worldId, signal]);
  return [count, setCount];
}

/** Notificações (design/telas/escuro/Notificacoes, NotificacoesPC). */
export function NotificationsScreen({
  api,
  worldId,
  onOpen,
  onUnread,
}: {
  api: ApiClient;
  worldId: string;
  /** Abre a tela que a notificação indica. */
  onOpen: (screen: string) => void;
  onUnread?: (count: number) => void;
}) {
  const [view, setView] = useState<NotificationsView | null>(null);
  const [failed, setFailed] = useState(false);
  const [filter, setFilter] = useState<Filter>("todas");
  const now = new Date();

  const apply = useCallback(
    (next: NotificationsView | null) => {
      if (next && Array.isArray(next.items)) {
        setView(next);
        onUnread?.(next.unread);
      }
    },
    [onUnread],
  );

  useEffect(() => {
    getNotifications(api, worldId).then(apply, () => setFailed(true));
  }, [api, worldId, apply]);

  if (failed || (view && view.items.length === 0)) {
    return (
      <EmptyState title="Nenhuma notificação" icon={EMPTY_ICONS.bell}>
        Ataques ao seu país, mensagens, salários, leis e missões completas aparecem aqui.
      </EmptyState>
    );
  }
  if (!view) {
    return (
      <div className="notif" aria-busy="true">
        <Skeleton height={64} />
        <Skeleton height={64} />
        <Skeleton height={64} />
      </div>
    );
  }

  const shown = view.items.filter((item) =>
    filter === "todas"
      ? true
      : filter === "naolidas"
        ? !item.read
        : filter === "guerra"
          ? item.kind === "GUERRA"
          : item.kind === "DINHEIRO" || item.kind === "LEILAO",
  );
  const groups = (["hoje", "ontem", "antes"] as const)
    .map((group) => [group, shown.filter((item) => dayGroup(item.at, now) === group)] as const)
    .filter(([, items]) => items.length > 0);

  const open = (item: NotificationItem) => {
    if (!item.read) {
      void markRead(api, worldId, item.id).then(apply, () => undefined);
    }
    if (item.target) {
      onOpen(item.target.screen);
    }
  };

  return (
    <section className="notif" aria-label="Notificações">
      <div className="notif-filters" role="group" aria-label="Filtrar">
        {(
          [
            ["todas", "Todas"],
            ["naolidas", `Não lidas${view.unread ? ` ${view.unread}` : ""}`],
            ["guerra", "Guerra"],
            ["dinheiro", "Dinheiro"],
          ] as const
        ).map(([id, label]) => (
          <button key={id} type="button" aria-pressed={filter === id} onClick={() => setFilter(id)}>
            {label}
          </button>
        ))}
      </div>
      <div className="notif-bar sm">
        <span className="mut">
          {view.unread} {view.unread === 1 ? "não lida" : "não lidas"}
        </span>
        {view.unread > 0 && (
          <button type="button" className="notif-link" onClick={() => void markAllRead(api, worldId).then(apply, () => undefined)}>
            Marcar todas como lidas
          </button>
        )}
      </div>
      {groups.map(([group, items]) => (
        <section key={group} aria-label={group}>
          <h3 className="lbl">{group}</h3>
          <ul className="notif-list">
            {items.map((item) => (
              <li key={item.id} className={item.read ? "" : "unread"}>
                <span className={`notif-icon ${TONE[item.kind]}`} aria-hidden="true">
                  <svg viewBox="0 0 24 24" width="20" height="20" focusable="false">
                    <g fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                      {ICON[item.kind]}
                    </g>
                  </svg>
                </span>
                <div className="notif-text">
                  <p className="notif-title">
                    <b>{item.title}</b>
                    {!item.read && <span className="notif-dot" aria-label="não lida" />}
                  </p>
                  <p className="sm mut">{item.body}</p>
                  <p className="sm mut notif-foot">
                    <span className="fig">{when(item.at, now)}</span>
                    {item.action && item.target && (
                      <button type="button" className="btn2" onClick={() => open(item)}>
                        {item.action}
                      </button>
                    )}
                  </p>
                </div>
              </li>
            ))}
          </ul>
        </section>
      ))}
      {groups.length === 0 && <p className="sm mut">Nada neste filtro.</p>}
    </section>
  );
}
