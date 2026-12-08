import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { getInbox } from "../chat/chatApi";
import { money } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { getTransfers, sendMoney, type TransfersView } from "./diplomacyApi";

type Props = { api: ApiClient; worldId: string; onPlayer: (player: PlayerView) => void };
type Contact = { accountId: string; name: string; countryName: string | null };

/** Enviar dinheiro a outro jogador (Docs/01, seção 5.5): na hora e sem volta. */
export function TransferCard({ api, worldId, onPlayer }: Props) {
  const [view, setView] = useState<TransfersView | null>(null);
  const [contacts, setContacts] = useState<Contact[]>([]);
  const [to, setTo] = useState("");
  const [amount, setAmount] = useState("");
  const [notice, setNotice] = useState<string | null>(null);
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getTransfers(api, worldId).then(
      (result) => setView(Array.isArray(result?.history) ? result : null),
      () => setView(null),
    );
    getInbox(api, worldId).then(
      (inbox) => setContacts(Array.isArray(inbox?.contacts) ? inbox.contacts : []),
      () => setContacts([]),
    );
  }, [api, worldId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!view) {
    return null;
  }

  const value = Number(amount);
  const name = contacts.find((contact) => contact.accountId === to)?.name ?? to;
  const send = async () => {
    setNotice(null);
    const result = await run(() => sendMoney(api, worldId, to, value));
    if (result) {
      setView(result.transfers);
      setNotice(`Enviou ${money.format(value)} para ${name}.`);
      setAmount("");
      const player = await run(() => getMe(api, worldId));
      if (player) {
        onPlayer(player);
      }
    }
  };

  return (
    <section className="tab-panel" aria-label="Enviar dinheiro">
      <h3>Enviar dinheiro</h3>
      <p className="muted small">
        Chega na hora e não volta. Nível {view.minLevel}+, de {money.format(view.min)} a {money.format(view.max)} por
        vez. Recursos e diamantes não se enviam.
      </p>
      {view.problem ? (
        <p className="muted small">Não dá: {view.problem}.</p>
      ) : (
        <div className="pol-field">
          <label htmlFor="transf-para">Para</label>
          <select id="transf-para" value={to} onChange={(event) => setTo(event.target.value)}>
            <option value="">Escolha um jogador</option>
            {contacts.map((contact) => (
              <option key={contact.accountId} value={contact.accountId}>
                {contact.countryName ? `${contact.name}, ${contact.countryName}` : contact.name}
              </option>
            ))}
          </select>
          <label htmlFor="transf-valor">Valor</label>
          <input
            id="transf-valor"
            type="number"
            min={view.min}
            max={view.max}
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
          />
          <button
            type="button"
            className="pol-button"
            disabled={busy || to === "" || !(value >= view.min) || value > view.money}
            onClick={() => void send()}
          >
            Enviar
          </button>
        </div>
      )}
      {notice && (
        <p className="small" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />
      {view.history.length > 0 && (
        <>
          <h4>Últimas {view.hours} horas</h4>
          <ul className="rows" aria-label="Transferências">
            {view.history.map((line) => (
              <li key={line.id} className="small">
                {line.sent
                  ? `Enviou ${money.format(line.amount)} para ${line.toName ?? line.toId}`
                  : `Recebeu ${money.format(line.amount)} de ${line.fromName ?? line.fromId}`}
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
