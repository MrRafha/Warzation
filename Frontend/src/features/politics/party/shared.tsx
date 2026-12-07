import { useId, useState, type ReactNode } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import type { PlayerView } from "../../world/types";
import { PAID_ROLES } from "../labels";
import type { PartyCommandResult, PartyMember, PartyRole, PartyView, PoliticsRules } from "../types";

/** O que toda aba do partido recebe do contêiner. */
export type PartyContext = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  party: PartyView;
  /** Cargo do jogador neste partido. */
  role: PartyRole;
  /** Aplica a resposta de um comando: partido novo e jogador novo. */
  apply: (result: PartyCommandResult | null) => void;
};

const DAY_MS = 86_400_000;

/** Dias inteiros desde {@code iso}. */
export function daysSince(iso: string, now = Date.now()): number {
  return Math.max(0, Math.floor((now - Date.parse(iso)) / DAY_MS));
}

/** "desde hoje", "há 1 dia", "há 6 dias". */
export function sinceLabel(iso: string, now = Date.now()): string {
  const days = daysSince(iso, now);
  if (days === 0) {
    return "desde hoje";
  }
  return days === 1 ? "há 1 dia" : `há ${days} dias`;
}

/**
 * "sim" para a elite de hoje; senão o motivo, com as regras de nível e de
 * dias de partido quando elas já chegaram. O que sobra é não ter entrado hoje.
 */
export function eliteText(member: PartyMember, rules: PoliticsRules | null, now = Date.now()): string {
  if (member.elite) {
    return "sim";
  }
  const reasons: string[] = [];
  if (rules && member.level < rules.partyEliteLevel) {
    reasons.push(`nível abaixo de ${rules.partyEliteLevel}`);
  }
  if (rules && daysSince(member.joinedAt, now) < rules.partyEliteDays) {
    reasons.push(`menos de ${rules.partyEliteDays} dias de partido`);
  }
  if (!member.active || reasons.length === 0) {
    reasons.push("não entrou hoje");
  }
  const text = reasons.join(", ");
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Salário de um membro se a virada fosse agora; nulo para o líder. */
export function memberPay(member: PartyMember, salaries: Partial<Record<PartyRole, number>>): number | null {
  if (member.role === "LIDER") {
    return null;
  }
  return member.elite ? (salaries[member.role] ?? 0) : 0;
}

/** Soma dos salários da elite de hoje por cargo (o líder não recebe). */
export function payroll(members: PartyMember[], salaries: Partial<Record<PartyRole, number>>): number {
  return members
    .filter((member) => member.elite && PAID_ROLES.includes(member.role))
    .reduce((sum, member) => sum + (salaries[member.role] ?? 0), 0);
}

export const eliteCount = (party: PartyView) => party.members.filter((member) => member.elite).length;

/** Cargos que respondem pedidos de entrada (PartyRole.handlesRequests no servidor). */
export const handlesRequests = (role: PartyRole) => role === "LIDER" || role === "VICE" || role === "SECRETARIO";

/** Nível máximo dos prédios: o tamanho da tabela de custos, ou 5 sem regras. */
export const maxBuildingLevel = (rules: PoliticsRules | null) => rules?.partyBuildingCosts.length ?? 5;

/** Valor inteiro digitado num campo, ou nulo se não for número. */
export function parseAmount(raw: string): number | null {
  const digits = raw.replace(/[^\d]/g, "");
  return digits === "" ? null : Number(digits);
}

/** Botão desabilitado com a razão escrita ao lado (e ligada por aria-describedby). */
export function Blocked({ reason, children }: { reason: ReactNode; children: (describedBy: string) => ReactNode }) {
  const id = useId();
  return (
    <div className="pol-actions">
      {children(id)}
      <span id={id} className="pol-help">
        {reason}
      </span>
    </div>
  );
}

/**
 * Ação irreversível em dois passos: o primeiro clique mostra o aviso e os
 * botões Confirmar e Cancelar.
 */
export function ConfirmAction({
  label,
  confirmLabel,
  warning,
  busy,
  danger = false,
  onConfirm,
}: {
  label: string;
  confirmLabel: string;
  warning: ReactNode;
  busy: boolean;
  danger?: boolean;
  onConfirm: () => void;
}) {
  const [open, setOpen] = useState(false);
  if (!open) {
    return (
      <button type="button" className={`pol-button${danger ? " danger" : ""}`} onClick={() => setOpen(true)}>
        {label}
      </button>
    );
  }
  return (
    <div className="pol-confirm" role="group" aria-label={label}>
      <p>{warning}</p>
      <div className="pol-actions">
        <button
          type="button"
          className={`pol-button${danger ? " danger" : " accent"}`}
          disabled={busy}
          onClick={() => {
            onConfirm();
            setOpen(false);
          }}
        >
          {confirmLabel}
        </button>
        <button type="button" className="pol-button ghost" onClick={() => setOpen(false)}>
          Cancelar
        </button>
      </div>
    </div>
  );
}

/** Ícone de visto (condição cumprida). */
export function CheckIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" aria-hidden="true">
      <path d="M5 12l5 5 9-10" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

/** Ícone de relógio (condição que ainda espera). */
export function WaitIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" strokeLinecap="round" />
    </svg>
  );
}
