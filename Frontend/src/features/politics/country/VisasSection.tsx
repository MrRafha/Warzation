import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { decideVisa, getVisas } from "../politicsApi";
import type { VisaHolder, VisasView } from "../types";
import { shortTime } from "../ui";

type Props = { api: ApiClient; worldId: string; countryId: string };

/**
 * Fronteiras e vistos do país (Docs/01, seção 8.8). Todos veem se as
 * fronteiras estão abertas; o chefe de Estado e o Ministro das Relações
 * Exteriores respondem aos pedidos e revogam vistos.
 */
export function VisasSection({ api, worldId, countryId }: Props) {
  const [visas, setVisas] = useState<VisasView | null>(null);
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getVisas(api, worldId, countryId).then(
      (view) => setVisas(Array.isArray(view?.pending) ? view : null),
      () => setVisas(null),
    );
  }, [api, worldId, countryId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!visas) {
    return null;
  }

  const decide = async (accountId: string, decision: "approve" | "refuse" | "revoke") => {
    const result = await run(() => decideVisa(api, worldId, countryId, accountId, decision));
    if (result) {
      setVisas(result.visas);
    }
  };

  const who = (holder: VisaHolder) =>
    `${holder.name ?? "Jogador"}${holder.citizenship ? ` (${holder.citizenship})` : ""}`;

  return (
    <section className="pol-section" aria-labelledby="pais-fronteiras">
      <div className="pol-section-head">
        <h3 id="pais-fronteiras">Fronteiras</h3>
      </div>
      <p className="pol-help">
        {visas.bordersClosed
          ? "Fechadas: estrangeiros só entram com visto aprovado. Mudam por lei no parlamento."
          : "Abertas: qualquer um entra sem visto. Mudam por lei no parlamento."}
      </p>
      {visas.canDecide && (
        <>
          <h4>Pedidos de visto</h4>
          {visas.pending.length === 0 ? (
            <p className="pol-muted">Nenhum pedido em análise.</p>
          ) : (
            <ul className="pol-list" aria-label="Pedidos de visto">
              {visas.pending.map((holder) => (
                <li key={holder.accountId}>
                  <span className="pol-grow">
                    {who(holder)} · pediu {shortTime(holder.at)}
                  </span>
                  <button
                    type="button"
                    className="pol-button"
                    disabled={busy}
                    onClick={() => void decide(holder.accountId, "approve")}
                  >
                    Aprovar
                  </button>
                  <button
                    type="button"
                    className="pol-button ghost"
                    disabled={busy}
                    onClick={() => void decide(holder.accountId, "refuse")}
                  >
                    Recusar
                  </button>
                </li>
              ))}
            </ul>
          )}
          <h4>Vistos aprovados</h4>
          {visas.approved.length === 0 ? (
            <p className="pol-muted">Nenhum visto aprovado.</p>
          ) : (
            <ul className="pol-list" aria-label="Vistos aprovados">
              {visas.approved.map((holder) => (
                <li key={holder.accountId}>
                  <span className="pol-grow">
                    {who(holder)} · desde {shortTime(holder.at)}
                  </span>
                  <button
                    type="button"
                    className="pol-button ghost"
                    disabled={busy}
                    onClick={() => void decide(holder.accountId, "revoke")}
                  >
                    Revogar
                  </button>
                </li>
              ))}
            </ul>
          )}
          <p className="pol-help">O visto não vence. Cada jogador tem até 3; o 4º aprovado derruba o mais antigo.</p>
        </>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
