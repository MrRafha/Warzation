import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { MAX_ICON_FILE, photoProblem, shrinkPhoto } from "../../lib/photos";
import type { PlayerView } from "../world/types";
import {
  buildFactory,
  deposit,
  myFactories,
  renameFactory,
  setWage,
  upgradeFactory,
  uploadFactoryIcon,
  withdraw,
} from "./economyApi";
import { FactoryIcon } from "./FactoryIcon";
import { factoryLabel, money, number, wageLabel } from "./format";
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
/** Lado do ícone guardado, em pixels. */
const ICON_SIDE = 128;

/** Lê o arquivo escolhido e devolve o ícone reduzido, ou o problema. */
async function readIcon(file: File | undefined): Promise<{ icon?: string; problem?: string }> {
  if (!file) return {};
  const problem = photoProblem(file, MAX_ICON_FILE);
  if (problem) return { problem };
  try {
    return { icon: await shrinkPhoto(file, ICON_SIDE) };
  } catch (caught) {
    return { problem: caught instanceof Error ? caught.message : "Não deu para abrir essa imagem." };
  }
}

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
    <section className="tab-panel biz" aria-labelledby="factories-title">
      <h2 id="factories-title" className="screen-title">
        Minhas fábricas
      </h2>
      {factories && factories.length === 0 && <p className="card biz-empty mut">Você ainda não tem fábricas.</p>}
      {factories?.map((factory) => (
        <FactoryCard key={factory.id} factory={factory} me={me} busy={busy} onAction={(action) => void apply(action)}
          api={api} worldId={worldId} />
      ))}
      <OpenFactory me={me} rules={rules} busy={busy}
        onOpen={(type, mode, value, name, icon) =>
          void apply(async () => {
            const built = await buildFactory(api, worldId, type, mode, value, name);
            // O ícone vai depois de a fábrica existir; se falhar, ela fica com o do recurso.
            return icon && built.factory
              ? uploadFactoryIcon(api, worldId, built.factory.id, icon).catch(() => built)
              : built;
          })
        } />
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
  const [name, setName] = useState("");
  const [iconProblem, setIconProblem] = useState<string | null>(null);
  const xpReady = factory.xp >= factory.upgradeXp;
  const xpPercent = factory.upgradeXp > 0 ? Math.min(100, (factory.xp / factory.upgradeXp) * 100) : 100;
  const cleanName = name.trim().replace(/\s+/g, " ");

  async function pickIcon(file: File | undefined) {
    const { icon, problem } = await readIcon(file);
    setIconProblem(problem ?? null);
    if (icon) {
      onAction(() => uploadFactoryIcon(api, worldId, factory.id, icon));
    }
  }

  return (
    <article className="card biz-factory" aria-label={factory.name}>
      <div className="biz-job-row">
        <FactoryIcon type={factory.type} custom={factory} />
        <div className="biz-job-info">
          <p>
            {factory.name} · Nv {factory.level}
          </p>
          <p className="sm mut">
            {factoryLabel[factory.type] ?? factory.type} · {factory.province.name}
          </p>
        </div>
      </div>
      <div className="biz-xp sm" role="group" aria-label="Experiência da fábrica">
        <span>
          Experiência <span className="fig">{number.format(factory.xp)}</span>
          <span className="mut"> / {number.format(factory.upgradeXp)} para o Nv {factory.level + 1}</span>
        </span>
        <span className="biz-xp-bar" aria-hidden="true">
          <span style={{ width: `${xpPercent}%` }} />
        </span>
        <span className="mut">A fábrica ganha metade do XP de cada turno trabalhado nela.</span>
      </div>
      <dl className="biz-facts sm">
        <div>
          <dt className="mut">Caixa</dt>
          <dd className="fig">{money.format(factory.cash)}</dd>
        </div>
        <div>
          <dt className="mut">Pagamento</dt>
          <dd className="fig">{wageLabel(factory.wage)}</dd>
        </div>
        <div>
          <dt className="mut">Funcionários</dt>
          <dd className="fig">
            {factory.workers}/{factory.slots}
          </dd>
        </div>
      </dl>
      <div className="biz-inline">
        <input aria-label="Valor do caixa" inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <button type="button" className="btn2" disabled={busy || !validAmount || parsed > me.money}
          onClick={() => onAction(() => deposit(api, worldId, factory.id, parsed))}>
          Depositar
        </button>
        <button type="button" className="btn2" disabled={busy || !validAmount || parsed > factory.cash}
          onClick={() => onAction(() => withdraw(api, worldId, factory.id, parsed))}>
          Sacar
        </button>
      </div>
      <div className="biz-inline">
        <select aria-label="Tipo de salário" value={mode} onChange={(e) => setMode(e.target.value)}>
          <option value="FIXED">Fixo (R$ por turno)</option>
          <option value="PERCENT">Porcentagem da produção</option>
        </select>
        <input aria-label="Valor do salário" inputMode="numeric" value={value} onChange={(e) => setValue(e.target.value)} />
        <button type="button" className="btn2" disabled={busy || value.trim() === ""}
          onClick={() => onAction(() => setWage(api, worldId, factory.id, mode, Number(value)))}>
          Mudar salário
        </button>
      </div>
      <div className="biz-inline">
        <input aria-label="Novo nome da fábrica" value={name} maxLength={40} placeholder={factory.name}
          onChange={(e) => setName(e.target.value)} />
        <button type="button" className="btn2"
          disabled={busy || cleanName.length < 3 || cleanName === factory.name}
          onClick={() => onAction(async () => {
            const result = await renameFactory(api, worldId, factory.id, cleanName);
            setName("");
            return result;
          })}>
          Renomear
        </button>
        <label className="btn2 biz-file">
          Trocar ícone
          <input type="file" accept="image/png,image/jpeg,image/webp"
            onChange={(e) => void pickIcon(e.target.files?.[0])} />
        </label>
      </div>
      {iconProblem && <p className="sm notice">{iconProblem}</p>}
      <button type="button" className="btn"
        disabled={busy || !xpReady || me.diamonds < factory.upgradeDiamonds}
        onClick={() => onAction(() => upgradeFactory(api, worldId, factory.id))}>
        Melhorar para Nv {factory.level + 1} · {factory.upgradeDiamonds} diamantes
      </button>
      {!xpReady && (
        <p className="sm mut">
          Faltam {number.format(factory.upgradeXp - factory.xp)} de experiência para melhorar.
        </p>
      )}
    </article>
  );
}

type OpenProps = {
  me: PlayerView;
  rules: RulesView | null;
  busy: boolean;
  onOpen: (type: string, mode: string, value: number, name: string, icon: string | null) => void;
};

function OpenFactory({ me, rules, busy, onOpen }: OpenProps) {
  const [type, setType] = useState("DIAMANTE");
  const [mode, setMode] = useState("PERCENT");
  const [value, setValue] = useState("50");
  const [name, setName] = useState("");
  const [icon, setIcon] = useState<string | null>(null);
  const [iconProblem, setIconProblem] = useState<string | null>(null);
  const cleanName = name.trim().replace(/\s+/g, " ");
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
  } else if (cleanName.length < 3) {
    blocked = "Dê um nome à fábrica (de 3 a 40 letras)";
  }

  async function pickIcon(file: File | undefined) {
    const read = await readIcon(file);
    setIconProblem(read.problem ?? null);
    setIcon(read.icon ?? null);
  }

  return (
    <section className="card biz-box" aria-label="Abrir fábrica">
      <h3 className="lbl">Abrir fábrica em {me.location.name}</h3>
      <div className="biz-inline">
        <input aria-label="Nome da fábrica" value={name} maxLength={40} placeholder="Nome da fábrica"
          onChange={(e) => setName(e.target.value)} />
        <label className="btn2 biz-file">
          {icon ? "Ícone escolhido" : "Ícone (opcional)"}
          <input type="file" accept="image/png,image/jpeg,image/webp"
            onChange={(e) => void pickIcon(e.target.files?.[0])} />
        </label>
        {icon && <img className="biz-icon biz-icon-img" src={icon} alt="Prévia do ícone" width={40} height={40} />}
      </div>
      {iconProblem && <p className="sm notice">{iconProblem}</p>}
      <p className="sm mut">Ícone: JPG, PNG ou WEBP até 2 MB. Sem ícone, aparece o desenho do recurso.</p>
      <div className="biz-inline">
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
        <p className="sm mut">
          Custo {money.format(rule.buildCost)}
          {rule.scientistRequired > 0 && ` · exige Cientista ${rule.scientistRequired}`}
        </p>
      )}
      <button type="button" className="btn" disabled={busy || !!blocked || value.trim() === ""}
        onClick={() => onOpen(type, mode, Number(value), cleanName, icon)}>
        Abrir fábrica
      </button>
      {blocked && rule && <p className="sm mut">{blocked}</p>}
    </section>
  );
}
