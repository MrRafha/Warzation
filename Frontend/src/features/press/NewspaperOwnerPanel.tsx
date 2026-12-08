import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { money } from "../economy/format";
import {
  moveNewspaper,
  ROLE_NAMES,
  setAdPolicy,
  setSalaries,
  withdrawTreasury,
  type NewspaperResult,
  type NewspaperRole,
  type NewspaperView,
} from "./pressApi";

type Props = {
  api: ApiClient;
  worldId: string;
  view: NewspaperView;
  busy: boolean;
  apply: (action: () => Promise<NewspaperResult>) => Promise<NewspaperResult | null>;
};

const PAY_ORDER: NewspaperRole[] = ["EDITOR_CHEFE", "EDITOR", "COLUNISTA", "REPORTER", "DONO"];

/** O que só o dono faz: preço do anúncio, salários, saque do caixa e mudança de sede. */
export function NewspaperOwnerPanel({ api, worldId, view, busy, apply }: Props) {
  const id = view.newspaper.id;
  const [price, setPrice] = useState(String(view.adPrice));
  const [pay, setPay] = useState<Record<NewspaperRole, string>>(
    () =>
      Object.fromEntries(PAY_ORDER.map((role) => [role, String(view.salaries[role] ?? 0)])) as Record<
        NewspaperRole,
        string
      >,
  );
  const [amount, setAmount] = useState("");

  return (
    <div className="card" aria-label="Administração do jornal">
      <h3>Administração</h3>
      <p className="small">Caixa: {money.format(view.treasury)}</p>
      <div className="pol-field">
        <label htmlFor="jornal-saque">Sacar do caixa</label>
        <input id="jornal-saque" inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <button
          type="button"
          className="pol-button"
          disabled={busy || !(Number(amount) > 0)}
          onClick={() => void apply(() => withdrawTreasury(api, worldId, id, Number(amount))).then(() => setAmount(""))}
        >
          Sacar
        </button>
      </div>

      <h4>Anúncios</h4>
      <div className="pol-field">
        <label htmlFor="jornal-preco-anuncio">Preço por 24 horas</label>
        <input
          id="jornal-preco-anuncio"
          inputMode="numeric"
          value={price}
          onChange={(event) => setPrice(event.target.value)}
        />
        <button
          type="button"
          className="pol-button"
          disabled={busy}
          onClick={() => void apply(() => setAdPolicy(api, worldId, id, Number(price), view.adsPaused))}
        >
          Salvar preço
        </button>{" "}
        <button
          type="button"
          className="link-button"
          disabled={busy}
          onClick={() => void apply(() => setAdPolicy(api, worldId, id, view.adPrice, !view.adsPaused))}
        >
          {view.adsPaused ? "Retomar anúncios" : "Pausar anúncios"}
        </button>
      </div>

      <h4>Salário diário por cargo</h4>
      <p className="muted small">
        Pago do caixa na virada do dia, nesta ordem; quando o caixa não cobre, quem sobrou não recebe.
      </p>
      {PAY_ORDER.map((role) => (
        <div className="pol-field" key={role}>
          <label htmlFor={`salario-${role}`}>{ROLE_NAMES[role]}</label>
          <input
            id={`salario-${role}`}
            inputMode="numeric"
            value={pay[role]}
            onChange={(event) => setPay({ ...pay, [role]: event.target.value })}
          />
        </div>
      ))}
      <button
        type="button"
        className="pol-button"
        disabled={busy}
        onClick={() =>
          void apply(() =>
            setSalaries(api, worldId, id, Object.fromEntries(PAY_ORDER.map((role) => [role, Number(pay[role]) || 0]))),
          )
        }
      >
        Salvar salários
      </button>

      <h4>Sede</h4>
      {view.moveProblem ? (
        <p className="muted small">Mudar a sede: {view.moveProblem}.</p>
      ) : (
        <button
          type="button"
          className="pol-button"
          disabled={busy}
          onClick={() => void apply(() => moveNewspaper(api, worldId, id))}
        >
          Trazer a sede para onde estou ({money.format(view.moveCost)})
        </button>
      )}
    </div>
  );
}
