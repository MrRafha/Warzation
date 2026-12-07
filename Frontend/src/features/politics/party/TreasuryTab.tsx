import { useState } from "react";
import { money, number } from "../../economy/format";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { ledgerIncome, ledgerLabel, PAID_ROLES, roleLabel } from "../labels";
import { donateParty, setSalaries, withdrawParty } from "../politicsApi";
import type { PartyRole } from "../types";
import { shortTime } from "../ui";
import { Blocked, eliteCount, parseAmount, payroll, type PartyContext } from "./shared";

/**
 * Caixa do partido: saldo, o que sai na virada e doar/sacar. No desktop fica
 * na coluna esquerda; no celular, no alto da aba Caixa.
 */
export function TreasuryPanel({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, role, rules, me, apply } = ctx;
  const { busy, error, run } = useCommand();
  const [raw, setRaw] = useState("");
  const amount = parseAmount(raw);
  const min = rules?.partyMinDonation ?? 1;
  const elite = eliteCount(party);
  const diamonds = rules ? elite * rules.partyDiamondsPerElite : null;

  let donateReason: string | null = null;
  if (amount === null || amount < min) {
    donateReason = `Doação mínima de ${money.format(min)}`;
  } else if (amount > me.money) {
    donateReason = `Você tem ${money.format(me.money)}`;
  }
  let withdrawReason: string | null = null;
  if (amount === null || amount < 1) {
    withdrawReason = "Digite o valor";
  } else if (amount > party.treasury) {
    withdrawReason = `O caixa tem ${money.format(party.treasury)}`;
  }

  const send = async (action: "donate" | "withdraw") => {
    if (amount === null) {
      return;
    }
    const result = await run(() =>
      action === "donate"
        ? donateParty(api, worldId, party.id, amount)
        : withdrawParty(api, worldId, party.id, amount),
    );
    if (result) {
      setRaw("");
    }
    apply(result);
  };

  // Com valor digitado, a razão do bloqueio aparece; com o campo vazio, só a ajuda.
  const typed = raw.trim() !== "";
  const reason = typed ? [donateReason, role === "LIDER" ? withdrawReason : null].filter(Boolean)[0] : null;

  return (
    <section className="pol-well" aria-labelledby="caixa-titulo">
      <div>
        <h3 id="caixa-titulo" className="pol-label-heading">
          Caixa do partido
        </h3>
        <p className="pol-figure">{money.format(party.treasury)}</p>
      </div>
      <dl className="pol-facts">
        <div>
          <dt>Manutenção por noite</dt>
          <dd>{money.format(party.maintenancePerDay)}</dd>
        </div>
        <div>
          <dt>Salários na virada</dt>
          <dd>{money.format(payroll(party.members, party.salaries))}</dd>
        </div>
        <div>
          <dt>Dívida</dt>
          <dd className={party.maintenanceDebt > 0 ? "pol-danger-text" : undefined}>
            {party.maintenanceDebt > 0 ? money.format(party.maintenanceDebt) : "Nenhuma"}
          </dd>
        </div>
        {diamonds !== null && (
          <div>
            <dt>Diamantes por noite</dt>
            <dd>{number.format(diamonds)}</dd>
          </div>
        )}
      </dl>
      <div className="pol-field">
        <label htmlFor="valor-caixa" className="pol-help">
          Valor
        </label>
        <input
          id="valor-caixa"
          inputMode="numeric"
          value={raw}
          placeholder={money.format(min)}
          aria-describedby="valor-caixa-ajuda"
          onChange={(event) => setRaw(event.target.value)}
        />
        <p id="valor-caixa-ajuda" className="pol-help">
          Doação mínima de {money.format(min)}, sai do seu dinheiro e não volta.
          {role === "LIDER" ? " O saque fica no livro-caixa." : " Só o líder saca."}
        </p>
      </div>
      <div className={`pol-cash-buttons${role === "LIDER" ? " two" : ""}`}>
        <button
          type="button"
          className="pol-button accent"
          disabled={busy || donateReason !== null}
          aria-describedby={reason ? "valor-caixa-motivo" : undefined}
          onClick={() => void send("donate")}
        >
          Doar
        </button>
        {role === "LIDER" && (
          <button
            type="button"
            className="pol-button"
            disabled={busy || withdrawReason !== null}
            aria-describedby={reason ? "valor-caixa-motivo" : undefined}
            onClick={() => void send("withdraw")}
          >
            Sacar
          </button>
        )}
      </div>
      {reason && (
        <p id="valor-caixa-motivo" className="pol-help">
          {reason}
        </p>
      )}
      <ErrorLine message={error} />
    </section>
  );
}

/** Aba Caixa: dívida, salários por cargo, diamantes e livro-caixa. */
export function TreasuryTab({ ctx, showPanel }: { ctx: PartyContext; showPanel: boolean }) {
  const { party, role, rules } = ctx;
  const elite = eliteCount(party);
  return (
    <>
      {party.maintenanceDebt > 0 && (
        <section className="pol-well danger" aria-labelledby="divida-titulo">
          <h3 id="divida-titulo">O partido deve {money.format(party.maintenanceDebt)} de manutenção</h3>
          <p className="pol-ink-2">
            Enquanto a dívida existir, os bônus dos prédios param, os salários não saem e nenhuma obra começa. Uma
            doação que cubra a dívida destrava tudo.
          </p>
        </section>
      )}
      {showPanel && <TreasuryPanel ctx={ctx} />}
      <div className="pol-party-split">
        {role === "LIDER" ? <SalaryForm ctx={ctx} /> : <SalaryList ctx={ctx} />}
        {rules && (
          <section className="pol-well" aria-labelledby="diamantes-titulo">
            <h3 id="diamantes-titulo">Diamantes desta noite</h3>
            <p className="pol-figure pol-figure-small">{number.format(elite * rules.partyDiamondsPerElite)}</p>
            <p className="pol-ink-2 pol-small">
              Cada membro de elite gera {rules.partyDiamondsPerElite}. Hoje {elite === 1 ? "há 1" : `há ${elite}`} de
              elite.
            </p>
          </section>
        )}
      </div>
      <Ledger ctx={ctx} />
    </>
  );
}

function eliteNote(ctx: PartyContext, role: PartyRole): string {
  const holders = ctx.party.members.filter((member) => member.role === role);
  const elite = holders.filter((member) => member.elite).length;
  if (holders.length === 0) {
    return "Ninguém no cargo";
  }
  if (holders.length === 1) {
    return `${holders[0].name}, ${elite ? "elite hoje" : "fora da elite hoje"}`;
  }
  return `${elite} de ${holders.length} são elite hoje`;
}

const roleField: Record<string, string> = {
  VICE: "Vice",
  PORTA_VOZ: "Porta-voz",
  SECRETARIO: "Secretário, cada um",
  MEMBRO: "Membro, cada um",
};

function eliteRule(ctx: PartyContext) {
  const { rules } = ctx;
  return rules
    ? `Só recebe quem é de elite na virada: nível ${rules.partyEliteLevel} ou mais, ${rules.partyEliteDays} dias ou mais de partido e ter entrado no jogo no dia.`
    : "Só recebe quem é de elite na virada.";
}

function SalaryForm({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, rules, apply } = ctx;
  const { busy, error, run } = useCommand();
  const [values, setValues] = useState<Record<string, string>>(() =>
    Object.fromEntries(PAID_ROLES.map((role) => [role, String(party.salaries[role] ?? 0)])),
  );
  const max = rules?.partySalaryMax ?? null;
  const parsed: Partial<Record<PartyRole, number>> = {};
  let reason: string | null = null;
  for (const role of PAID_ROLES) {
    const value = parseAmount(values[role]);
    if (value === null) {
      reason = `Preencha o salário de ${roleLabel[role].toLowerCase()} (0 para nada)`;
    } else if (max !== null && value > max) {
      reason = `O teto é ${money.format(max)} por pessoa`;
    } else {
      parsed[role] = value;
    }
  }
  const preview = payroll(party.members, parsed);

  return (
    <section className="pol-section" aria-labelledby="salario-titulo">
      <div>
        <h3 id="salario-titulo">Salário diário por cargo</h3>
        <p className="pol-ink-2 pol-small">
          {max !== null ? `Até ${money.format(max)} por pessoa. ` : ""}Vale da próxima virada em diante. O líder não
          recebe.
        </p>
      </div>
      <div className="pol-salary-grid">
        {PAID_ROLES.map((role) => (
          <div key={role} className="pol-field">
            <label className="pol-field">
              <span>{roleField[role]}</span>
              <input
                inputMode="numeric"
                value={values[role]}
                aria-describedby={`salario-nota-${role}`}
                onChange={(event) => setValues((old) => ({ ...old, [role]: event.target.value }))}
              />
            </label>
            <span id={`salario-nota-${role}`} className="pol-help">
              {eliteNote(ctx, role)}
            </span>
          </div>
        ))}
      </div>
      <p className="pol-ruled pol-ink-2 pol-small">
        Com a elite de hoje, o partido paga <strong className="pol-strong">{money.format(preview)}</strong> na virada.{" "}
        {eliteRule(ctx)}
      </p>
      {reason ? (
        <Blocked reason={reason}>
          {(id) => (
            <button type="button" className="pol-button primary" disabled aria-describedby={id}>
              Salvar salários
            </button>
          )}
        </Blocked>
      ) : (
        <div className="pol-actions">
          <button
            type="button"
            className="pol-button primary"
            disabled={busy}
            onClick={async () => apply(await run(() => setSalaries(api, worldId, party.id, parsed)))}
          >
            Salvar salários
          </button>
        </div>
      )}
      <ErrorLine message={error} />
    </section>
  );
}

function SalaryList({ ctx }: { ctx: PartyContext }) {
  const { party } = ctx;
  return (
    <section className="pol-section" aria-labelledby="salario-titulo">
      <div>
        <h3 id="salario-titulo">Salário diário por cargo</h3>
        <p className="pol-ink-2 pol-small">Quem define é o líder. {eliteRule(ctx)}</p>
      </div>
      <dl className="pol-facts">
        {PAID_ROLES.map((role) => (
          <div key={role}>
            <dt>{roleField[role]}</dt>
            <dd>{money.format(party.salaries[role] ?? 0)}</dd>
          </div>
        ))}
      </dl>
      <p className="pol-ink-2 pol-small">
        Na próxima virada saem {money.format(payroll(party.members, party.salaries))}.
      </p>
    </section>
  );
}

function Ledger({ ctx }: { ctx: PartyContext }) {
  const { ledger } = ctx.party;
  return (
    <section className="pol-section" aria-labelledby="livro-titulo">
      <div className="pol-section-head">
        <h3 id="livro-titulo">Livro-caixa</h3>
        <span className="pol-muted pol-small">Todos os membros veem</span>
      </div>
      {ledger.length === 0 ? (
        <p className="pol-muted">Nenhum movimento ainda.</p>
      ) : (
        <div className="pol-table-wrap">
          <table className="pol-table" aria-labelledby="livro-titulo">
            <thead>
              <tr>
                <th scope="col">Quando</th>
                <th scope="col">Tipo</th>
                <th scope="col">Quem</th>
                <th scope="col" className="num">
                  Valor
                </th>
              </tr>
            </thead>
            <tbody>
              {ledger.map((line, index) => {
                const income = ledgerIncome(line.kind);
                return (
                  <tr key={`${line.at}-${index}`}>
                    <td className="pol-muted">{shortTime(line.at)}</td>
                    <td>{ledgerLabel[line.kind]}</td>
                    <td className="pol-ink-2">{line.name}</td>
                    <td className={`num pol-strong${income ? " pol-income" : ""}`}>
                      {income ? "+ " : "− "}
                      {money.format(line.amount)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
