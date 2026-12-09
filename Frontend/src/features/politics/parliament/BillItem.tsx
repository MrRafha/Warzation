import { useState } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { factoryLabel } from "../../economy/format";
import { billKindLabel, governmentLabel } from "../labels";
import { returnBill, vetoBill, voteBill, withdrawBill } from "../politicsApi";
import type { BillCommandResult, BillView, GovernmentForm, Person } from "../types";
import { Deadline } from "../ui";

/** Nome do recurso da lei de imposto: "Petróleo" ou "todos os recursos". */
export function resourceText(resource: string): string {
  return resource === "TODOS" ? "todos os recursos" : (factoryLabel[resource] ?? resource);
}

/** Sim mínimo, em % dos votos dados, do projeto devolvido (politics.returnedBillMinPercent). */
export const RETURNED_MIN_PERCENT = 60;

/**
 * O que a lei muda, lido de {@code params}; nulo para lei genérica e orçamento.
 * {@code nameOf} dá o nome de quem a moção de censura põe no governo.
 */
export function changeText(
  bill: Pick<BillView, "kind" | "params"> & { subject?: string | null },
  nameOf: (accountId: string) => string | null = () => null,
): string | null {
  const params = bill.params;
  if (!params) {
    return null;
  }
  if (bill.kind === "IMPOSTO") {
    const [resource, percent] = params.split(":");
    return `Imposto de ${percent}% sobre ${resourceText(resource)}`;
  }
  if (bill.kind === "TAMANHO_PARLAMENTO") {
    return `${params} cadeiras a partir da próxima eleição`;
  }
  if (bill.kind === "NOME_DO_ESTADO") {
    return `Novo nome: ${params}`;
  }
  if (bill.kind === "FORMA_DE_GOVERNO") {
    const [form, monarch] = params.split(":");
    const label = governmentLabel[form as GovernmentForm] ?? form;
    return monarch
      ? `Nova forma de governo: ${label}, com ${nameOf(monarch) ?? "um cidadão do país"} de monarca`
      : `Nova forma de governo: ${label}`;
  }
  if (bill.kind === "TRANSFERENCIA_DE_PROVINCIA") {
    return `Entrega ${bill.subject ?? "uma província"}; depois, o outro país aprova em 1 hora`;
  }
  if (bill.kind === "AUTORIZACAO_DE_GUERRA") {
    return `Guerra: ${bill.subject ?? "conquista de uma província vizinha"}; 30 min de preparação e 24 h de luta`;
  }
  if (bill.kind === "CENSURA_DE_IMPRENSA") {
    return params === "ATIVA"
      ? "Liga a censura: os jornais do país, menos o oficial, ficam selados"
      : "Acaba a censura: os jornais do país voltam a publicar";
  }
  if (bill.kind === "POLITICA_DE_FRONTEIRAS") {
    return params === "FECHADAS"
      ? "Fecha as fronteiras: estrangeiros só entram com visto"
      : "Abre as fronteiras: qualquer um entra sem visto";
  }
  if (bill.kind === "INDEPENDENCIA_DE_PROVINCIA") {
    return `${bill.subject ?? "Uma província"} vira um país; a eleição de fundação abre 72 h depois`;
  }
  if (bill.kind === "APROVACAO_DE_TRANSFERENCIA") {
    return `Recebe ${bill.subject ?? "uma província"}; o chefe do governo precisa votar`;
  }
  if (bill.kind === "APROVACAO_DE_HERDEIRO") {
    return `Novo herdeiro do trono: ${nameOf(params) ?? "um cidadão do país"}`;
  }
  if (bill.kind === "MOCAO_DE_CENSURA") {
    return `Novo primeiro-ministro: ${nameOf(params) ?? "um cidadão do país"}`;
  }
  return null;
}

/** Regra de aprovação escrita. */
export function majorityText(bill: BillView, eligible: number | null): string {
  const returned = bill.returnedAt
    ? ` Foi devolvida ao parlamento: precisa também de ${RETURNED_MIN_PERCENT}% de sim entre os votos dados.`
    : "";
  if (bill.majority === "SIMPLES") {
    return `Aprovada se tiver mais sim que não ao fechar; abstenção não conta e sem voto nenhum é rejeitada.${returned}`;
  }
  const need = eligible != null ? ` (${Math.floor(eligible / 2) + 1} de ${eligible})` : "";
  const extra = bill.majority === "ABSOLUTA_70" ? 70 : bill.majority === "ABSOLUTA_80" ? 80 : 0;
  const share = extra > 0 ? `, e sim em pelo menos ${extra}% dos votos dados` : "";
  return `Maioria absoluta: aprovada se tiver mais sim que não e sim de mais da metade de quem pode votar${need}${share}.${returned}`;
}

/** Menor número de sim para ter ao menos {@code percent}% dos votos dados, com {@code no} votos não. */
function yesForShare(no: number, percent: number): number {
  return percent <= 0 ? 0 : Math.ceil((percent * no) / (100 - percent));
}

/** Quantos sim faltam para a lei passar se fechasse agora; zero se já passaria. */
function missingYes(bill: BillView, eligible: number | null): number {
  let missing = Math.max(0, bill.no - bill.yes + 1);
  if (bill.majority !== "SIMPLES" && eligible != null) {
    missing = Math.max(missing, Math.floor(eligible / 2) + 1 - bill.yes);
  }
  const share = Math.max(
    bill.returnedAt ? RETURNED_MIN_PERCENT : 0,
    bill.majority === "ABSOLUTA_70" ? 70 : bill.majority === "ABSOLUTA_80" ? 80 : 0,
  );
  if (share > 0) {
    missing = Math.max(missing, yesForShare(bill.no, share) - bill.yes);
  }
  return missing;
}

type Props = {
  bill: BillView;
  /** Quem pode votar; do projeto, ou contado da política enquanto ele está aberto. */
  eligible: number | null;
  partyOf: (accountId: string) => string | null;
  myAccountId: string;
  legislator: boolean;
  canVeto: boolean;
  /** Chefe de Estado do parlamentarismo ou da monarquia: devolve em vez de vetar. */
  canReturn: boolean;
  nameOf: (accountId: string) => string | null;
  economyMinister: Person | null;
  api: ApiClient;
  worldId: string;
  countryId: string;
  onResult: (result: BillCommandResult, bill: BillView) => void;
};

/** Projeto em votação: o que muda, placar, prazo e as ações de quem pode agir. */
export function BillItem({
  bill,
  eligible,
  partyOf,
  myAccountId,
  legislator,
  canVeto,
  canReturn,
  nameOf,
  economyMinister,
  api,
  worldId,
  countryId,
  onResult,
}: Props) {
  const { busy, error, run } = useCommand();
  const [ask, setAsk] = useState<"veto" | "devolver" | null>(null);
  const change = changeText(bill, nameOf);
  const proposerParty = bill.proposer ? partyOf(bill.proposer.accountId) : null;
  const none = eligible != null ? Math.max(0, eligible - bill.yes - bill.no) : null;
  const base = Math.max(1, eligible ?? bill.yes + bill.no);
  const missing = missingYes(bill, eligible);
  const iAmProposer = bill.proposer?.accountId === myAccountId;
  const iAmMinister = economyMinister?.accountId === myAccountId;
  const headingId = `lei-${bill.id}`;

  const act = async (action: () => Promise<BillCommandResult>) => {
    const result = await run(action);
    if (result) {
      setAsk(null);
      onResult(result, bill);
    }
  };

  const score =
    `${bill.yes} sim, ${bill.no} não` +
    (none != null ? `, ${none} ${none === 1 ? "legislador" : "legisladores"} sem voto` : "");

  return (
    <article className="pol-parl-bill" aria-labelledby={headingId}>
      <div className="pol-parl-bill-main">
        <div className="pol-parl-bill-head">
          <div className="pol-parl-bill-title">
            <h4 id={headingId}>{bill.title}</h4>
            <span className="pol-chip">{billKindLabel[bill.kind]}</span>
            {bill.returnedAt ? <span className="pol-chip warn">Devolvida</span> : null}
          </div>
          {change ? <p className="pol-parl-change">{change}</p> : null}
          {bill.proposer ? (
            <p className="pol-ink-2 pol-small">
              Proposto por {bill.proposer.name}
              {proposerParty ? `, do ${proposerParty}` : ""}
            </p>
          ) : null}
          {bill.description ? <p className="pol-ink-2 pol-parl-desc">{bill.description}</p> : null}
        </div>

        <div role="img" aria-label={score} className="pol-parl-score">
          <div className="pol-parl-score-numbers" aria-hidden="true">
            <span>
              <strong>{bill.yes}</strong> <span className="pol-parl-yes">sim</span>
            </span>
            <span>
              <strong>{bill.no}</strong> <span className="pol-ink-2">não</span>
            </span>
            {none != null ? (
              <span className="pol-muted">
                <span className="pol-parl-none">{none}</span> sem voto
              </span>
            ) : null}
          </div>
          <div className="pol-track tall pol-parl-bar" aria-hidden="true">
            <span className="pol-parl-bar-yes" style={{ width: `${(100 * bill.yes) / base}%` }} />
            <span className="pol-parl-bar-no" style={{ width: `${(100 * bill.no) / base}%` }} />
          </div>
        </div>
        <p className="pol-ink-2 pol-small">
          {majorityText(bill, eligible)}{" "}
          {missing === 0
            ? "Se fechasse agora, seria aprovada."
            : `Se fechasse agora, seria rejeitada: ${missing === 1 ? "falta 1 sim" : `faltam ${missing} sim`} para virar.`}
        </p>
        {bill.kind === "IMPOSTO" ? (
          <p className="pol-parl-note">
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              style={{ stroke: "var(--notice)" }}
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M12 3v18" />
              <path d="M5 7h14" />
              <path d="M5 7l-3 7h6z" />
              <path d="M19 7l-3 7h6z" />
            </svg>
            <span>
              Lei de imposto: o voto do Ministro da Economia decide na hora, sem esperar o prazo. Se ele votar sim, a
              lei é aprovada e a taxa vale na hora; se votar não, é rejeitada.{" "}
              {iAmMinister
                ? "Você é o Ministro da Economia: seu voto decide esta lei."
                : economyMinister
                  ? `O ministro é ${economyMinister.name} e ainda não votou.`
                  : "O cargo está vago, então a lei segue até o fim do prazo."}
            </span>
          </p>
        ) : null}
      </div>

      <div className="pol-parl-bill-side">
        <p>
          <Deadline at={bill.endsAt} prefix="Fecha em" doneLabel="Votação encerrada, apurando" />
        </p>
        {legislator && bill.myVote == null ? (
          <div className="pol-parl-vote">
            <button
              type="button"
              className="pol-button accent"
              disabled={busy}
              onClick={() => act(() => voteBill(api, worldId, countryId, bill.id, true))}
            >
              Votar sim
            </button>
            <button
              type="button"
              className="pol-button"
              disabled={busy}
              onClick={() => act(() => voteBill(api, worldId, countryId, bill.id, false))}
            >
              Votar não
            </button>
          </div>
        ) : null}
        {bill.myVote != null ? (
          <p className="pol-parl-voted">
            <svg
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              style={{ stroke: "var(--brand)" }}
              strokeWidth="2.4"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M5 12l5 5 9-10" />
            </svg>
            <span>
              Você votou {bill.myVote ? "sim" : "não"}. <span className="pol-muted">O voto não muda.</span>
            </span>
          </p>
        ) : null}
        {canVeto && bill.vetoable && ask == null ? (
          <div className="pol-parl-side-block">
            <div>
              <button type="button" className="pol-button danger" disabled={busy} onClick={() => setAsk("veto")}>
                Vetar projeto
              </button>
            </div>
            <p className="pol-help">Só o chefe de Estado veta. O projeto sai da votação na hora.</p>
          </div>
        ) : null}
        {canVeto && !bill.vetoable ? <p className="pol-help">{billKindLabel[bill.kind]} não pode ser vetado.</p> : null}
        {canReturn && bill.returnable && !bill.returnedAt && ask == null ? (
          <div className="pol-parl-side-block">
            <div>
              <button type="button" className="pol-button" disabled={busy} onClick={() => setAsk("devolver")}>
                Devolver ao parlamento
              </button>
            </div>
            <p className="pol-help">
              Uma vez por projeto. Os votos zeram, a votação recomeça e a lei passa a precisar de {RETURNED_MIN_PERCENT}
              % de sim.
            </p>
          </div>
        ) : null}
        {canReturn && (!bill.returnable || bill.returnedAt) ? (
          <p className="pol-help">
            {bill.returnedAt ? "Já foi devolvido uma vez." : `${billKindLabel[bill.kind]} não pode ser devolvido.`}
          </p>
        ) : null}
        {ask === "devolver" ? (
          <div className="pol-well warn pol-parl-confirm" role="group" aria-label="Confirmar devolução">
            <p className="pol-small">
              Devolver “{bill.title}”? Os {bill.yes + bill.no} votos dados são apagados e a votação recomeça com o prazo
              inteiro.
            </p>
            <div className="pol-actions">
              <button
                type="button"
                className="pol-button danger"
                disabled={busy}
                onClick={() => act(() => returnBill(api, worldId, countryId, bill.id))}
              >
                Confirmar devolução
              </button>
              <button type="button" className="pol-button ghost" onClick={() => setAsk(null)}>
                Cancelar
              </button>
            </div>
          </div>
        ) : null}
        {ask === "veto" ? (
          <div className="pol-well warn pol-parl-confirm" role="group" aria-label="Confirmar veto">
            <p className="pol-small">
              Vetar “{bill.title}”? A votação acaba agora e o projeto entra no histórico como vetado.
            </p>
            <div className="pol-actions">
              <button
                type="button"
                className="pol-button danger"
                disabled={busy}
                onClick={() => act(() => vetoBill(api, worldId, countryId, bill.id))}
              >
                Confirmar veto
              </button>
              <button type="button" className="pol-button ghost" onClick={() => setAsk(null)}>
                Cancelar
              </button>
            </div>
          </div>
        ) : null}
        {iAmProposer ? (
          <div className="pol-parl-side-block">
            <div>
              <button
                type="button"
                className="pol-button"
                disabled={busy}
                onClick={() => act(() => withdrawBill(api, worldId, countryId, bill.id))}
              >
                Retirar projeto
              </button>
            </div>
            <p className="pol-help">Você propôs: pode retirar enquanto estiver em votação.</p>
          </div>
        ) : null}
        <ErrorLine message={error} />
      </div>
    </article>
  );
}
