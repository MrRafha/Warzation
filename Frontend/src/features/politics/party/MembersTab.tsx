import { useState } from "react";
import { money } from "../../economy/format";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { ideologyLabel, roleLabel } from "../labels";
import {
  answerRequest,
  configureParty,
  dissolveParty,
  kickMember,
  leaveParty,
  setRole,
  transferLeadership,
} from "../politicsApi";
import type { PartyMember, PartyRole } from "../types";
import { shortTime } from "../ui";
import { ConfirmAction, eliteText, handlesRequests, memberPay, sinceLabel, type PartyContext } from "./shared";

/** Cargos que o líder pode dar (a liderança passa pela transferência). */
const ASSIGNABLE: PartyRole[] = ["VICE", "PORTA_VOZ", "SECRETARIO", "MEMBRO"];

/** Aba Membros: pedidos pendentes, a lista com cargo e elite, e as ações de cada cargo. */
export function MembersTab({ ctx }: { ctx: PartyContext }) {
  const { party, role, rules, me } = ctx;
  const [open, setOpen] = useState<string | null>(null);
  const now = Date.now();
  const canManage = (target: PartyMember) =>
    target.accountId !== me.accountId &&
    target.role !== "LIDER" &&
    (role === "LIDER" || (role === "VICE" && target.role === "MEMBRO"));

  return (
    <>
      {handlesRequests(role) && <Requests ctx={ctx} />}

      <section className="pol-section" aria-labelledby="membros-titulo">
        <h3 id="membros-titulo">{party.members.length === 1 ? "1 membro" : `${party.members.length} membros`}</h3>
        <table className="pol-table pol-rtable" aria-labelledby="membros-titulo">
          <thead>
            <tr>
              <th scope="col">Membro</th>
              <th scope="col">Cargo</th>
              <th scope="col" className="num">
                Nível
              </th>
              <th scope="col">No partido</th>
              <th scope="col">Elite hoje</th>
              <th scope="col" className="num">
                Salário na virada
              </th>
              <th scope="col">
                <span className="pol-sr-only">Ações</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {party.members.map((member) => {
              const pay = memberPay(member, party.salaries);
              const elite = eliteText(member, rules, now);
              const expanded = open === member.accountId;
              return [
                <tr key={member.accountId}>
                  <td className="full pol-member-name">
                    <strong>{member.name}</strong>
                    {member.accountId === me.accountId && <span className="pol-muted pol-small"> (você)</span>}
                  </td>
                  <td data-label="Cargo">
                    <span className={`pol-chip${member.role === "LIDER" ? " accent" : ""}`}>{roleLabel[member.role]}</span>
                  </td>
                  <td data-label="Nível" className="num">
                    {member.level}
                  </td>
                  <td data-label="No partido">{sinceLabel(member.joinedAt, now)}</td>
                  <td data-label="Elite hoje" className={member.elite ? undefined : "pol-muted"}>
                    {elite}
                  </td>
                  <td data-label="Salário na virada" className={`num${pay ? "" : " pol-muted"}`}>
                    {pay === null ? "Líder não recebe" : pay > 0 ? money.format(pay) : "Nada"}
                  </td>
                  <td className="pol-member-menu">
                    {canManage(member) && (
                      <button
                        type="button"
                        className="pol-button ghost"
                        aria-expanded={expanded}
                        aria-label={`Opções para ${member.name}`}
                        onClick={() => setOpen(expanded ? null : member.accountId)}
                      >
                        {expanded ? "Fechar" : "Opções"}
                      </button>
                    )}
                  </td>
                </tr>,
                expanded && (
                  <tr key={`${member.accountId}-opcoes`} className="pol-member-options">
                    <td colSpan={7} className="full">
                      <MemberOptions ctx={ctx} member={member} onDone={() => setOpen(null)} />
                    </td>
                  </tr>
                ),
              ];
            })}
          </tbody>
        </table>
        {rules && (
          <p className="pol-help">
            Elite é quem tem {rules.partyEliteDays} dias ou mais de partido, nível {rules.partyEliteLevel} ou mais e
            entrou no jogo hoje. Só a elite recebe salário e gera diamantes. Quem fica {rules.partyInactiveDays} dias
            sem entrar sai do partido sozinho.
          </p>
        )}
      </section>

      {role === "LIDER" && <Settings ctx={ctx} />}
      {role === "PORTA_VOZ" && <Settings ctx={ctx} manifestoOnly />}
      <MyPlace ctx={ctx} />
    </>
  );
}

function Requests({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, apply } = ctx;
  const { busy, error, run } = useCommand();
  if (party.requests.length === 0) {
    return null;
  }
  const answer = async (accountId: string, approve: boolean) =>
    apply(await run(() => answerRequest(api, worldId, party.id, accountId, approve)));
  return (
    <section className="pol-well" aria-labelledby="pedidos-titulo">
      <h3 id="pedidos-titulo">
        {party.requests.length === 1 ? "1 pedido de entrada" : `${party.requests.length} pedidos de entrada`}
      </h3>
      <ul className="pol-list" aria-label="Pedidos de entrada">
        {party.requests.map((request) => (
          <li key={request.accountId} aria-label={request.name}>
            <div className="pol-grow">
              <strong>{request.name}</strong>
              <span className="pol-muted"> nível {request.level}</span>
            </div>
            <span className="pol-muted pol-small">pediu em {shortTime(request.requestedAt)}</span>
            <div className="pol-actions">
              <button
                type="button"
                className="pol-button accent"
                disabled={busy}
                aria-label={`Aprovar ${request.name}`}
                onClick={() => void answer(request.accountId, true)}
              >
                Aprovar
              </button>
              <button
                type="button"
                className="pol-button danger"
                disabled={busy}
                aria-label={`Recusar ${request.name}`}
                onClick={() => void answer(request.accountId, false)}
              >
                Recusar
              </button>
            </div>
          </li>
        ))}
      </ul>
      <ErrorLine message={error} />
    </section>
  );
}

/** Cargo, liderança e expulsão de um membro (o vice só expulsa membros sem cargo). */
function MemberOptions({ ctx, member, onDone }: { ctx: PartyContext; member: PartyMember; onDone: () => void }) {
  const { api, worldId, party, role, apply } = ctx;
  const { busy, error, run } = useCommand();
  const [newRole, setNewRole] = useState<PartyRole>(member.role);
  const finish = (result: Parameters<PartyContext["apply"]>[0]) => {
    apply(result);
    if (result) {
      onDone();
    }
  };

  return (
    <div className="pol-member-panel">
      {role === "LIDER" && (
        <div className="pol-actions">
          <label className="pol-field">
            <span>Cargo de {member.name}</span>
            <select value={newRole} onChange={(event) => setNewRole(event.target.value as PartyRole)}>
              {ASSIGNABLE.map((item) => (
                <option key={item} value={item}>
                  {roleLabel[item]}
                </option>
              ))}
            </select>
          </label>
          <button
            type="button"
            className="pol-button"
            disabled={busy || newRole === member.role}
            onClick={async () => finish(await run(() => setRole(api, worldId, party.id, member.accountId, newRole)))}
          >
            Salvar cargo
          </button>
        </div>
      )}
      <div className="pol-actions">
        {role === "LIDER" && member.active && (
          <ConfirmAction
            label="Passar a liderança"
            confirmLabel={`Passar a liderança para ${member.name}`}
            warning={`${member.name} vira o líder e você passa a membro. Não dá para desfazer.`}
            busy={busy}
            onConfirm={async () =>
              finish(await run(() => transferLeadership(api, worldId, party.id, member.accountId)))
            }
          />
        )}
        <ConfirmAction
          label="Expulsar"
          confirmLabel={`Expulsar ${member.name}`}
          warning={`${member.name} sai do partido agora.`}
          busy={busy}
          danger
          onConfirm={async () => finish(await run(() => kickMember(api, worldId, party.id, member.accountId)))}
        />
      </div>
      <ErrorLine message={error} />
    </div>
  );
}

/** Entrada, sigla, ideologia e manifesto (líder); o porta-voz muda só o manifesto. */
function Settings({ ctx, manifestoOnly = false }: { ctx: PartyContext; manifestoOnly?: boolean }) {
  const { api, worldId, party, rules, apply } = ctx;
  const { busy, error, run } = useCommand();
  const [openAccess, setOpenAccess] = useState(party.openAccess);
  const [acronym, setAcronym] = useState(party.acronym ?? "");
  const [ideology, setIdeology] = useState(party.ideology ?? "");
  const [manifesto, setManifesto] = useState(party.manifesto ?? "");
  const ideologies = rules?.ideologies ?? (party.ideology ? [party.ideology] : []);

  const save = async () => {
    const settings = manifestoOnly
      ? { openAccess: party.openAccess, acronym: party.acronym, ideology: party.ideology, manifesto: manifesto.trim() || null }
      : {
          openAccess,
          acronym: acronym.trim() || null,
          ideology: ideology || null,
          manifesto: manifesto.trim() || null,
        };
    apply(await run(() => configureParty(api, worldId, party.id, settings)));
  };

  return (
    <section className="pol-section pol-party-block" aria-labelledby="config-titulo">
      <h3 id="config-titulo">{manifestoOnly ? "Manifesto" : "Configurações do partido"}</h3>
      {!manifestoOnly && (
        <div className="pol-settings-grid">
          <label className="pol-checkbox">
            <input type="checkbox" checked={openAccess} onChange={(event) => setOpenAccess(event.target.checked)} />
            Entrada aberta, sem aprovação
          </label>
          <label className="pol-field">
            <span>Sigla</span>
            <input
              value={acronym}
              maxLength={rules?.partyAcronymMax}
              onChange={(event) => setAcronym(event.target.value.toUpperCase())}
            />
          </label>
          {rules && (
            <p className="pol-help pol-settings-note">Sigla: até {rules.partyAcronymMax} caracteres, só A a Z e 0 a 9.</p>
          )}
          <label className="pol-field">
            <span>Ideologia</span>
            <select value={ideology} onChange={(event) => setIdeology(event.target.value)}>
              <option value="">Nenhuma</option>
              {ideologies.map((item) => (
                <option key={item} value={item}>
                  {ideologyLabel[item] ?? item}
                </option>
              ))}
            </select>
          </label>
        </div>
      )}
      <label className="pol-field">
        <span>Manifesto</span>
        <textarea
          value={manifesto}
          maxLength={rules?.partyManifestoMax}
          onChange={(event) => setManifesto(event.target.value)}
        />
      </label>
      {rules && <p className="pol-help">Manifesto: até {rules.partyManifestoMax} caracteres.</p>}
      <div className="pol-actions">
        <button type="button" className="pol-button primary" disabled={busy} onClick={() => void save()}>
          {manifestoOnly ? "Salvar manifesto" : "Salvar configurações"}
        </button>
      </div>
      <ErrorLine message={error} />
    </section>
  );
}

/** Renunciar ao cargo, sair do partido ou (líder) dissolver. */
function MyPlace({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, role, me, apply } = ctx;
  const { busy, error, run } = useCommand();
  return (
    <section className="pol-section pol-party-block" aria-labelledby="meu-lugar-titulo">
      <h3 id="meu-lugar-titulo">Seu lugar no partido</h3>
      <div className="pol-actions">
        {role !== "LIDER" && role !== "MEMBRO" && (
          <button
            type="button"
            className="pol-button"
            disabled={busy}
            onClick={async () => apply(await run(() => setRole(api, worldId, party.id, me.accountId, "MEMBRO")))}
          >
            Renunciar ao cargo
          </button>
        )}
        {role !== "LIDER" && (
          <ConfirmAction
            label="Sair do partido"
            confirmLabel="Sair agora"
            warning={`Você deixa o ${party.name}. Para voltar, terá de entrar de novo.`}
            busy={busy}
            danger
            onConfirm={async () => apply(await run(() => leaveParty(api, worldId, party.id)))}
          />
        )}
        {role === "LIDER" && (
          <ConfirmAction
            label="Dissolver o partido"
            confirmLabel={`Dissolver o ${party.name}`}
            warning="O partido acaba para sempre: todos saem, os pedidos caem e o caixa é dividido em partes iguais entre quem tem o tempo mínimo de partido. Não dá para desfazer."
            busy={busy}
            danger
            onConfirm={async () => apply(await run(() => dissolveParty(api, worldId, party.id)))}
          />
        )}
      </div>
      {role === "LIDER" && (
        <p className="pol-help">O líder não sai: passe a liderança a outro membro ou dissolva o partido.</p>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
