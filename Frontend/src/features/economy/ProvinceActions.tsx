import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { build, donate, factoriesIn, getProvince, quoteTravel, setAcademic, takeJob, travel } from "./economyApi";
import {
  buildingLabel,
  factoryLabel,
  isFull,
  money,
  number,
  ownerLabel,
  resourceName,
  slotsLabel,
  wageLabel,
} from "./format";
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

type BuildingRules = RulesView["buildings"];

/** Índice "0" a "10" ou "10+" (topo do ranking). */
function indexPoints(index: string): { points: number; top: boolean } {
  return index.endsWith("+") ? { points: 10, top: true } : { points: Number(index) || 0, top: false };
}

function pct(bp: number): string {
  return `${number.format(bp / 100)}%`;
}

/** Redução do tempo das habilidades pela Educação da província (carreira acadêmica). */
export function educationReductionBp(index: string, rules: BuildingRules | undefined): number {
  const { points, top } = indexPoints(index);
  if (!rules) {
    return 0;
  }
  return top ? rules.educationTopBp : points * rules.educationBpPerPoint;
}

/** O que o índice do prédio faz hoje, em linguagem do jogador. */
function indexEffect(type: string, index: string, rules: BuildingRules | undefined): string {
  if (!rules) {
    return "";
  }
  const { points, top } = indexPoints(index);
  switch (type) {
    case "ESCOLA":
      return `−${pct(educationReductionBp(index, rules))} no tempo das habilidades de quem faz carreira acadêmica aqui`;
    case "BASE_MILITAR":
      return `+${pct(top ? rules.militaryTopBp : points * rules.militaryBpPerPoint)} de dano para quem luta daqui`;
    case "ESTRADA":
      return `+${pct(top ? rules.developmentDiamondTopBp : points * rules.developmentDiamondBpPerPoint)} na renda das fábricas de diamante e +${pct(top ? rules.developmentResourceTopBp : points * rules.developmentResourceBpPerPoint)} nas de recurso`;
    case "HOSPITAL":
      return `${top ? rules.healthRegenTop : (rules.healthRegenByIndex[points] ?? 0)} HP a cada 6 minutos para quem está aqui`;
    default:
      return "";
  }
}

/** Província no mapa (Docs/05, 4.7): bônus, índices e prédios, tesouro, fábricas, viagem e carreira acadêmica. */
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
  const bonuses = Object.entries(province.factoryBonus);
  const bestBonus = Math.max(0, ...bonuses.map(([, percent]) => percent));
  // Produção própria por dia: tantas unidades por ponto de bônus, sem o diamante.
  const income = rules?.provinceIncome;
  const produced = income
    ? bonuses
        .filter(([type, percent]) => type !== "DIAMANTE" && percent > 0)
        .map(([type, percent]) => [type, percent * income.unitsPerBonusPercent] as const)
    : [];
  const education = province.buildings.find((b) => b.type === "ESCOLA")?.index ?? "0";
  const educationBp = educationReductionBp(education, rules?.buildings);
  const academicHere = me.skills.academic?.province.id === province.id;

  return (
    <section className="province-actions" aria-label={`Ações em ${province.name}`}>
      {!here && (
        <section className="prov-card prov-travel" aria-label="Viagem">
          {quote ? (
            <div className="prov-confirm" role="group" aria-label="Confirmar viagem">
              <p className="lbl">Confirmar viagem</p>
              <p className="prov-confirm-title">
                {quote.from.name} → {quote.to.name}
              </p>
              <dl className="prov-confirm-facts">
                <div>
                  <dt>Custo</dt>
                  <dd className="fig">{money.format(quote.cost)}</dd>
                </div>
                <div>
                  <dt>Tempo</dt>
                  <dd className="fig">{formatDuration(quote.seconds)}</dd>
                </div>
                <div>
                  <dt>Fronteiras</dt>
                  <dd className="fig">{quote.hops}</dd>
                </div>
              </dl>
              <p className="sm mut">Rota: {quote.route.map((place) => place.name).join(" → ")}</p>
              {!quote.affordable && <p className="sm notice">Você não tem dinheiro para essa viagem.</p>}
              {me.travel && <p className="sm notice">Você já está viajando.</p>}
              {(quote.visasNeeded ?? []).map((country) => (
                <p key={country.id} className="sm notice">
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
              <div className="prov-row-buttons">
                <button type="button" className="btn"
                  disabled={busy || !quote.affordable || !!me.travel || (quote.visasNeeded ?? []).length > 0}
                  onClick={() => void afterPlayer(() => travel(api, worldId, province.id)).then((done) => done && setQuote(null))}>
                  Confirmar viagem
                </button>
                <button type="button" className="btn2" disabled={busy} onClick={() => setQuote(null)}>
                  Cancelar
                </button>
              </div>
            </div>
          ) : (
            <button type="button" className="btn prov-wide" disabled={busy}
              onClick={() => void run(() => quoteTravel(api, worldId, province.id)).then(setQuote)}>
              Viajar para {province.name}
            </button>
          )}
        </section>
      )}

      <section className="prov-card" aria-labelledby="prov-bonus">
        <h3 id="prov-bonus">Bônus da região</h3>
        <p className="sm mut">Quanto a mais uma fábrica de cada tipo rende aqui.</p>
        <ul className="prov-bars" aria-label="Bônus da região">
          {bonuses.map(([type, percent]) => (
            <li key={type} className={percent === bestBonus ? "best" : undefined}>
              <span>{factoryLabel[type] ?? type}</span>
              <span className="prov-bar" aria-hidden="true">
                <span style={{ width: `${Math.min(100, (percent / 20) * 100)}%` }} />
              </span>
              <span className="fig">+{percent}%</span>
            </li>
          ))}
        </ul>
      </section>

      <section className="prov-card" aria-labelledby="prov-factories">
        <h3 id="prov-factories">Fábricas ({factories.length})</h3>
        {factories.length === 0 ? (
          <p className="sm mut">Nenhuma fábrica.</p>
        ) : (
          <ul className="prov-list" aria-label="Fábricas da província">
            {factories.map((f) => (
              <li key={f.id}>
                <div>
                  <p>
                    {f.name} <span className="mut">· {factoryLabel[f.type] ?? f.type} Nv {f.level}</span>
                    {f.state && <span className="lbl brand"> Estado</span>}
                  </p>
                  <p className="sm mut">
                    {ownerLabel(f)} · {wageLabel(f.wage)} · {slotsLabel(f)}
                  </p>
                </div>
                {!me.job && (
                  <button type="button" className="btn2" disabled={busy || isFull(f)}
                    onClick={() => void afterPlayer(() => takeJob(api, worldId, f.id)).then(() => load())}>
                    Empregar-se
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="prov-card" aria-labelledby="prov-buildings">
        <h3 id="prov-buildings">Índices e prédios</h3>
        <p className="sm mut">Cada prédio sobe um índice de 0 a 10 pelo ranking entre as províncias.</p>
        <ul className="prov-buildings" aria-label="Índices e prédios">
          {province.buildings.map((b) => (
            <li key={b.type} aria-label={buildingLabel[b.type]?.name ?? b.type}>
              <div className="prov-building-head">
                <span>{buildingLabel[b.type]?.name ?? b.type}</span>
                <span className="sm mut">{b.count} construídos</span>
              </div>
              <p className="prov-index">
                {buildingLabel[b.type]?.index} <strong className="fig">{b.index}</strong>
              </p>
              <p className="sm">{indexEffect(b.type, b.index, rules?.buildings)}</p>
              <p className="sm mut">
                Próximo: {money.format(b.nextMoney)},{" "}
                {Object.entries(b.nextResources)
                  .map(([resource, units]) => `${number.format(units)} ${resourceName[resource] ?? resource}`)
                  .join(", ")}
              </p>
            </li>
          ))}
        </ul>
      </section>

      <section className="prov-card" aria-labelledby="prov-treasury">
        <h3 id="prov-treasury">Tesouro da província</h3>
        <ul className="prov-chips" aria-label="Tesouro">
          <li>
            <span className="fig">{money.format(t.money)}</span>
          </li>
          <li>
            <span className="fig">{number.format(t.couro)}</span> couro
          </li>
          <li>
            <span className="fig">{number.format(t.trm)}</span> TRM
          </li>
          <li>
            <span className="fig">{number.format(t.petroleo)}</span> petróleo
          </li>
          <li>
            <span className="fig">{number.format(t.ouro)}</span> ouro
          </li>
        </ul>
        {income && (
          <p className="sm mut" aria-label="Renda própria da província">
            Produz por dia:{" "}
            {produced.length > 0
              ? produced.map(([type, units]) => `${number.format(units)} de ${resourceName[type] ?? type}`).join(", ")
              : "nada (sem bônus de recurso)"}
            . Ganha também {income.marketPercent}% das vendas no mercado de quem está aqui.
          </p>
        )}
        {citizen ? (
          <div className="prov-row-buttons" title="Só com cargo: governador, chefe de Estado ou Ministro de Urbanismo">
            <select className="prov-input" aria-label="Prédio" value={buildType} onChange={(e) => setBuildType(e.target.value)}>
              {Object.entries(buildingLabel).map(([type, label]) => (
                <option key={type} value={type}>
                  {label.name}
                </option>
              ))}
            </select>
            <input className="prov-input prov-qty" aria-label="Quantidade de prédios" type="number" min={1}
              max={maxPerAction} value={count} onChange={(e) => setCount(e.target.value)} />
            <button type="button" className="btn2"
              disabled={busy || !Number.isInteger(amount) || amount < 1 || amount > maxPerAction}
              onClick={() => void afterProvince(() => build(api, worldId, province.id, buildType, amount))}>
              Construir com o tesouro
            </button>
          </div>
        ) : (
          <p className="sm mut">
            Constroem aqui o governador, o chefe de Estado e o Ministro de Urbanismo de {province.countryName}.
          </p>
        )}
        <details className="prov-gift">
          <summary>Doar ao tesouro</summary>
          <div className="gift-grid">
            {GIFT_FIELDS.map((field) => (
              <label key={field}>
                {field === "money" ? "Dinheiro" : resourceName[field.toUpperCase()]}
                <input className="prov-input" inputMode="numeric" value={gift[field]}
                  onChange={(e) => setGift({ ...gift, [field]: e.target.value })} />
              </label>
            ))}
          </div>
          <button type="button" className="btn2" disabled={busy || Object.keys(giftBody).length === 0}
            onClick={() =>
              void afterProvince(() => donate(api, worldId, province.id, giftBody)).then(
                (done) => done && setGift({ money: "", couro: "", trm: "", petroleo: "", ouro: "" }),
              )
            }>
            Doar
          </button>
        </details>
      </section>

      <section className="prov-card" aria-labelledby="prov-academic">
        <h3 id="prov-academic">Carreira acadêmica</h3>
        <div className="prov-academic">
          <p className="prov-index">
            Educação <strong className="fig">{education}</strong>
          </p>
          <p className="prov-academic-bonus">
            <strong className="fig">−{pct(educationBp)}</strong> no tempo das habilidades
          </p>
        </div>
        <p className="sm mut">
          Com a carreira aqui, suas habilidades sobem mais rápido pela Educação desta província, esteja você onde
          estiver. O Ministro da Educação ou o chefe de Estado de {province.countryName} aprova o pedido.
          {me.skills.playerClass.current === "ACADEMICO" && rules &&
            ` Sua classe Acadêmico soma mais −${pct(rules.classes.academicTimeBp)}.`}
        </p>
        {academicHere ? (
          <p className="sm prov-here">Sua carreira é aqui.</p>
        ) : (
          <button type="button" className="btn2" disabled={busy}
            onClick={() => void afterPlayer(() => setAcademic(api, worldId, province.id))}>
            Pedir carreira acadêmica aqui
          </button>
        )}
        {me.skills.academic && !academicHere && (
          <p className="sm mut">
            Hoje sua carreira é em {me.skills.academic.province.name} (−{pct(me.skills.academic.reductionBp)}). Um
            pedido novo troca a anterior quando for aprovado.
          </p>
        )}
      </section>
      <ErrorLine message={error} />
    </section>
  );
}
