import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { TERMS_PATH } from "../../legal/TermsPage";
import { useTheme } from "../../../lib/theme";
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
  notificacoes: "Notificações",
  fundacao: "Fundar país",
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

/** No PC, a barra de cima de toda tela ganha busca, recursos e mensagens. */
export const TopBarExtras = createContext<ReactNode>(null);

/** Barra de cima: o conteúdo muda por tela; telas internas têm Voltar. */
export function TopBar({ title, onBack, children }: { title: ReactNode; onBack?: () => void; children?: ReactNode }) {
  const extras = useContext(TopBarExtras);
  return (
    <header className="frame-top">
      {onBack && (
        <button type="button" className="frame-back" onClick={onBack}>
          ‹ Voltar
        </button>
      )}
      <h2 className="frame-title">{title}</h2>
      {extras && <div className="frame-top-extras">{extras}</div>}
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
  sino: (
    <Icon>
      <path d="M6 17V11a6 6 0 0 1 12 0v6l2 2H4zM10 21h4" />
    </Icon>
  ),
};

type MenuItem = { id: InnerId | TabId; label: string; hint?: string; count?: number };
type MenuSection = { title: string; items: MenuItem[] };

/** Seções do menu: gaveta no celular, trilho lateral no PC. */
function menuSections(me: PlayerView, missionsLeft: number, unread = 0): MenuSection[] {
  return [
    {
      title: "Tarefas",
      items: [{ id: "missoes", label: "Missões", hint: "Diárias e de início", count: missionsLeft }],
    },
    {
      title: "Mundo",
      items: [
        { id: "mapa", label: "Mapa mundial" },
        { id: "pais", label: "Meu país", hint: me.citizenship.name },
        { id: "fundacao", label: "Fundar país" },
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
      title: "Atividades",
      items: [
        { id: "quartel", label: "Quartel", hint: "Treinar e mover o exército" },
        { id: "mercado", label: "Mercado", hint: "Comprar e vender recursos" },
        { id: "leiloes", label: "Leilões", hint: "Diamantes e fábricas" },
        { id: "mensagens", label: "Mensagens", count: unread },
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
  unread = 0,
  onClose,
  onOpen,
  onLeave,
  onSignOut,
  leaving,
}: {
  me: PlayerView;
  missionsLeft: number;
  unread?: number;
  onClose: () => void;
  onOpen: (id: InnerId | TabId) => void;
  onLeave: () => void;
  onSignOut?: () => void;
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

  const sections = menuSections(me, missionsLeft, unread);
  return (
    <div className="frame-drawer-backdrop" onClick={onClose}>
      <aside
        className="frame-drawer"
        role="dialog"
        aria-modal="true"
        aria-label="Menu"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="frame-drawer-top">
          <div className="frame-drawer-head">
            <p className="frame-drawer-name">{me.name}</p>
            <button ref={closeRef} type="button" className="frame-icon-button" aria-label="Fechar menu" onClick={onClose}>
              ✕
            </button>
          </div>
          <p className="frame-drawer-level">
            <span className="lbl">Nível {me.level}</span>
            <span className="fig sm mut">
              {number.format(me.xp)} / {number.format(me.xpToNextLevel)} XP
            </span>
          </p>
          <div
            className="frame-rail-xp"
            role="progressbar"
            aria-label="XP"
            aria-valuemin={0}
            aria-valuemax={me.xpToNextLevel}
            aria-valuenow={me.xp}
          >
            <div style={{ width: `${me.xpToNextLevel > 0 ? Math.min(100, (me.xp / me.xpToNextLevel) * 100) : 0}%` }} />
          </div>
          <ResourceChips me={me} />
        </div>
        <nav aria-label="Seções do menu" className="frame-drawer-nav">
          {sections.map((section) => (
            <section key={section.title} aria-label={section.title}>
              <h3 className="lbl">{section.title}</h3>
              <ul>
                {section.items.map((item) => (
                  <li key={item.id}>
                    <button type="button" onClick={() => onOpen(item.id)}>
                      <span>
                        {item.label}
                        {item.hint && <small>{item.hint}</small>}
                      </span>
                      {item.count ? <span className="frame-badge">{item.count}</span> : null}
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </nav>
        <div className="frame-drawer-foot">
          <ThemeToggle className="frame-theme" />
          <button type="button" className="frame-leave" disabled={leaving} onClick={onLeave}>
            Sair do mundo
          </button>
          {onSignOut && (
            <button type="button" className="frame-signout" onClick={onSignOut}>
              Sair da conta
            </button>
          )}
          <a className="frame-terms" href={TERMS_PATH} target="_blank" rel="noreferrer">
            Termos e regras
          </a>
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
export function ResourceChips({ me, onOpen }: { me: PlayerView; onOpen?: () => void }) {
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
    <div className="frame-res-wrap">
      <ul className="frame-res" aria-label="Seus recursos">
        {items.map((item) => (
          <li key={item.id} title={item.label}>
            <ResourceIcon id={item.id} />
            <span className="frame-sr-only">{item.label}: </span>
            <span className="fig">{item.value}</span>
          </li>
        ))}
      </ul>
      {onOpen && (
        <button type="button" className="frame-res-open" aria-label="Recursos: abrir o histórico econômico" onClick={onOpen} />
      )}
    </div>
  );
}

/**
 * Trilho lateral fixo do PC (240px, design/telas/escuro/InicioPC.html): marca
 * e jogador com XP em cima, as 6 telas e as seções do menu.
 */
export function SideRail({
  me,
  active,
  missionsLeft,
  unread,
  onSelect,
  onOpen,
  onLeave,
  onSignOut,
  leaving,
}: {
  me: PlayerView | null;
  active: TabId | null;
  missionsLeft: number;
  unread: number;
  onSelect: (tab: TabId) => void;
  onOpen: (id: InnerId | TabId) => void;
  onLeave: () => void;
  onSignOut?: () => void;
  leaving: boolean;
}) {
  const sections = me ? menuSections(me, missionsLeft, unread) : [];
  const xp = me && me.xpToNextLevel > 0 ? Math.min(100, (me.xp / me.xpToNextLevel) * 100) : 0;
  return (
    <aside className="frame-rail" aria-label="Navegação">
      <div className="frame-rail-head">
        <p className="frame-rail-brand">Warzation</p>
        {me && (
          <>
            <p className="frame-rail-me">
              <strong>{me.name}</strong>
              <span className="lbl">Nível {me.level}</span>
            </p>
            <div
              className="frame-rail-xp"
              role="progressbar"
              aria-label="XP"
              aria-valuemin={0}
              aria-valuemax={me.xpToNextLevel}
              aria-valuenow={me.xp}
            >
              <div style={{ width: `${xp}%` }} />
            </div>
          </>
        )}
      </div>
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
                      {item.count ? (
                        <span className="frame-badge">{item.count}</span>
                      ) : item.hint && RAIL_HINTS.has(item.id) ? (
                        <span className="mut">{item.hint}</span>
                      ) : null}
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
          <ThemeToggle className="frame-rail-theme" />
          <button type="button" className="frame-rail-leave" disabled={leaving} onClick={onLeave}>
            Sair do mundo
          </button>
          {onSignOut && (
            <button type="button" className="frame-rail-leave" onClick={onSignOut}>
              Sair da conta
            </button>
          )}
          <a className="frame-terms" href={TERMS_PATH} target="_blank" rel="noreferrer">
            Termos e regras
          </a>
        </div>
      )}
    </aside>
  );
}

/** Troca entre o tema escuro (padrão) e o claro; a escolha fica salva no aparelho. */
export function ThemeToggle({ className }: { className: string }) {
  const [theme, toggle] = useTheme();
  const light = theme === "light";
  return (
    <button type="button" className={className} aria-pressed={light} onClick={toggle}>
      {light ? "Tema escuro" : "Tema claro"}
    </button>
  );
}

/** Dicas que o trilho mostra à direita do item (as outras ficam só na gaveta). */
const RAIL_HINTS = new Set<string>(["pais", "parlamento", "diplomacia"]);

/** Campo de busca sempre visível na barra do PC; abre a busca global (atalho "/"). */
export function SearchField({ onOpen }: { onOpen: () => void }) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      if (event.key === "/" && !(target && /^(INPUT|TEXTAREA|SELECT)$/.test(target.tagName))) {
        event.preventDefault();
        onOpen();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onOpen]);
  return (
    <button type="button" className="frame-search-field" aria-label="Buscar" onClick={onOpen}>
      <svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true" focusable="false">
        <path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" fill="none" stroke="currentColor" strokeWidth="1.8" />
      </svg>
      <span>Buscar países, províncias, jogadores, partidos</span>
      <kbd className="fig">/</kbd>
    </button>
  );
}

/** Chat fixo na lateral direita do PC, com as mesmas salas do painel do celular. */
export function ChatDock({
  room,
  onRoom,
  countryNew,
  dmUnread,
  children,
}: {
  room: ChatRoom;
  onRoom: (room: ChatRoom) => void;
  countryNew: number;
  dmUnread: number;
  children: ReactNode;
}) {
  const tab = (id: ChatRoom, label: string, count: number) => (
    <button type="button" role="tab" aria-selected={room === id} onClick={() => onRoom(id)}>
      {label}
      {count > 0 && <span className="frame-badge">{count}</span>}
    </button>
  );
  return (
    <aside className="frame-dock" aria-label="Chat">
      <div className="frame-dock-tabs" role="tablist" aria-label="Salas">
        {tab("pais", "País", countryNew)}
        {tab("mensagens", "Mensagens", dmUnread)}
      </div>
      <div className="frame-dock-body">{children}</div>
    </aside>
  );
}
