import type { ReactNode } from "react";
import { money } from "../../economy/format";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { useNow } from "../../../lib/time";
import { moveHq } from "../politicsApi";
import { Deadline, shortTime } from "../ui";
import { CheckIcon, ConfirmAction, WaitIcon, type PartyContext } from "./shared";

type Condition = { text: string; ok: boolean; state: ReactNode };

/**
 * Aba Sede: onde está a sede, onde o líder está e o que falta para mudar.
 * Para o líder, o servidor manda {@code hqMove}: o país da província onde ele
 * está e o custo certo. Os outros membros veem as duas tarifas.
 */
export function HqTab({ ctx }: { ctx: PartyContext }) {
  const { api, worldId, party, role, rules, me, apply } = ctx;
  const { busy, error, run } = useCommand();
  const now = useNow();
  const here = me.location;
  const sameProvince = here.id === party.hqProvinceId;
  const locked = party.hqMoveAllowedAt !== null && Date.parse(party.hqMoveAllowedAt) > now;
  const inDebt = party.maintenanceDebt > 0;
  const quote = party.hqMove;
  const cost = quote?.cost ?? rules?.partyHqMoveCostSameCountry ?? null;
  const poor = cost !== null && party.treasury < cost;

  const conditions: Condition[] = [
    {
      text: rules ? `${rules.partyHqMoveDays} dias desde a última mudança` : "Prazo desde a última mudança",
      ok: !locked,
      state: locked ? (
        <Deadline at={party.hqMoveAllowedAt as string} prefix="Libera em" doneLabel="Liberada" />
      ) : party.hqMoveAllowedAt ? (
        "Liberada"
      ) : (
        "A sede nunca mudou"
      ),
    },
    {
      text: "Líder fora de viagem",
      ok: !me.travel,
      state: me.travel ? `Você está viajando para ${me.travel.to.name}` : `Você está parado em ${here.name}`,
    },
    {
      text: "Partido sem dívida",
      ok: !inDebt,
      state: inDebt ? `Deve ${money.format(party.maintenanceDebt)} de manutenção` : "Manutenção em dia",
    },
    {
      text: "Caixa cobre o custo",
      ok: !poor,
      state: `${money.format(party.treasury)} em caixa`,
    },
  ];

  let reason: ReactNode = null;
  if (sameProvince) {
    reason = "A sede já é a província onde você está";
  } else if (me.travel) {
    reason = "A sede vai para a província onde você está; espere a viagem terminar";
  } else if (locked) {
    reason = (
      <>
        A sede só muda de novo a partir de {shortTime(party.hqMoveAllowedAt as string)}.{" "}
        <Deadline at={party.hqMoveAllowedAt as string} prefix="Libera em" doneLabel="Liberada" />
      </>
    );
  } else if (inDebt) {
    reason = "O partido está em dívida; uma doação que cubra a dívida libera a mudança";
  } else if (poor && cost !== null) {
    reason = quote
      ? `O caixa tem ${money.format(party.treasury)}; a mudança custa ${money.format(cost)}`
      : `O caixa tem ${money.format(party.treasury)}; a mudança mais barata custa ${money.format(cost)}`;
  }

  const warning = quote
    ? quote.otherCountry
      ? `Custa ${money.format(quote.cost)}. ${quote.provinceName} é de outro país: o partido perde as cadeiras no parlamento de agora.`
      : `Custa ${money.format(quote.cost)}, dentro do mesmo país. O partido mantém as cadeiras.`
    : rules
      ? `Custa ${money.format(rules.partyHqMoveCostSameCountry)} se ${here.name} for do mesmo país, ou ${money.format(rules.partyHqMoveCostOtherCountry)} se for de outro. Mudar de país faz o partido perder as cadeiras no parlamento de agora.`
      : "Mudar de país faz o partido perder as cadeiras no parlamento de agora.";

  return (
    <div className="pol-party-split">
      <section className="pol-section" aria-labelledby="sede-titulo">
        <div>
          <h3 id="sede-titulo" className="pol-label-heading">
            Sede atual
          </h3>
          <p className="pol-figure pol-figure-small">{party.hqProvinceName}</p>
          {party.countryId === me.citizenship.id && <p className="pol-ink-2">{me.citizenship.name}</p>}
        </div>
        <p className="pol-ruled pol-here">
          Você está em <strong className="pol-strong">{me.travel ? `viagem para ${me.travel.to.name}` : here.name}</strong>.
          A sede muda para a província onde o líder está.
        </p>
        {quote && !sameProvince && (
          <p className={quote.otherCountry ? "pol-chip warn" : "pol-chip"}>
            {quote.otherCountry
              ? `Mudar para ${quote.provinceName} custa ${money.format(quote.cost)} e troca de país`
              : `Mudar para ${quote.provinceName} custa ${money.format(quote.cost)}`}
          </p>
        )}
        {rules && (
          <dl className="pol-facts">
            <div>
              <dt>No mesmo país</dt>
              <dd>{money.format(rules.partyHqMoveCostSameCountry)}</dd>
            </div>
            <div>
              <dt>Para outro país</dt>
              <dd>{money.format(rules.partyHqMoveCostOtherCountry)}, e o partido perde as cadeiras no país atual</dd>
            </div>
          </dl>
        )}
        {role === "LIDER" ? (
          reason ? (
            <div className="pol-actions">
              <button type="button" className="pol-button" disabled aria-describedby="sede-motivo">
                Mudar a sede para {here.name}
              </button>
              <p id="sede-motivo" className="pol-help">
                {reason}
              </p>
            </div>
          ) : (
            <div className="pol-actions">
              <ConfirmAction
                label={`Mudar a sede para ${here.name}`}
                confirmLabel={`Confirmar a mudança para ${here.name}`}
                warning={warning}
                busy={busy}
                onConfirm={async () => apply(await run(() => moveHq(api, worldId, party.id)))}
              />
            </div>
          )
        ) : (
          <p className="pol-help">Só o líder muda a sede.</p>
        )}
        <ErrorLine message={error} />
      </section>

      <section className="pol-well" aria-labelledby="condicoes-titulo">
        <h4 id="condicoes-titulo">Para mudar a sede</h4>
        <ul className="pol-list pol-conditions">
          {conditions.map((condition) => (
            <li key={condition.text} className={condition.ok ? "ok" : "wait"}>
              {condition.ok ? <CheckIcon /> : <WaitIcon />}
              <div className="pol-grow">
                <div>{condition.text}</div>
                <div className="pol-small pol-cond-state">{condition.state}</div>
              </div>
            </li>
          ))}
          <li className="neutral">
            <WaitIcon />
            <div className="pol-grow">
              <div>Fora de votação nos dois países</div>
              <div className="pol-small pol-muted">O servidor confere na hora da mudança</div>
            </div>
          </li>
        </ul>
      </section>
    </div>
  );
}
