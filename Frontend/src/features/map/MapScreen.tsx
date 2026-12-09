import { useEffect, useRef, useState, type ReactNode } from "react";
import { DEFAULT_TERRAIN_COLOR, terrainColor } from "./labels";
import { ProvinceList } from "./ProvinceList";
import { ProvincePanel } from "./ProvincePanel";
import { ScenarioMap } from "./ScenarioMap";
import type { MapOverlay, Scenario } from "./types";
import { useScenario } from "./useScenario";
import { ErrorState } from "../states/States";
import "../../styles/province.css";

type Props = {
  loadScenario: () => Promise<Scenario>;
  /** Conteúdo extra acima do mapa (ex.: lobby de partidas). */
  aside?: ReactNode;
  /** Estado da partida desenhado sobre o mapa. */
  overlay?: MapOverlay;
  /** Conteúdo extra abaixo dos dados da província no pop-up (ex.: ações dentro de um mundo). */
  renderSelected?: (provinceId: string) => ReactNode;
  /** Província já selecionada ao abrir (ex.: vinda da busca global). */
  initialSelectedId?: string | null;
};

/**
 * Mapa ocupando o centro da tela; a província clicada abre num pop-up com
 * os dados dela e, dentro de um mundo, as ações.
 */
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
  const province = selectedId ? scenario.provinces.get(selectedId) : undefined;
  return (
    <div className="map-screen">
      {aside}
      <div className="map-column">
        <p className="map-hint sm mut">Toque numa província para ver os detalhes.</p>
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
      <ProvinceList scenario={scenario} selectedId={selectedId} onSelect={setSelectedId} />
      {province && (
        <ProvinceDialog title={province.name} onClose={() => setSelectedId(null)}>
          <ProvincePanel
            scenario={scenario}
            provinceId={province.id}
            onSelect={setSelectedId}
            details={overlay?.details.get(province.id)}
          />
          {renderSelected?.(province.id)}
        </ProvinceDialog>
      )}
    </div>
  );
}

/** Pop-up da província: fecha no X, no Esc ou tocando fora. */
function ProvinceDialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const closeRef = useRef<HTMLButtonElement>(null);
  const bodyRef = useRef<HTMLDivElement>(null);
  const closeLatest = useRef(onClose);
  useEffect(() => {
    closeLatest.current = onClose;
  });
  useEffect(() => {
    closeRef.current?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        closeLatest.current();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);
  // Ao trocar de província (pelas vizinhas), volta ao topo.
  useEffect(() => {
    bodyRef.current?.scrollTo?.({ top: 0 });
  }, [title]);

  return (
    <div className="prov-backdrop" onClick={onClose}>
      <section
        className="prov-dialog"
        role="dialog"
        aria-modal="true"
        aria-label="Província selecionada"
        onClick={(event) => event.stopPropagation()}
      >
        <button ref={closeRef} type="button" className="prov-close" aria-label={`Fechar ${title}`} onClick={onClose}>
          ×
        </button>
        <div className="prov-dialog-body" ref={bodyRef}>
          {children}
        </div>
      </section>
    </div>
  );
}
