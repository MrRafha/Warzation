import { abundanceLabel, resourceLabel } from "./labels";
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

  return (
    <aside className="province-panel" aria-label="Província selecionada">
      <p className="eyebrow">{scenario.stateNames.get(province.state) ?? province.state}</p>
      <h2>{province.name}</h2>

      <dl className="province-facts">
        <dt>Cidade principal</dt>
        <dd>
          {province.mainCity.name}
          {isCapital && " (capital no cenário)"}
        </dd>

        <dt>País</dt>
        <dd>{details ? (details.owner?.label ?? "Sem dono") : "— (entre num mundo)"}</dd>

        {details?.facts.map((fact) => (
          <div key={fact.label} className="fact-row">
            <dt>{fact.label}</dt>
            <dd>{fact.value}</dd>
          </div>
        ))}

        <dt>Terreno</dt>
        <dd>{scenario.terrainNames.get(province.terrain) ?? province.terrain}</dd>

        <dt>Costa</dt>
        <dd>{province.coastal ? "Sim" : "Não"}</dd>

        <dt>Depósitos</dt>
        <dd>
          {province.deposits.length === 0
            ? "Nenhum"
            : province.deposits
                .map((deposit) => `${resourceLabel[deposit.resource]} (${abundanceLabel[deposit.abundance]})`)
                .join(", ")}
        </dd>
      </dl>

      <h3>Conexões ({neighbours.length})</h3>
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
    </aside>
  );
}
