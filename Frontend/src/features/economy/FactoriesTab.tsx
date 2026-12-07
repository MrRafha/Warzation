import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "../world/types";
import { buildFactory, deposit, myFactories, setWage, upgradeFactory, withdraw } from "./economyApi";
import { factoryLabel, money, wageLabel } from "./format";
import type { FactoryCommandResult, FactoryView, RulesView } from "./types";
import { ErrorLine, useCommand } from "./useCommand";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

const FACTORY_TYPES = ["DIAMANTE", "COURO", "TRM", "PETROLEO", "OURO"];

/** Minhas fábricas (Docs/05, 4.4): abrir, caixa, salário e nível. */
export function FactoriesTab({ api, worldId, me, rules, onPlayer }: Props) {
  const [factories, setFactories] = useState<FactoryView[] | null>(null);
  const { busy, error, run } = useCommand();

  const load = useCallback(async () => {
    const found = await run(() => myFactories(api, worldId));
    if (found) {
      setFactories(found);
    }
  }, [api, worldId, run]);

  useEffect(() => {
    void load();
  }, [load]);

  async function apply(action: () => Promise<FactoryCommandResult>) {
    const result = await run(action);
    if (result) {
      onPlayer(result.player);
      await load();
    }
  }

  return (
    <section className="tab-panel" aria-labelledby="factories-title">
      <h2 id="factories-title">Minhas fábricas</h2>
      {factories && factories.length === 0 && <p className="muted">Você ainda não tem fábricas.</p>}
      {factories?.map((factory) => (
        <FactoryCard key={factory.id} factory={factory} me={me} busy={busy} onAction={(action) => void apply(action)}
          api={api} worldId={worldId} />
      ))}
      <OpenFactory me={me} rules={rules} busy={busy}
        onOpen={(type, mode, value) => void apply(() => buildFactory(api, worldId, type, mode, value))} />
      <ErrorLine message={error} />
    </section>
  );
}

type CardProps = {
  api: ApiClient;
  worldId: string;
  factory: FactoryView;
  me: PlayerView;
  busy: boolean;
  onAction: (action: () => Promise<FactoryCommandResult>) => void;
};

function FactoryCard({ api, worldId, factory, me, busy, onAction }: CardProps) {
  const [amount, setAmount] = useState("");
  const [mode, setMode] = useState<string>(factory.wage.mode);
  const [value, setValue] = useState(String(factory.wage.value));
  const parsed = Number(amount);
  const validAmount = Number.isInteger(parsed) && parsed > 0;
  const title = `${factoryLabel[factory.type] ?? factory.type} em ${factory.province.name}`;

  return (
    <article className="card" aria-label={title}>
      <h3>
        {title} · nível {factory.level}
      </h3>
      <dl className="facts">
        <dt>Caixa</dt>
        <dd>{money.format(factory.cash)}</dd>
        <dt>Salário</dt>
        <dd>{wageLabel(factory.wage)}</dd>
        <dt>Trabalhadores</dt>
        <dd>
          {factory.workers}/{factory.slots}
        </dd>
      </dl>
      <div className="actions">
        <input aria-label="Valor do caixa" inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <button type="button" className="primary-button" disabled={busy || !validAmount || parsed > me.money}
          onClick={() => onAction(() => deposit(api, worldId, factory.id, parsed))}>
          Depositar
        </button>
        <button type="button" className="primary-button" disabled={busy || !validAmount || parsed > factory.cash}
          onClick={() => onAction(() => withdraw(api, worldId, factory.id, parsed))}>
          Sacar
        </button>
      </div>
      <div className="actions">
        <select aria-label="Tipo de salário" value={mode} onChange={(e) => setMode(e.target.value)}>
          <option value="FIXED">Fixo (R$ por turno)</option>
          <option value="PERCENT">Porcentagem da produção</option>
        </select>
        <input aria-label="Valor do salário" inputMode="numeric" value={value} onChange={(e) => setValue(e.target.value)} />
        <button type="button" className="primary-button" disabled={busy || value.trim() === ""}
          onClick={() => onAction(() => setWage(api, worldId, factory.id, mode, Number(value)))}>
          Mudar salário
        </button>
      </div>
      <button type="button" className="primary-button" disabled={busy || me.diamonds < factory.upgradeDiamonds}
        onClick={() => onAction(() => upgradeFactory(api, worldId, factory.id))}>
        Subir ao nível {factory.level + 1} ({factory.upgradeDiamonds} diamantes)
      </button>
    </article>
  );
}

type OpenProps = {
  me: PlayerView;
  rules: RulesView | null;
  busy: boolean;
  onOpen: (type: string, mode: string, value: number) => void;
};

function OpenFactory({ me, rules, busy, onOpen }: OpenProps) {
  const [type, setType] = useState("DIAMANTE");
  const [mode, setMode] = useState("PERCENT");
  const [value, setValue] = useState("50");
  const rule = rules?.economy.factories[type];
  const scientist = me.skills.levels.find((level) => level.skill === "CIENTISTA")?.level ?? 0;
  let blocked: string | null = null;
  if (!rule) {
    blocked = "Carregando as regras...";
  } else if (scientist < rule.scientistRequired) {
    blocked = `Exige Cientista ${rule.scientistRequired} (você tem ${scientist})`;
  } else if (me.money < rule.buildCost) {
    blocked = `Custa ${money.format(rule.buildCost)}`;
  } else if (me.travel) {
    blocked = "Em viagem";
  }

  return (
    <div className="card" aria-label="Abrir fábrica">
      <h3>Abrir fábrica em {me.location.name}</h3>
      <div className="actions">
        <select aria-label="Tipo de fábrica" value={type} onChange={(e) => setType(e.target.value)}>
          {FACTORY_TYPES.map((option) => (
            <option key={option} value={option}>
              {factoryLabel[option]}
            </option>
          ))}
        </select>
        <select aria-label="Tipo de salário inicial" value={mode} onChange={(e) => setMode(e.target.value)}>
          <option value="FIXED">Fixo</option>
          <option value="PERCENT">Porcentagem</option>
        </select>
        <input aria-label="Salário inicial" inputMode="numeric" value={value} onChange={(e) => setValue(e.target.value)} />
      </div>
      {rule && (
        <p className="muted small">
          Custo {money.format(rule.buildCost)}
          {rule.scientistRequired > 0 && ` · exige Cientista ${rule.scientistRequired}`}
        </p>
      )}
      <button type="button" className="primary-button" disabled={busy || !!blocked || value.trim() === ""}
        onClick={() => onOpen(type, mode, Number(value))}>
        Abrir fábrica
      </button>
      {blocked && rule && <p className="muted small">{blocked}</p>}
    </div>
  );
}
