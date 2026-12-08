import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { actEmbargo, getEmbargoes, type EmbargoAction, type EmbargoesView } from "./diplomacyApi";

type Props = { api: ApiClient; worldId: string; countryId: string };

/**
 * Diplomacia do país: embargos (Docs/01, seção 5.4). O chefe de Estado e o
 * Ministro das Relações Exteriores impõem e tiram; todos veem.
 */
export function EmbargoSection({ api, worldId, countryId }: Props) {
  const [view, setView] = useState<EmbargoesView | null>(null);
  const [target, setTarget] = useState("");
  const { busy, error, run } = useCommand();

  const load = useCallback(() => {
    getEmbargoes(api, worldId, countryId).then(
      (result) => setView(Array.isArray(result?.imposed) ? result : null),
      () => setView(null),
    );
  }, [api, worldId, countryId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!view) {
    return null;
  }

  const act = async (targetId: string, action: EmbargoAction) => {
    const result = await run(() => actEmbargo(api, worldId, countryId, targetId, action));
    if (result) {
      setView(result.embargoes);
      setTarget("");
    }
  };

  return (
    <section className="pol-section" aria-labelledby="pais-diplomacia">
      <div className="pol-section-head">
        <h3 id="pais-diplomacia">Diplomacia</h3>
      </div>
      <p className="pol-help">
        Embargo: os cidadãos do país embargado não compram no mercado os anúncios dos cidadãos de {view.countryName}. Só
        quem impôs tira.
      </p>
      <h4>Embargados por {view.countryName}</h4>
      {view.imposed.length === 0 ? (
        <p className="pol-muted">Nenhum.</p>
      ) : (
        <ul className="pol-list" aria-label="Países embargados">
          {view.imposed.map((item) => (
            <li key={item.countryId}>
              {item.countryName}
              {view.canManage && (
                <>
                  {" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => void act(item.countryId, "TIRAR")}
                  >
                    Tirar embargo
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
      <h4>Embargam {view.countryName}</h4>
      {view.received.length === 0 ? (
        <p className="pol-muted">Nenhum.</p>
      ) : (
        <ul className="pol-list" aria-label="Países que embargam">
          {view.received.map((item) => (
            <li key={item.countryId}>{item.countryName}</li>
          ))}
        </ul>
      )}
      {view.canManage && view.targets.length > 0 && (
        <div className="pol-field">
          <label htmlFor="embargo-alvo">Embargar</label>
          <select id="embargo-alvo" value={target} onChange={(event) => setTarget(event.target.value)}>
            <option value="">Escolha um país</option>
            {view.targets.map((option) => (
              <option key={option.countryId} value={option.countryId}>
                {option.countryName}
              </option>
            ))}
          </select>
          <button
            type="button"
            className="pol-button"
            disabled={busy || target === ""}
            onClick={() => void act(target, "IMPOR")}
          >
            Impor embargo
          </button>
        </div>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
