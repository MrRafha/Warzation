import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money, number, resourceName } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { ResourceIcon, type ResourceId } from "../world/frame/Frame";
import "../../styles/market.css";
import {
  buyOffer,
  cancelOffer,
  getChart,
  getMarket,
  sellOffer,
  type ChartView,
  type MarketOffer,
  type MarketResource,
  type MarketResult,
  type MarketView,
} from "./marketApi";

type Props = { api: ApiClient; worldId: string; me: PlayerView; onPlayer: (player: PlayerView) => void };

const RESOURCES: MarketResource[] = ["COURO", "TRM", "PETROLEO", "OURO"];

/**
 * Mercado (Docs/01, seção 5.4): anúncios do mais barato ao mais caro, compra
 * parcial, um anúncio aberto por recurso e o histórico a cada 2 horas.
 */
export function MarketTab({ api, worldId, onPlayer }: Props) {
  const [resource, setResource] = useState<MarketResource>("COURO");
  const [market, setMarket] = useState<MarketView | null>(null);
  const [chart, setChart] = useState<ChartView | null>(null);
  const [amounts, setAmounts] = useState<Record<string, string>>({});
  const [sellUnits, setSellUnits] = useState("");
  const [sellPrice, setSellPrice] = useState("");
  const [notice, setNotice] = useState<string | null>(null);
  const [days, setDays] = useState(1);
  const [view, setView] = useState<"comprar" | "vender" | "minhas">("comprar");
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(async () => {
    const [view, points] = await Promise.all([
      run(() => getMarket(api, worldId, resource)),
      run(() => getChart(api, worldId, resource, days)),
    ]);
    setMarket(view);
    setChart(points);
  }, [api, worldId, resource, days, run]);

  useEffect(() => {
    void load();
  }, [load]);

  const apply = async (action: () => Promise<MarketResult>, message: string) => {
    setNotice(null);
    const result = await run(action);
    if (result) {
      setMarket(result.market);
      setNotice(message);
      const player = await run(() => getMe(api, worldId));
      if (player) {
        onPlayer(player);
      }
    }
  };

  if (!market) {
    return (
      <section className="tab-panel" aria-label="Mercado">
        <h2 className="screen-title">Mercado</h2>
        <ErrorLine message={error} />
      </section>
    );
  }

  const name = resourceName[resource];
  const next = market.nextListingAt[resource];
  const wait = next ? secondsUntil(next, now) : null;
  const open = market.myOffers.find((offer) => offer.resource === resource);
  const units = Number(sellUnits);
  const price = Number(sellPrice);
  const sellProblem = open
    ? "Você já tem um anúncio aberto deste recurso."
    : wait != null && wait > 0
      ? `Novo anúncio de ${name} em ${formatDuration(wait)}.`
      : null;

  const points = chart?.points ?? [];
  const prices = points.map((point) => point.price).filter((value): value is number => value != null);
  const first = prices[0];
  const change = first && market.price != null ? Math.round(((market.price - first) / first) * 100) : null;
  const bestBuy = market.offers.find((offer) => !offer.mine)?.price ?? null;

  return (
    <section className="tab-panel mkt" aria-label="Mercado">
      <h2 className="screen-title">Mercado</h2>
      <nav className="mkt-res" aria-label="Recursos do mercado">
        {RESOURCES.map((item) => (
          <button
            key={item}
            type="button"
            aria-current={item === resource ? "page" : undefined}
            onClick={() => {
              setNotice(null);
              setResource(item);
            }}
          >
            <ResourceIcon id={RES_ID[item]} />
            {RES_LABEL[item]}
          </button>
        ))}
      </nav>

      <section className="card mkt-price" aria-label={`Preço de ${name}`}>
        <div className="mkt-price-head">
          <span className="fig mkt-price-n">{market.price == null ? "—" : money.format(market.price)}</span>
          {change != null && (
            <span className={change >= 0 ? "fig sm pos" : "fig sm neg"}>
              {change >= 0 ? "+" : ""}
              {change}% em {days === 1 ? "24 h" : `${days} d`}
            </span>
          )}
          <span className="mkt-range" role="group" aria-label="Período do gráfico">
            {[1, 7, 30].map((value) => (
              <button key={value} type="button" aria-pressed={days === value} onClick={() => setDays(value)}>
                {value === 1 ? "24 h" : `${value} d`}
              </button>
            ))}
          </span>
        </div>
        <PriceChart points={points} />
        <p className="sm mkt-price-foot">
          <span className="mut">
            Menor venda <span className="fig ink">{bestBuy == null ? "—" : money.format(bestBuy)}</span>
          </span>
          <span className="mut">Média dos 10 mais baratos · sem taxa</span>
        </p>
      </section>

      <p className="sm mut">
        Você tem <span className="fig ink">{money.format(market.money)}</span>,{" "}
        <span className="fig ink">{number.format(market.stock[resource])}</span> de {name} e cabem mais{" "}
        <span className="fig ink">{number.format(market.room)}</span> no armazém.
      </p>
      {notice && (
        <p className="sm mkt-notice" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />

      <div className="mkt-tabs" role="tablist" aria-label="Operação">
        <button type="button" role="tab" aria-selected={view === "comprar"} onClick={() => setView("comprar")}>
          Comprar
        </button>
        <button type="button" role="tab" aria-selected={view === "vender"} onClick={() => setView("vender")}>
          Vender
        </button>
        <button type="button" role="tab" aria-selected={view === "minhas"} onClick={() => setView("minhas")}>
          Minhas ofertas
          {market.myOffers.length > 0 && <span className="fig"> {market.myOffers.length}</span>}
        </button>
      </div>

      {view === "comprar" &&
        (market.offers.length === 0 ? (
          <p className="card mkt-empty mut">Ninguém está vendendo {name}.</p>
        ) : (
          <div className="card mkt-table">
            <div className="mkt-row head">
              <span className="lbl">Preço</span>
              <span className="lbl">Qtd</span>
              <span className="lbl">Vendedor</span>
              <span />
            </div>
            <ul aria-label="Anúncios">
              {market.offers.map((offer) => (
                <OfferRow
                  key={offer.id}
                  offer={offer}
                  amount={amounts[offer.id] ?? ""}
                  busy={busy}
                  onAmount={(value) => setAmounts((all) => ({ ...all, [offer.id]: value }))}
                  onBuy={(count) =>
                    void apply(
                      () => buyOffer(api, worldId, offer.id, count),
                      `Comprou ${number.format(count)} de ${name} por ${money.format(count * offer.price)}.`,
                    )
                  }
                />
              ))}
            </ul>
          </div>
        ))}

      {view === "vender" && (
        <section className="card mkt-form" aria-label={`Vender ${name}`}>
          <h3 className="lbl">Vender {name}</h3>
          <div className="mkt-fields">
            <label className="sm mut" htmlFor="mk-units">
              Quantidade
              <input
                id="mk-units"
                type="number"
                min={1}
                max={market.maxUnits}
                value={sellUnits}
                onChange={(event) => setSellUnits(event.target.value)}
              />
            </label>
            <label className="sm mut" htmlFor="mk-price">
              Preço por unidade
              <input
                id="mk-price"
                type="number"
                min={market.minPrice}
                max={market.maxPrice}
                value={sellPrice}
                onChange={(event) => setSellPrice(event.target.value)}
              />
            </label>
          </div>
          <button
            type="button"
            className="btn"
            disabled={busy || sellProblem != null || !(units >= 1) || !(price >= market.minPrice)}
            onClick={() =>
              void apply(
                () => sellOffer(api, worldId, resource, units, price),
                `Anunciou ${number.format(units)} de ${name} a ${money.format(price)}.`,
              ).then(() => {
                setSellUnits("");
                setSellPrice("");
                setView("minhas");
              })
            }
          >
            Anunciar
          </button>
          {sellProblem && <p className="sm notice">{sellProblem}</p>}
          <p className="sm mut">
            O recurso sai do armazém ao anunciar e o dinheiro entra a cada compra. Até{" "}
            {number.format(market.maxUnits)} unidades, de {money.format(market.minPrice)} a{" "}
            {money.format(market.maxPrice)} cada.
          </p>
        </section>
      )}

      {view === "minhas" &&
        (market.myOffers.length === 0 ? (
          <p className="card mkt-empty mut">Você não tem anúncios abertos.</p>
        ) : (
          <ul className="card mkt-mine" aria-label="Meus anúncios">
            {market.myOffers.map((offer) => (
              <li key={offer.id} className="sm">
                <span>
                  {resourceName[offer.resource]}:{" "}
                  <span className="fig">
                    {number.format(offer.unitsLeft)}/{number.format(offer.units)}
                  </span>{" "}
                  a <span className="fig">{money.format(offer.price)}</span>
                </span>
                <button
                  type="button"
                  className="btn2"
                  disabled={busy}
                  onClick={() =>
                    void apply(
                      () => cancelOffer(api, worldId, offer.id),
                      `Anúncio cancelado: ${number.format(offer.unitsLeft)} unidades voltaram ao armazém.`,
                    )
                  }
                >
                  Cancelar
                </button>
              </li>
            ))}
          </ul>
        ))}

      {points.length > 0 && (
        <details className="mkt-history">
          <summary className="sm">Ver tabela do período</summary>
          <table className="sm" aria-label="Histórico do mercado">
            <thead>
              <tr>
                <th>Hora</th>
                <th>Preço</th>
                <th>Média das vendas</th>
                <th>Volume</th>
                <th>Vendas</th>
              </tr>
            </thead>
            <tbody>
              {points
                .slice()
                .reverse()
                .map((point) => (
                  <tr key={point.at}>
                    <td>{new Date(point.at).toLocaleString("pt-BR", { day: "2-digit", hour: "2-digit", minute: "2-digit" })}</td>
                    <td className="fig">{point.price == null ? "—" : money.format(point.price)}</td>
                    <td className="fig">{point.saleAverage == null ? "—" : money.format(point.saleAverage)}</td>
                    <td className="fig">{number.format(point.volume)}</td>
                    <td className="fig">{point.trades}</td>
                  </tr>
                ))}
            </tbody>
          </table>
        </details>
      )}
    </section>
  );
}

const RES_LABEL: Record<MarketResource, string> = { COURO: "Couro", TRM: "TRM", PETROLEO: "Petróleo", OURO: "Ouro" };

const RES_ID: Record<MarketResource, ResourceId> = { COURO: "couro", TRM: "trm", PETROLEO: "petroleo", OURO: "ouro" };

/** Linha do preço no período, com barras de volume embaixo. */
function PriceChart({ points }: { points: ChartView["points"] }) {
  const priced = points.filter((point) => point.price != null);
  if (priced.length < 2) {
    return <p className="sm mut mkt-chart-empty">Sem vendas suficientes para o gráfico.</p>;
  }
  const width = 320;
  const height = 96;
  const values = priced.map((point) => point.price as number);
  const min = Math.min(...values);
  const max = Math.max(...values);
  const span = max - min || 1;
  const step = width / (priced.length - 1);
  const line = priced
    .map((point, i) => `${i === 0 ? "M" : "L"}${(i * step).toFixed(1)} ${(8 + (1 - ((point.price as number) - min) / span) * (height - 32)).toFixed(1)}`)
    .join(" ");
  const maxVolume = Math.max(1, ...points.map((point) => point.volume));
  const barW = width / points.length;
  return (
    <svg className="mkt-chart" viewBox={`0 0 ${width} ${height}`} preserveAspectRatio="none" role="img"
      aria-label={`Preço de ${new Intl.NumberFormat("pt-BR").format(min)} a ${new Intl.NumberFormat("pt-BR").format(max)} no período`}>
      {points.map((point, i) => {
        const h = (point.volume / maxVolume) * 18;
        return <rect key={point.at} x={i * barW + 1} y={height - h} width={Math.max(1, barW - 2)} height={h} className="mkt-chart-vol" />;
      })}
      <path d={line} className="mkt-chart-line" />
    </svg>
  );
}

function OfferRow({
  offer,
  amount,
  busy,
  onAmount,
  onBuy,
}: {
  offer: MarketOffer;
  amount: string;
  busy: boolean;
  onAmount: (value: string) => void;
  onBuy: (units: number) => void;
}) {
  const count = Number(amount);
  return (
    <li className="mkt-row">
      <span className="fig">{money.format(offer.price)}</span>
      <span className="fig sm">{number.format(offer.unitsLeft)} unidades</span>
      <span className="sm mut">{offer.sellerName ?? offer.sellerId}</span>
      {offer.mine ? (
        <span className="sm mut">seu</span>
      ) : (
        <span className="mkt-buy">
          <input
            aria-label={`Quantidade a comprar de ${offer.sellerName ?? offer.sellerId}`}
            type="number"
            min={1}
            max={offer.unitsLeft}
            placeholder="Qtd"
            value={amount}
            onChange={(event) => onAmount(event.target.value)}
          />
          <button
            type="button"
            className="btn"
            disabled={busy || !(count >= 1) || count > offer.unitsLeft}
            onClick={() => onBuy(count)}
          >
            Comprar
          </button>
        </span>
      )}
    </li>
  );
}
