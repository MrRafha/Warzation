import data from "@scenarios/nordeste-teste/scenario.json";
import geometryText from "@scenarios/nordeste-teste/provinces.geojson?raw";
import { buildScenario } from "../features/map/scenario";
import type { GeometryCollection, Scenario, ScenarioData, ScenarioResponse } from "../features/map/types";

/** Cenário real de Backend/data como resposta da API, para testes. */
export function scenarioResponseFixture(): ScenarioResponse {
  return {
    scenario: data as unknown as ScenarioData,
    geometry: JSON.parse(geometryText) as GeometryCollection,
  };
}

export async function loadFixtureScenario(): Promise<Scenario> {
  const response = scenarioResponseFixture();
  return buildScenario(response.scenario, response.geometry);
}
