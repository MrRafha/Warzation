import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money, number, resourceName } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";
import { AuctionsSection } from "./AuctionsSection";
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
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(async () => {
    const [view, points] = await Promise.all([
      run(() => getMarket(api, worldId, resource)),
      run(() => getChart(api, worldId, resource, 1)),
    ]);
    setMarket(view);
    setChart(points);
  }, [api, worldId, resource, run]);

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

  return (
    <section className="tab-panel" aria-label="Mercado">
      <h2 className="screen-title">Mercado</h2>
      <nav className="tab-bar" aria-label="Recursos do mercado">
        {RESOURCES.map((item) => (
          <button
            key={item}
            type="button"
            className="tab-button"
            aria-current={item === resource ? "page" : undefined}
            onClick={() => {
              setNotice(null);
              setResource(item);
            }}
          >
            {resourceName[item]}
          </button>
        ))}
      </nav>
      <p className="small">
        Preço de {name}: {market.price == null ? "sem anúncios" : `${money.format(market.price)} por unidade`}{" "}
        <span className="muted">(média ponderada dos 10 anúncios mais baratos). Sem taxa.</span>
      </p>
      <p className="muted small">
        Você tem {money.format(market.money)}, {number.format(market.stock[resource])} de {name} e cabem mais{" "}
        {number.format(market.room)} unidades no armazém.
      </p>
      {notice && (
        <p className="small" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />

      <h3>Anúncios</h3>
      {market.offers.length === 0 ? (
        <p className="muted small">Ninguém está vendendo {name}.</p>
      ) : (
        <ul className="rows" aria-label="Anúncios">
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
      )}

      <h3>Vender {name}</h3>
      <div className="pol-field">
        <label htmlFor="mk-units">Quantidade</label>
        <input
          id="mk-units"
          type="number"
          min={1}
          max={market.maxUnits}
          value={sellUnits}
          onChange={(event) => setSellUnits(event.target.value)}
        />
        <label htmlFor="mk-price">Preço por unidade</label>
        <input
          id="mk-price"
          type="number"
          min={market.minPrice}
          max={market.maxPrice}
          value={sellPrice}
          onChange={(event) => setSellPrice(event.target.value)}
        />
        <button
          type="button"
          className="pol-button"
          disabled={busy || sellProblem != null || !(units >= 1) || !(price >= market.minPrice)}
          onClick={() =>
            void apply(
              () => sellOffer(api, worldId, resource, units, price),
              `Anunciou ${number.format(units)} de ${name} a ${money.format(price)}.`,
            ).then(() => {
              setSellUnits("");
              setSellPrice("");
            })
          }
        >
          Anunciar
        </button>
        {sellProblem && <span className="muted small"> {sellProblem}</span>}
      </div>
      <p className="muted small">
        O recurso sai do armazém ao anunciar e o dinheiro entra a cada compra. Até {number.format(market.maxUnits)}{" "}
        unidades, de {money.format(market.minPrice)} a {money.format(market.maxPrice)} cada.
      </p>

      {market.myOffers.length > 0 && (
        <>
          <h3>Meus anúncios</h3>
          <ul className="rows" aria-label="Meus anúncios">
            {market.myOffers.map((offer) => (
              <li key={offer.id} className="small">
                {resourceName[offer.resource]}: {number.format(offer.unitsLeft)} de {number.format(offer.units)} a{" "}
                {money.format(offer.price)}{" "}
                <button
                  type="button"
                  className="link-button"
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
        </>
      )}

      {chart && chart.points.length > 0 && (
        <>
          <h3>Últimas 24 horas</h3>
          <table className="small" aria-label="Histórico do mercado">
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
              {chart.points
                .slice()
                .reverse()
                .map((point) => (
                  <tr key={point.at}>
                    <td>{new Date(point.at).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}</td>
                    <td>{point.price == null ? "—" : money.format(point.price)}</td>
                    <td>{point.saleAverage == null ? "—" : money.format(point.saleAverage)}</td>
                    <td>{number.format(point.volume)}</td>
                    <td>{point.trades}</td>
                  </tr>
                ))}
            </tbody>
          </table>
        </>
      )}
      <AuctionsSection api={api} worldId={worldId} />
    </section>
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
    <li className="small">
      <strong>{money.format(offer.price)}</strong> · {number.format(offer.unitsLeft)} unidades ·{" "}
      {offer.sellerName ?? offer.sellerId}
      {offer.mine ? (
        <span className="muted"> (seu)</span>
      ) : (
        <>
          {" "}
          <input
            aria-label={`Quantidade a comprar de ${offer.sellerName ?? offer.sellerId}`}
            type="number"
            min={1}
            max={offer.unitsLeft}
            value={amount}
            onChange={(event) => onAmount(event.target.value)}
          />
          <button
            type="button"
            className="link-button"
            disabled={busy || !(count >= 1) || count > offer.unitsLeft}
            onClick={() => onBuy(count)}
          >
            Comprar
          </button>
        </>
      )}
    </li>
  );
}
