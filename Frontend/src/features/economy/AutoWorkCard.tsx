import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { getAutoWork, startAutoWork, stopAutoWork, type AutoWorkView } from "./economyApi";
import { ErrorLine, useCommand } from "./useCommand";

const STOPPED: Record<string, string> = {
  NO_JOB: "você ficou sem emprego",
  NOT_AT_FACTORY: "você saiu da província da fábrica",
  TRAVELING: "você estava viajando",
  NOT_ENOUGH_CASH: "o caixa da fábrica não cobriu o salário",
  LEFT_WORLD: "você saiu do mundo",
};

/**
 * Modo automático de fábrica (Docs/06, T3): por 24 horas, um turno a cada 10
 * minutos, quando há HP. Para sozinho se o turno não puder sair.
 */
export function AutoWorkCard({
  api,
  worldId,
  blocked,
}: {
  api: ApiClient;
  worldId: string;
  /** Motivo para não poder ligar (viagem ou fora da província); falta de HP não impede. */
  blocked: string | null;
}) {
  const [auto, setAuto] = useState<AutoWorkView | null>(null);
  const { busy, error, run } = useCommand();
  const now = useNow(30_000);

  const load = useCallback(() => {
    getAutoWork(api, worldId).then(
      (view) => setAuto(view && typeof view.active === "boolean" ? view : null),
      () => setAuto(null),
    );
  }, [api, worldId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!auto) {
    return null;
  }
  const left = secondsUntil(auto.until, now);

  async function toggle() {
    const result = await run(() => (auto?.active ? stopAutoWork(api, worldId) : startAutoWork(api, worldId)));
    if (result) {
      setAuto(result);
    }
  }

  return (
    <div className="biz-auto" aria-label="Trabalho automático">
      <p className="sm">
        <span className="lbl">Automático</span>{" "}
        {auto.active
          ? `ligado: ${auto.turns} ${auto.turns === 1 ? "turno" : "turnos"} até agora${
              left != null && left > 0 ? `, termina em ${formatDuration(left)}` : ""
            }.`
          : `trabalha sozinho por 24 h, a cada ${auto.everyMinutes} min, quando houver HP.`}
      </p>
      {!auto.active && auto.stoppedBy && (
        <p className="sm mut" role="status">
          O último automático parou: {STOPPED[auto.stoppedBy] ?? auto.stoppedBy}.
        </p>
      )}
      <button
        type="button"
        className="biz-link sm"
        disabled={busy || (!auto.active && blocked != null)}
        onClick={() => void toggle()}
      >
        {auto.active ? "Desligar o automático" : "Ligar o automático"}
      </button>
      <ErrorLine message={error} />
    </div>
  );
}
