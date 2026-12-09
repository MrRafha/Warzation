import { useCallback, useEffect, useState } from "react";
import type { Scenario } from "./types";

export type ScenarioState =
  | { status: "loading" }
  | { status: "ready"; scenario: Scenario }
  | { status: "error"; message: string };

export function useScenario(load: () => Promise<Scenario>) {
  const [state, setState] = useState<ScenarioState>({ status: "loading" });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    setState({ status: "loading" });
    load()
      .then((scenario) => active && setState({ status: "ready", scenario }))
      .catch((error: unknown) => {
        if (active) {
          setState({ status: "error", message: error instanceof Error ? error.message : "Erro ao carregar o mapa" });
        }
      });
    return () => {
      active = false;
    };
  }, [load, attempt]);

  const retry = useCallback(() => setAttempt((n) => n + 1), []);
  return { state, retry };
}
