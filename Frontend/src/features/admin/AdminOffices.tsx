import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { officeOptions, setGovernor, setHead, type AdminCall, type AdminPlayer, type OfficeOptions } from "./adminApi";
import { messageOf } from "./adminFormat";

type Props = {
  api: ApiClient;
  call: AdminCall;
  worldId: string;
  player: AdminPlayer;
  onClose: () => void;
  onDone: (message: string) => void;
};

/**
 * Cargos pelo admin: chefe de Estado do país do jogador ou governador de uma
 * província desse país. Troca na hora quem está no cargo.
 */
export function AdminOffices({ api, call, worldId, player, onClose, onDone }: Props) {
  const [options, setOptions] = useState<OfficeOptions | null>(null);
  const [province, setProvince] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let alive = true;
    call((token) => officeOptions(api, token, worldId, player.accountId))
      .then((found) => {
        if (!alive) return;
        setOptions(found);
        setProvince(found.provinces[0]?.id ?? "");
      })
      .catch((caught) => alive && setError(messageOf(caught)));
    return () => {
      alive = false;
    };
  }, [api, call, worldId, player.accountId]);

  async function apply(action: (token: string) => Promise<OfficeOptions>, message: string) {
    setBusy(true);
    try {
      setOptions(await call(action));
      setError(null);
      onDone(message);
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  const chosen = options?.provinces.find((row) => row.id === province);
  return (
    <div className="pol-well" role="group" aria-label={`Cargos de ${player.name}`}>
      <p>
        Cargos para {player.name}, cidadão de {player.countryId}. Quem estiver no cargo sai na hora; as eleições
        seguem no calendário.
      </p>
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
      {!options ? (
        !error && <p className="pol-muted">Carregando cargos…</p>
      ) : (
        <>
          <p className="pol-muted">
            Chefe de Estado de {options.countryId} agora: {options.headName ?? "ninguém"}.
          </p>
          <div className="pol-actions">
            <button
              type="button"
              className="pol-button primary"
              disabled={busy || options.headId === player.accountId}
              onClick={() =>
                void apply(
                  (token) => setHead(api, token, worldId, player.accountId),
                  `${player.name} agora é chefe de Estado de ${options.countryId}.`,
                )
              }
            >
              Pôr como chefe de Estado
            </button>
          </div>
          {options.provinces.length > 0 && (
            <>
              <div className="pol-field">
                <label htmlFor="admin-governo">Província</label>
                <select id="admin-governo" value={province} onChange={(event) => setProvince(event.target.value)}>
                  {options.provinces.map((row) => (
                    <option key={row.id} value={row.id}>
                      {row.name} (governador: {row.governorName ?? "vago"})
                    </option>
                  ))}
                </select>
              </div>
              <div className="pol-actions">
                <button
                  type="button"
                  className="pol-button primary"
                  disabled={busy || !chosen || chosen.governorId === player.accountId}
                  onClick={() =>
                    void apply(
                      (token) => setGovernor(api, token, worldId, player.accountId, province),
                      `${player.name} agora governa ${chosen?.name ?? province}.`,
                    )
                  }
                >
                  Pôr como governador
                </button>
              </div>
            </>
          )}
        </>
      )}
      <div className="pol-actions">
        <button type="button" className="pol-button ghost" onClick={onClose}>
          Fechar
        </button>
      </div>
    </div>
  );
}
