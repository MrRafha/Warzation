import { abundanceLabel, resourceLabel, terrainColor, DEFAULT_TERRAIN_COLOR } from "./labels";
import type { ProvinceDetails, Scenario } from "./types";

type Props = {
  scenario: Scenario;
  provinceId: string | null;
  onSelect: (provinceId: string) => void;
  /** Dados do mundo; sem eles, o dono aparece como indefinido em vez de inventado. */
  details?: ProvinceDetails;
};

/** Dados de uma província: o que vem do cenário e, dentro de um mundo, o país dono. */
export function ProvincePanel({ scenario, provinceId, onSelect, details }: Props) {
  const province = provinceId ? scenario.provinces.get(provinceId) : undefined;

  if (!province) {
    return (
      <aside className="province-panel" aria-label="Província selecionada">
        <p className="muted">Selecione uma província no mapa ou na lista.</p>
      </aside>
    );
  }

  const isCapital = scenario.capitals.has(province.id);
  const neighbours = scenario.neighbours.get(province.id) ?? [];
  const terrain = scenario.terrainNames.get(province.terrain) ?? province.terrain;

  return (
    <div className="province-panel prov-head">
      <p className="lbl">{scenario.stateNames.get(province.state) ?? province.state}</p>
      <h2>{province.name}</h2>
      <p className="sm mut">
        Cidade principal: <span className="prov-ink">{province.mainCity.name}</span>
        {isCapital && " (capital do estado)"}
      </p>
      {details?.facts.map((fact) => (
        <p key={fact.label} className="prov-here sm">
          {fact.label} {fact.value}
        </p>
      ))}

      <dl className="prov-facts">
        <div>
          <dt>País</dt>
          <dd>
            {details?.owner && (
              <span className="prov-swatch" style={{ background: details.owner.color }} aria-hidden="true" />
            )}
            {details ? (details.owner?.label ?? "Sem dono") : "— (entre num mundo)"}
          </dd>
        </div>
        <div>
          <dt>Terreno</dt>
          <dd>
            <span className="prov-swatch" style={{ background: terrainColor[province.terrain] ?? DEFAULT_TERRAIN_COLOR }}
              aria-hidden="true" />
            {terrain}
          </dd>
        </div>
        <div>
          <dt>Costa</dt>
          <dd>{province.coastal ? "Sim" : "Não"}</dd>
        </div>
        <div>
          <dt>Depósitos</dt>
          <dd>
            {province.deposits.length === 0
              ? "Nenhum"
              : province.deposits
                  .map((deposit) => `${resourceLabel[deposit.resource]} (${abundanceLabel[deposit.abundance]})`)
                  .join(", ")}
          </dd>
        </div>
      </dl>

      <h3>Vizinhas ({neighbours.length})</h3>
      <p className="sm mut">Dá para viajar direto para elas. Toque para ver.</p>
      <ul className="neighbour-list">
        {neighbours.map((id) => {
          const neighbour = scenario.provinces.get(id);
          return (
            <li key={id}>
              <button type="button" className="link-button" onClick={() => onSelect(id)}>
                {neighbour?.name ?? id}
              </button>
              {neighbour && neighbour.state !== province.state && (
                <span className="muted"> · {neighbour.state}</span>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}
