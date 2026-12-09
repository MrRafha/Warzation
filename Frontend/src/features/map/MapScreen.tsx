import { useState, type ReactNode } from "react";
import { DEFAULT_TERRAIN_COLOR, terrainColor } from "./labels";
import { ProvinceList } from "./ProvinceList";
import { ProvincePanel } from "./ProvincePanel";
import { ScenarioMap } from "./ScenarioMap";
import type { MapOverlay, Scenario } from "./types";
import { useScenario } from "./useScenario";
import { ErrorState } from "../states/States";

type Props = {
  loadScenario: () => Promise<Scenario>;
  /** Conteúdo extra no topo da coluna lateral (ex.: lobby de partidas). */
  aside?: ReactNode;
  /** Estado da partida desenhado sobre o mapa. */
  overlay?: MapOverlay;
  /** Conteúdo extra abaixo do painel da província selecionada (ex.: ações dentro de um mundo). */
  renderSelected?: (provinceId: string) => ReactNode;
  /** Província já selecionada ao abrir (ex.: vinda da busca global). */
  initialSelectedId?: string | null;
};

export function MapScreen({ loadScenario, aside, overlay, renderSelected, initialSelectedId = null }: Props) {
  const { state, retry } = useScenario(loadScenario);
  const [selectedId, setSelectedId] = useState<string | null>(initialSelectedId);

  if (state.status === "loading") {
    return <p className="muted" role="status">Carregando mapa...</p>;
  }
  if (state.status === "error") {
    return (
      <ErrorState message={`Não deu para carregar o mapa: ${state.message}`} onRetry={retry} />
    );
  }

  const { scenario } = state;
  return (
    <div className="map-screen">
      <div className="map-column">
        <ScenarioMap scenario={scenario} selectedId={selectedId} onSelect={setSelectedId} overlay={overlay} />
        {overlay ? (
          <ul className="terrain-legend" aria-label="Legenda de donos">
            {overlay.legend.map((item) => (
              <li key={item.label}>
                <span style={{ background: item.color }} aria-hidden="true" />
                {item.label}
              </li>
            ))}
          </ul>
        ) : (
          <ul className="terrain-legend" aria-label="Legenda de terrenos">
            {scenario.data.terrains.map((terrain) => (
              <li key={terrain.id}>
                <span style={{ background: terrainColor[terrain.id] ?? DEFAULT_TERRAIN_COLOR }} aria-hidden="true" />
                {terrain.name}
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="side-column">
        {aside}
        <ProvincePanel
          scenario={scenario}
          provinceId={selectedId}
          onSelect={setSelectedId}
          details={selectedId ? overlay?.details.get(selectedId) : undefined}
        />
        {selectedId && renderSelected?.(selectedId)}
        <ProvinceList scenario={scenario} selectedId={selectedId} onSelect={setSelectedId} />
      </div>
    </div>
  );
}
