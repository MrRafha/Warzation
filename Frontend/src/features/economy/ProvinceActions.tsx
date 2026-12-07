import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { build, donate, factoriesIn, getProvince, quoteTravel, setAcademic, takeJob, travel } from "./economyApi";
import { buildingLabel, factoryLabel, money, number, resourceName, wageLabel } from "./format";
import type { FactoryView, ProvinceView, RulesView, TravelQuote } from "./types";
import { ErrorLine, useCommand } from "./useCommand";
import { requestVisa } from "../politics/politicsApi";

type Props = {
  api: ApiClient;
  worldId: string;
  provinceId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

const GIFT_FIELDS = ["money", "couro", "trm", "petroleo", "ouro"] as const;
type GiftField = (typeof GIFT_FIELDS)[number];

/** Província no mapa (Docs/05, 4.7): índices e prédios, tesouro, fábricas, viagem e carreira acadêmica. */
export function ProvinceActions({ api, worldId, provinceId, me, rules, onPlayer }: Props) {
  const [province, setProvince] = useState<ProvinceView | null>(null);
  const [factories, setFactories] = useState<FactoryView[]>([]);
  const [quote, setQuote] = useState<TravelQuote | null>(null);
  const [visaAsked, setVisaAsked] = useState<string[]>([]);
  const [buildType, setBuildType] = useState("ESCOLA");
  const [count, setCount] = useState("1");
  const [gift, setGift] = useState<Record<GiftField, string>>({ money: "", couro: "", trm: "", petroleo: "", ouro: "" });
  const { busy, error, run, setError } = useCommand();

  const load = useCallback(async () => {
    const [view, list] = await Promise.all([
      run(() => getProvince(api, worldId, provinceId)),
      run(() => factoriesIn(api, worldId, provinceId)),
    ]);
    setProvince(view);
    setFactories(list ?? []);
  }, [api, worldId, provinceId, run]);

  useEffect(() => {
    setQuote(null);
    setError(null);
    void load();
  }, [load, setError]);

  if (!province) {
    return <ErrorLine message={error} />;
  }

  const citizen = me.citizenship.id === province.countryId;
  const here = me.location.id === province.id;
  const amount = Number(count);
  const maxPerAction = rules?.buildings.maxPerAction ?? 100;
  const giftBody: Record<string, number> = {};
  GIFT_FIELDS.forEach((field) => {
    const value = Number(gift[field]);
    if (gift[field].trim() !== "" && Number.isFinite(value)) {
      giftBody[field] = value;
    }
  });

  async function afterProvince(action: () => Promise<{ province: ProvinceView; player: PlayerView }>) {
    const result = await run(action);
    if (result) {
      setProvince(result.province);
      onPlayer(result.player);
    }
    return result;
  }

  async function afterPlayer(action: () => Promise<{ player: PlayerView }>) {
    const result = await run(action);
    if (result) {
      onPlayer(result.player);
    }
    return result;
  }

  const t = province.treasury;
  return (
    <section className="card province-actions" aria-label={`Ações em ${province.name}`}>
      <h3>Bônus da região</h3>
      <ul className="player-card" aria-label="Bônus da região">
        {Object.entries(province.factoryBonus).map(([type, percent]) => (
          <li key={type}>
            <span>{factoryLabel[type] ?? type}</span> +{percent}%
          </li>
        ))}
      </ul>
      <h3>Índices e prédios</h3>
      <table className="table">
        <thead>
          <tr>
            <th>Prédio</th>
            <th>Índice</th>
            <th>Qtd.</th>
            <th>Próximo</th>
          </tr>
        </thead>
        <tbody>
          {province.buildings.map((b) => (
            <tr key={b.type}>
              <td>{buildingLabel[b.type]?.name ?? b.type}</td>
              <td>
                {buildingLabel[b.type]?.index} {b.index}
              </td>
              <td>{b.count}</td>
              <td className="small">
                {money.format(b.nextMoney)},{" "}
                {Object.entries(b.nextResources)
                  .map(([resource, units]) => `${number.format(units)} ${resourceName[resource] ?? resource}`)
                  .join(", ")}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <h3>Tesouro da província</h3>
      <p aria-label="Tesouro">
        {money.format(t.money)} · {number.format(t.couro)} couro · {number.format(t.trm)} TRM ·{" "}
        {number.format(t.petroleo)} petróleo · {number.format(t.ouro)} ouro
      </p>
      {citizen ? (
        <div className="actions" title="Só com cargo: governador, chefe de Estado ou Ministro de Urbanismo">
          <select aria-label="Prédio" value={buildType} onChange={(e) => setBuildType(e.target.value)}>
            {Object.entries(buildingLabel).map(([type, label]) => (
              <option key={type} value={type}>
                {label.name}
              </option>
            ))}
          </select>
          <input aria-label="Quantidade de prédios" type="number" min={1} max={maxPerAction} value={count}
            onChange={(e) => setCount(e.target.value)} />
          <button type="button" className="primary-button"
            disabled={busy || !Number.isInteger(amount) || amount < 1 || amount > maxPerAction}
            onClick={() => void afterProvince(() => build(api, worldId, province.id, buildType, amount))}>
            Construir com o tesouro
          </button>
        </div>
      ) : (
        <p className="muted small">
          Constroem aqui o governador, o chefe de Estado e o Ministro de Urbanismo de {province.countryName}.
        </p>
      )}
      <details>
        <summary>Doar ao tesouro</summary>
        <div className="gift-grid">
          {GIFT_FIELDS.map((field) => (
            <label key={field}>
              {field === "money" ? "Dinheiro" : resourceName[field.toUpperCase()]}
              <input inputMode="numeric" value={gift[field]}
                onChange={(e) => setGift({ ...gift, [field]: e.target.value })} />
            </label>
          ))}
        </div>
        <button type="button" className="primary-button" disabled={busy || Object.keys(giftBody).length === 0}
          onClick={() =>
            void afterProvince(() => donate(api, worldId, province.id, giftBody)).then(
              (done) => done && setGift({ money: "", couro: "", trm: "", petroleo: "", ouro: "" }),
            )
          }>
          Doar
        </button>
      </details>

      <h3>Fábricas ({factories.length})</h3>
      {factories.length === 0 ? (
        <p className="muted small">Nenhuma fábrica.</p>
      ) : (
        <ul className="rows" aria-label="Fábricas da província">
          {factories.map((f) => (
            <li key={f.id}>
              <span>
                {factoryLabel[f.type] ?? f.type} nv. {f.level} · {f.owner.name} · {wageLabel(f.wage)} · {f.workers}/
                {f.slots}
              </span>
              {!me.job && (
                <button type="button" className="link-button" disabled={busy || f.workers >= f.slots}
                  onClick={() => void afterPlayer(() => takeJob(api, worldId, f.id)).then(() => load())}>
                  Empregar-se
                </button>
              )}
            </li>
          ))}
        </ul>
      )}

      {!here && (
        <>
          <h3>Viagem</h3>
          {quote ? (
            <div>
              <p>
                {quote.hops} fronteira(s) · {money.format(quote.cost)} · {formatDuration(quote.seconds)}
              </p>
              <p className="muted small">{quote.route.map((place) => place.name).join(" → ")}</p>
              {(quote.visasNeeded ?? []).map((country) => (
                <p key={country.id} className="muted small">
                  {country.name} está de fronteiras fechadas: precisa de visto.{" "}
                  {visaAsked.includes(country.id) ? (
                    "Pedido enviado; o governo de lá decide."
                  ) : (
                    <button type="button" className="link-button" disabled={busy}
                      onClick={() => void run(() => requestVisa(api, worldId, country.id)).then(
                        (done) => done && setVisaAsked((asked) => [...asked, country.id]))}>
                      Pedir visto
                    </button>
                  )}
                </p>
              ))}
              <button type="button" className="primary-button"
                disabled={busy || !quote.affordable || !!me.travel || (quote.visasNeeded ?? []).length > 0}
                onClick={() => void afterPlayer(() => travel(api, worldId, province.id)).then((done) => done && setQuote(null))}>
                Viajar para {province.name}
              </button>
            </div>
          ) : (
            <button type="button" className="link-button" disabled={busy}
              onClick={() => void run(() => quoteTravel(api, worldId, province.id)).then(setQuote)}>
              Ver custo da viagem
            </button>
          )}
        </>
      )}

      <h3>Carreira acadêmica</h3>
      {me.skills.academic?.province.id === province.id ? (
        <p className="muted small">Sua carreira é aqui.</p>
      ) : (
        <button type="button" className="link-button" disabled={busy}
          onClick={() => void afterPlayer(() => setAcademic(api, worldId, province.id))}>
          Pedir carreira acadêmica aqui (Educação {province.buildings.find((b) => b.type === "ESCOLA")?.index ?? "0"})
        </button>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
