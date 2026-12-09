import { useEffect, useRef, useState, type ReactNode } from "react";
import { money, number } from "../../economy/format";
import { ProgressBar } from "../../economy/ProgressBar";
import type { PlayerView } from "../types";
import "../../../styles/frame.css";

/**
 * Moldura da tela do mundo (Docs/06, M1 a M3): 6 abas fixas embaixo, barra
 * de cima que muda por tela e menu lateral. A mecânica segue o original; os
 * nomes, ícones e o visual são do Warzation.
 */

export const TABS = [
  { id: "inicio", label: "Início" },
  { id: "guerras", label: "Guerras" },
  { id: "mapa", label: "Mapa" },
  { id: "negocios", label: "Negócios" },
  { id: "imprensa", label: "Imprensa" },
  { id: "perfil", label: "Perfil" },
] as const;

export type TabId = (typeof TABS)[number]["id"];

/** Telas abertas pelo menu ou pela barra de cima, com "Voltar". */
export const INNER = {
  missoes: "Missões",
  quartel: "Quartel",
  declarar: "Declarar guerra",
  mercado: "Mercado",
  leiloes: "Leilões",
  pais: "Meu país",
  parlamento: "Parlamento",
  diplomacia: "Diplomacia",
  eleicoes: "Eleições",
  partido: "Partidos",
  mensagens: "Mensagens",
  historico: "Histórico econômico",
} as const;

export type InnerId = keyof typeof INNER;

/** Ícones de traço simples, desenhados para o Warzation. */
const ICONS: Record<TabId, ReactNode> = {
  inicio: <path d="M4 11 12 4l8 7v9h-5v-6H9v6H4z" />,
  guerras: (
    <>
      <path d="M5 19 18 6M15 5h4v4" />
      <path d="M19 19 6 6M9 5H5v4" />
    </>
  ),
  mapa: <path d="M3 6l6-2 6 2 6-2v14l-6 2-6-2-6 2zM9 4v14M15 6v14" />,
  negocios: <path d="M4 20V10l5 3V10l5 3V6h6v14z" />,
  imprensa: <path d="M5 4h11v16H6a2 2 0 0 1-2-2V6M16 8h4v10a2 2 0 0 1-2 2M8 8h5M8 12h5M8 16h3" />,
  perfil: <path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 20a8 8 0 0 1 16 0" />,
};

function Icon({ children }: { children: ReactNode }) {
  return (
    <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" focusable="false">
      <g fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
        {children}
      </g>
    </svg>
  );
}

export function BottomTabs({ active, onSelect }: { active: TabId | null; onSelect: (tab: TabId) => void }) {
  return (
    <nav className="frame-tabs" aria-label="Telas do mundo">
      {TABS.map((tab) => (
        <button
          key={tab.id}
          type="button"
          aria-current={active === tab.id ? "page" : undefined}
          onClick={() => onSelect(tab.id)}
        >
          <Icon>{ICONS[tab.id]}</Icon>
          <span>{tab.label}</span>
        </button>
      ))}
    </nav>
  );
}

/** Barra de cima: o conteúdo muda por tela; telas internas têm Voltar. */
export function TopBar({ title, onBack, children }: { title: ReactNode; onBack?: () => void; children?: ReactNode }) {
  return (
    <header className="frame-top">
      {onBack && (
        <button type="button" className="frame-back" onClick={onBack}>
          ‹ Voltar
        </button>
      )}
      <h2 className="frame-title">{title}</h2>
      {children && <div className="frame-top-actions">{children}</div>}
    </header>
  );
}

/** Botão da barra de cima com contador opcional. */
export function TopButton({
  label,
  count,
  onClick,
  children,
}: {
  label: string;
  count?: number;
  onClick: () => void;
  children: ReactNode;
}) {
  const full = count ? `${label} (${count})` : label;
  return (
    <button type="button" className="frame-icon-button" aria-label={full} title={full} onClick={onClick}>
      {children}
      {count ? <span className="frame-count">{count}</span> : null}
    </button>
  );
}

export const TOP_ICONS = {
  busca: (
    <Icon>
      <path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" />
    </Icon>
  ),
  mensagens: (
    <Icon>
      <path d="M4 6h16v12H4zM4 7l8 6 8-6" />
    </Icon>
  ),
  menu: (
    <Icon>
      <path d="M4 7h16M4 12h16M4 17h16" />
    </Icon>
  ),
};

type MenuItem = { id: InnerId | TabId; label: string; hint?: string; count?: number };
type MenuSection = { title: string; items: MenuItem[] };

/** Seções do menu: gaveta no celular, trilho lateral no PC. */
function menuSections(me: PlayerView, missionsLeft: number): MenuSection[] {
  return [
    {
      title: "Missões",
      items: [{ id: "missoes", label: "Missões", hint: "Diárias e de início", count: missionsLeft }],
    },
    {
      title: "Explorar",
      items: [
        { id: "mapa", label: "Mapa mundial" },
        { id: "pais", label: "Meu país", hint: me.citizenship.name },
      ],
    },
    {
      title: "Gestão",
      items: [
        { id: "parlamento", label: "Parlamento", hint: "Leis e votações" },
        { id: "diplomacia", label: "Diplomacia", hint: "Embargos" },
        { id: "eleicoes", label: "Eleições" },
        { id: "partido", label: "Partidos" },
      ],
    },
    {
      title: "Jogo",
      items: [
        { id: "quartel", label: "Quartel", hint: "Treinar e mover o exército" },
        { id: "mercado", label: "Mercado", hint: "Comprar e vender recursos" },
        { id: "leiloes", label: "Leilões", hint: "Diamantes e fábricas" },
        { id: "mensagens", label: "Mensagens" },
      ],
    },
  ];
}

/**
 * Menu lateral (Docs/06, M2): gaveta pela direita com o resumo do jogador
 * em cima, seções no meio e Sair embaixo. Esc ou o fundo fecham.
 */
export function SideMenu({
  me,
  missionsLeft,
  onClose,
  onOpen,
  onLeave,
  leaving,
}: {
  me: PlayerView;
  missionsLeft: number;
  onClose: () => void;
  onOpen: (id: InnerId | TabId) => void;
  onLeave: () => void;
  leaving: boolean;
}) {
  const closeRef = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    closeRef.current?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  const sections = menuSections(me, missionsLeft);
  const { warehouse } = me;

  return (
    <div className="frame-drawer-backdrop" onClick={onClose}>
      <aside
        className="frame-drawer"
        role="dialog"
        aria-modal="true"
        aria-label="Menu"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="frame-drawer-head">
          <div>
            <p className="frame-drawer-name">{me.name}</p>
            <p className="frame-muted">
              Nível {me.level} · {me.citizenship.name}
            </p>
          </div>
          <button ref={closeRef} type="button" className="frame-icon-button" aria-label="Fechar menu" onClick={onClose}>
            ✕
          </button>
        </div>
        <ProgressBar label="XP" value={me.xp} max={me.xpToNextLevel} />
        <ul className="frame-chips" aria-label="Seus recursos">
          <li>{money.format(me.money)}</li>
          <li>{number.format(me.diamonds)} diamantes</li>
          <li>{number.format(warehouse.ouro)} ouro</li>
          <li>{number.format(warehouse.petroleo)} petróleo</li>
          <li>{number.format(warehouse.couro)} couro</li>
          <li>{number.format(warehouse.trm)} TRM</li>
        </ul>
        <nav aria-label="Seções do menu" className="frame-drawer-nav">
          {sections.map((section) => (
            <section key={section.title} aria-label={section.title}>
              <h3>{section.title}</h3>
              <ul>
                {section.items.map((item) => (
                  <li key={item.id}>
                    <button type="button" onClick={() => onOpen(item.id)}>
                      <span>
                        {item.label}
                        {item.hint && <small>{item.hint}</small>}
                      </span>
                      {item.count ? <span className="frame-count static">{item.count}</span> : null}
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </nav>
        <div className="frame-drawer-foot">
          <button type="button" className="frame-leave" disabled={leaving} onClick={onLeave}>
            Sair do mundo
          </button>
        </div>
      </aside>
    </div>
  );
}

export type ChatRoom = "pais" | "mensagens";

/** Botão flutuante do chat (Docs/06, M4), acima das abas, com o total de não lidas. */
export function ChatButton({ unread, onClick }: { unread: number; onClick: () => void }) {
  const label = unread > 0 ? `Chat (${unread} não lidas)` : "Chat";
  return (
    <button type="button" className="frame-chat-button" aria-label={label} title={label} onClick={onClick}>
      <Icon>
        <path d="M4 5h16v11H9l-5 4z" />
      </Icon>
      {unread > 0 && <span className="frame-count">{unread}</span>}
    </button>
  );
}

/**
 * Central de chat (Docs/06, M4): painel por cima da tela com o chat do país
 * e as mensagens privadas. Esc ou ✕ fecham.
 */
export function ChatPanel({
  room,
  onRoom,
  countryNew,
  dmUnread,
  onClose,
  children,
}: {
  room: ChatRoom;
  onRoom: (room: ChatRoom) => void;
  countryNew: number;
  dmUnread: number;
  onClose: () => void;
  children: ReactNode;
}) {
  const closeRef = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    closeRef.current?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);
  const tab = (id: ChatRoom, label: string, count: number) => (
    <button type="button" role="tab" aria-selected={room === id} onClick={() => onRoom(id)}>
      {label}
      {count > 0 && <span className="frame-count static">{count}</span>}
    </button>
  );
  return (
    <aside className="frame-chat" role="dialog" aria-modal="false" aria-label="Chat">
      <div className="frame-chat-head">
        <div className="frame-chat-tabs" role="tablist" aria-label="Salas">
          {tab("pais", "País", countryNew)}
          {tab("mensagens", "Mensagens", dmUnread)}
        </div>
        <button ref={closeRef} type="button" className="frame-icon-button" aria-label="Fechar chat" onClick={onClose}>
          ✕
        </button>
      </div>
      <div className="frame-chat-body">{children}</div>
    </aside>
  );
}

/** PC a partir de 1200px (tokens --bp-desktop); falso onde não há matchMedia, como no jsdom. */
export function useWide(): boolean {
  const query = "(min-width: 1200px)";
  const supported = typeof window !== "undefined" && typeof window.matchMedia === "function";
  const [wide, setWide] = useState(() => supported && window.matchMedia(query).matches);
  useEffect(() => {
    if (!supported) {
      return;
    }
    const list = window.matchMedia(query);
    const onChange = () => setWide(list.matches);
    list.addEventListener("change", onChange);
    return () => list.removeEventListener("change", onChange);
  }, [supported]);
  return wide;
}

/** Ícones dos recursos (design/design-system/assets/Recursos), na cor do token. */
export const RESOURCE_ICONS = {
  dinheiro: (
    <>
      <rect x="2" y="6" width="20" height="12" />
      <circle cx="12" cy="12" r="3" />
    </>
  ),
  diamante: (
    <>
      <path d="M6 4h12l4 6-10 11L2 10z" />
      <path d="M2 10h20" />
    </>
  ),
  ouro: (
    <>
      <path d="M3 19l3-8h12l3 8z" />
      <path d="M8 11l2-5h4l2 5" />
    </>
  ),
  petroleo: (
    <>
      <path d="M5 7h9l5 4v10H5z" />
      <path d="M8 7V4h4v3" />
      <path d="M9 13l6 5M15 13l-6 5" />
    </>
  ),
  couro: <path d="M6 3c3 2 9 2 12 0l2 5-2 4 2 4-2 5c-3-2-9-2-12 0l-2-5 2-4-2-4z" />,
  trm: (
    <>
      <path d="M9 3h6M10 3v6l-5 10a2 2 0 0 0 2 3h10a2 2 0 0 0 2-3l-5-10V3" />
      <path d="M7 15h10" />
    </>
  ),
} as const;

export type ResourceId = keyof typeof RESOURCE_ICONS;

export function ResourceIcon({ id, size = 16 }: { id: ResourceId; size?: number }) {
  return (
    <svg className={`res-icon res-${id}`} viewBox="0 0 24 24" width={size} height={size} aria-hidden="true" focusable="false">
      <g fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
        {RESOURCE_ICONS[id]}
      </g>
    </svg>
  );
}

/** Chips de recurso da barra de cima no PC: ícone colorido + número em mono. */
export function ResourceChips({ me }: { me: PlayerView }) {
  const { warehouse } = me;
  const items: { id: ResourceId; label: string; value: string }[] = [
    { id: "dinheiro", label: "Dinheiro", value: money.format(me.money) },
    { id: "diamante", label: "Diamantes", value: number.format(me.diamonds) },
    { id: "ouro", label: "Ouro", value: number.format(warehouse.ouro) },
    { id: "petroleo", label: "Petróleo", value: number.format(warehouse.petroleo) },
    { id: "couro", label: "Couro", value: number.format(warehouse.couro) },
    { id: "trm", label: "TRM", value: number.format(warehouse.trm) },
  ];
  return (
    <ul className="frame-res" aria-label="Seus recursos">
      {items.map((item) => (
        <li key={item.id} title={item.label}>
          <ResourceIcon id={item.id} />
          <span className="frame-sr-only">{item.label}: </span>
          <span className="fig">{item.value}</span>
        </li>
      ))}
    </ul>
  );
}

/**
 * Trilho lateral fixo do PC (240px): marca, as 6 telas, as seções do menu e o
 * jogador embaixo. Substitui as abas de baixo e a gaveta a partir de 1200px.
 */
export function SideRail({
  me,
  active,
  missionsLeft,
  onSelect,
  onOpen,
  onLeave,
  leaving,
}: {
  me: PlayerView | null;
  active: TabId | null;
  missionsLeft: number;
  onSelect: (tab: TabId) => void;
  onOpen: (id: InnerId | TabId) => void;
  onLeave: () => void;
  leaving: boolean;
}) {
  const tabIds = new Set<string>(TABS.map((tab) => tab.id));
  const sections = me
    ? menuSections(me, missionsLeft)
        .map((section) => ({ ...section, items: section.items.filter((item) => !tabIds.has(item.id)) }))
        .filter((section) => section.items.length > 0)
    : [];
  return (
    <aside className="frame-rail" aria-label="Navegação">
      <p className="frame-rail-brand">
        <svg viewBox="0 0 64 64" width="28" height="28" aria-hidden="true" focusable="false">
          <path d="M8 44a22 22 0 0 1 44 0z" fill="var(--brand)" />
          <rect x="3" y="44" width="54" height="7" rx="2" fill="var(--brand)" />
          <path d="M38 6l14 14-17 17-11 2 2-11z" fill="var(--ink)" stroke="var(--bg)" strokeWidth="2" />
        </svg>
        Warzation
      </p>
      <nav className="frame-rail-tabs" aria-label="Telas do mundo">
        {TABS.map((tab) => (
          <button
            key={tab.id}
            type="button"
            aria-current={active === tab.id ? "page" : undefined}
            onClick={() => onSelect(tab.id)}
          >
            <Icon>{ICONS[tab.id]}</Icon>
            <span>{tab.label}</span>
          </button>
        ))}
      </nav>
      {sections.length > 0 && (
        <nav aria-label="Seções do menu" className="frame-rail-nav">
          {sections.map((section) => (
            <section key={section.title} aria-label={section.title}>
              <h3 className="lbl">{section.title}</h3>
              <ul>
                {section.items.map((item) => (
                  <li key={item.id}>
                    <button type="button" onClick={() => onOpen(item.id)}>
                      <span>{item.label}</span>
                      {item.count ? <span className="frame-count static">{item.count}</span> : null}
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </nav>
      )}
      {me && (
        <div className="frame-rail-foot">
          <p>
            <strong>{me.name}</strong>
            <span className="mut sm">
              Nível {me.level} · {me.citizenship.name}
            </span>
          </p>
          <button type="button" className="btn2 sm" disabled={leaving} onClick={onLeave}>
            Sair do mundo
          </button>
        </div>
      )}
    </aside>
  );
}
