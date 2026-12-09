import type { ReactNode } from "react";
import "../../styles/states.css";

/** Bloco cinza pulsando no lugar do conteúdo (design/telas/escuro/Carregando). */
export function Skeleton({ width = "100%", height = 14 }: { width?: number | string; height?: number }) {
  return <span className="sk" style={{ width, height }} aria-hidden="true" />;
}

/** Esqueleto do Início enquanto o mundo carrega. */
export function HomeSkeleton({ worldName }: { worldName?: string | null }) {
  return (
    <div className="states-skeleton" aria-busy="true" aria-label="Carregando o início">
      <section className="card states-sk-card">
        <Skeleton width="55%" height={24} />
        <Skeleton height={4} />
        <div className="states-sk-row">
          <Skeleton width={96} height={26} />
          <Skeleton width={64} height={26} />
        </div>
      </section>
      <section className="card states-sk-card">
        <div className="states-sk-row">
          <div className="states-sk-col">
            <Skeleton width={70} height={12} />
            <Skeleton width="80%" height={18} />
            <Skeleton width="50%" height={12} />
          </div>
          <Skeleton width={96} height={52} />
        </div>
      </section>
      <div className="states-sk-grid three">
        <Skeleton height={64} />
        <Skeleton height={64} />
        <Skeleton height={64} />
      </div>
      <div className="states-sk-grid four">
        <Skeleton height={52} />
        <Skeleton height={52} />
        <Skeleton height={52} />
        <Skeleton height={52} />
      </div>
      <p className="sm mut" role="status">
        Carregando o mundo…{worldName ? <span className="fig"> {worldName}</span> : null}
      </p>
    </div>
  );
}

/** Tela cheia de espera (login, entrar no mundo). */
export function LoadingScreen({ label }: { label: string }) {
  return (
    <div className="states-loading" role="status" aria-live="polite">
      <span className="states-spinner" aria-hidden="true" />
      <p className="sm mut">{label}…</p>
    </div>
  );
}

/** Estado vazio (design/telas/escuro/Vazio): desenho, título, explicação e ações. */
export function EmptyState({
  title,
  children,
  icon,
  action,
  secondary,
}: {
  title: string;
  children?: ReactNode;
  icon?: ReactNode;
  action?: ReactNode;
  secondary?: ReactNode;
}) {
  return (
    <section className="states-empty" aria-label={title}>
      {icon && (
        <svg viewBox="0 0 48 48" width="56" height="56" aria-hidden="true" focusable="false">
          {icon}
        </svg>
      )}
      <h2>{title}</h2>
      {children && <p className="sm mut">{children}</p>}
      {action}
      {secondary}
    </section>
  );
}

/** Erro ao carregar (faixa de erro de design/telas/escuro/Avisos): frase e Tentar de novo. */
export function ErrorState({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="states-error" role="alert">
      <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 7v6M12 16.5v.5" />
      </svg>
      <span>{message}</span>
      <button type="button" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  );
}

/** Desenhos dos vazios. */
export const EMPTY_ICONS = {
  peace: (
    <g fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
      <path d="M10 10l28 28M38 10L10 38" opacity="0.35" />
      <circle cx="24" cy="24" r="14" />
    </g>
  ),
  inbox: (
    <g fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round">
      <path d="M6 26l6-16h24l6 16v12H6z" />
      <path d="M6 26h11l2 5h10l2-5h11" />
    </g>
  ),
  bell: (
    <g fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round">
      <path d="M12 34V22a12 12 0 0 1 24 0v12l3 4H9z" />
      <path d="M20 42h8" />
    </g>
  ),
};
