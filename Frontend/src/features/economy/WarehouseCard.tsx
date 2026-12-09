import "../../styles/business.css";
import { ResourceIcon, type ResourceId } from "../world/frame/Frame";
import type { PlayerView } from "../world/types";
import { number } from "./format";

/** Armazém no topo de Negócios (NegociosCel.html): ocupação, os 4 recursos e atalhos. */
export function WarehouseCard({ me, onMarket, onAuctions }: { me: PlayerView; onMarket: () => void; onAuctions: () => void }) {
  const w = me.warehouse;
  const items: [ResourceId, string, number][] = [
    ["ouro", "Ouro", w.ouro],
    ["petroleo", "Petróleo", w.petroleo],
    ["couro", "Couro", w.couro],
    ["trm", "TRM", w.trm],
  ];
  const percent = w.capacity > 0 ? Math.min(100, (w.used / w.capacity) * 100) : 0;
  return (
    <section className="card biz-store" aria-label="Recursos">
      <div className="biz-store-head">
        <p className="lbl">Armazém</p>
        <p className="sm">
          <span className="fig">{number.format(w.used)}</span> <span className="mut">de {number.format(w.capacity)}</span>
        </p>
      </div>
      <div className="biz-bar" aria-hidden="true">
        <div style={{ width: `${percent}%` }} />
      </div>
      <ul className="biz-store-items" aria-label="Recursos no armazém">
        {items.map(([id, label, value]) => (
          <li key={id}>
            <ResourceIcon id={id} size={20} />
            <span>
              <span className="fig">{number.format(value)}</span>
              <span className="sm mut">{label}</span>
            </span>
          </li>
        ))}
      </ul>
      <div className="biz-store-actions">
        <button type="button" className="btn2" onClick={onMarket}>
          Ir ao mercado
        </button>
        <button type="button" className="btn2" onClick={onAuctions}>
          Leilões
        </button>
      </div>
    </section>
  );
}
