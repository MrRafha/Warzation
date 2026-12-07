import { useId, useState } from "react";
import type { Citizen, Person } from "../types";

type Props = {
  /** Nome do cargo ou da província. */
  label: string;
  current: Person | null;
  citizens: Citizen[];
  /** Ids de quem não pode receber este cargo, com o motivo (ex.: já está no gabinete). */
  unavailable: Map<string, string>;
  busy: boolean;
  onSave: (accountId: string | null) => void;
};

/** Linha de nomeação: o ocupante atual e um seletor que só envia quando a escolha muda. */
export function AppointRow({ label, current, citizens, unavailable, busy, onSave }: Props) {
  const id = useId();
  const [choice, setChoice] = useState(current?.accountId ?? "");
  const changed = choice !== (current?.accountId ?? "");

  return (
    <li>
      <label htmlFor={id} className="pol-grow">
        {label}
      </label>
      <select
        id={id}
        className="pol-appoint-select"
        value={choice}
        disabled={busy}
        onChange={(event) => setChoice(event.target.value)}
      >
        <option value="">Vago</option>
        {current && !citizens.some((citizen) => citizen.accountId === current.accountId) && (
          <option value={current.accountId}>{current.name}</option>
        )}
        {citizens.map((citizen) => {
          const blocked = citizen.accountId !== current?.accountId ? unavailable.get(citizen.accountId) : undefined;
          return (
            <option key={citizen.accountId} value={citizen.accountId} disabled={blocked !== undefined}>
              {citizen.name}, nível {citizen.level}
              {blocked ? ` (${blocked})` : ""}
            </option>
          );
        })}
      </select>
      {changed && (
        <button type="button" className="pol-button accent" disabled={busy} onClick={() => onSave(choice || null)}>
          {choice ? "Nomear" : "Deixar vago"}
        </button>
      )}
    </li>
  );
}
