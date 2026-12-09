import { useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import type { PassiveName, PlayerView, SkillName } from "../world/types";
import { ClassCard } from "./ClassCard";
import { chooseClass, setAcademic, setPassives, upgradeSkill } from "./economyApi";
import { money, passiveLabel, percentOf, skillLabel } from "./format";
import type { RulesView } from "./types";
import { ErrorLine, useCommand } from "./useCommand";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

/** Efeito total de uma habilidade num nível, com os números das regras do servidor. */
export function skillEffect(skill: SkillName, level: number, rules: RulesView): string {
  const s = rules.skills;
  const e = rules.economy;
  switch (skill) {
    case "QUARTEL":
      return `+${percentOf(s.quartelPowerBp * level)} de poder militar, +${s.quartelCapacityPerLevel * level} de capacidade`;
    case "TECNICAS_DE_GUERRA":
      return `+${percentOf(s.tecnicasDamageBp * level)} de dano`;
    case "CIENTISTA":
      return `+${percentOf(e.scientistProductionBp * level)} de produção, +${percentOf(e.scientistIncomeBp * level)} de renda, +${percentOf(e.scientistWarehouseBp * level)} de armazém`;
    case "SUPRIMENTO":
      return `+${percentOf(s.suprimentoXpBp * level)} de XP, −${percentOf(s.suprimentoUnitCostBp * level)} no custo de unidades`;
  }
}

function passiveEffect(passive: PassiveName, points: number, rules: RulesView): string {
  const s = rules.skills;
  switch (passive) {
    case "PROPAGANDA":
      return `−${s.propagandaMinutesPerPoint * points} min na recarga de artigo`;
    case "IMPOSTOS":
      return `−${percentOf(s.impostosBpPerPoint * points)} de imposto`;
    case "VOO_RAPIDO":
      return `−${percentOf(s.vooRapidoBpPerPoint * points)} no tempo de viagem`;
    case "ARMAZEM_GRANDE":
      return `+${percentOf(s.armazemGrandeBpPerPoint * points)} de armazém`;
  }
}

/** Habilidades (Docs/05, 4.5): nível, efeito, upgrade com contador, classe, passivas e carreira acadêmica. */
export function SkillsTab({ api, worldId, me, rules, onPlayer }: Props) {
  const now = useNow();
  const { busy, error, run } = useCommand();
  const upgrade = me.skills.upgrade;
  const remaining = upgrade ? secondsUntil(upgrade.endsAt, now) : null;

  async function apply(action: () => Promise<{ player: PlayerView }>) {
    const result = await run(action);
    if (result) {
      onPlayer(result.player);
    }
  }

  return (
    <section className="tab-panel prof" aria-labelledby="skills-title">
      <h2 id="skills-title" className="lbl prof-h">Habilidades</h2>
      {upgrade && (
        <p className="card prof-upgrading sm" role="status">
          {skillLabel[upgrade.skill]} subindo para o nível {upgrade.toLevel}
          {remaining != null && `: termina em ${formatDuration(remaining)}`}
        </p>
      )}
      <ul className="card prof-skills" aria-label="Habilidades">
        {me.skills.levels.map((level) => {
          const max = level.nextCost == null;
          let blocked: string | null = null;
          if (max) {
            blocked = "Nível máximo";
          } else if (upgrade) {
            blocked = "Uma habilidade por vez";
          } else if (me.money < (level.nextCost ?? 0)) {
            blocked = `Faltam ${money.format((level.nextCost ?? 0) - me.money)}`;
          }
          return (
            <li key={level.skill} aria-label={skillLabel[level.skill]}>
              <div className="prof-skill-text">
                <p>
                  {skillLabel[level.skill]} <span className="lbl brand">Nv {level.level}</span>
                </p>
                {rules && <p className="sm mut">Agora: {skillEffect(level.skill, level.level, rules)}</p>}
                {rules && !max && (
                  <p className="sm mut">No nível {level.level + 1}: {skillEffect(level.skill, level.level + 1, rules)}</p>
                )}
                {blocked && !upgrade && <p className="sm mut">{blocked}</p>}
              </div>
              {!max && (
                <button type="button" className="btn prof-up" disabled={busy || !!blocked}
                  onClick={() => void apply(() => upgradeSkill(api, worldId, level.skill))}>
                  Subir · {money.format(level.nextCost ?? 0)} · {formatDuration(level.nextSeconds ?? 0)}
                </button>
              )}
            </li>
          );
        })}
      </ul>
      <ClassCard me={me} rules={rules} busy={busy}
        onChoose={(value) => void apply(() => chooseClass(api, worldId, value))} />
      <PassivesForm me={me} rules={rules} busy={busy}
        onSave={(values) => void apply(() => setPassives(api, worldId, values))} />
      <div className="card prof-box" aria-label="Carreira acadêmica">
        <h3 className="lbl">Carreira acadêmica</h3>
        {me.skills.academic ? (
          <>
            <p>
              Em {me.skills.academic.province.name}: Educação {me.skills.academic.educationIndex}, −
              {percentOf(me.skills.academic.reductionBp)} no tempo das habilidades.
            </p>
            <button type="button" className="btn2" disabled={busy}
              onClick={() => void apply(() => setAcademic(api, worldId, null))}>
              Cancelar carreira
            </button>
          </>
        ) : (
          <p className="muted">Sem carreira. Escolha a província no Mapa: o índice de Educação dela reduz o tempo dos upgrades.</p>
        )}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}

const PASSIVES: PassiveName[] = ["PROPAGANDA", "IMPOSTOS", "VOO_RAPIDO", "ARMAZEM_GRANDE"];

/** Megafone, calculadora, avião e galpão, desenhados em traço. */
const PASSIVE_ICONS: Record<PassiveName, ReactNode> = {
  PROPAGANDA: (
    <>
      <path d="M3 10v4h3l7 4V6L6 10z" />
      <path d="M17 9a4 4 0 0 1 0 6M6 14l1 5h3l-1-4" />
    </>
  ),
  IMPOSTOS: (
    <>
      <rect x="5" y="2" width="14" height="20" rx="2" />
      <path d="M8 6h8v3H8zM8 13h1M11.5 13h1M15 13h1M8 17h1M11.5 17h1M15 17h1" />
    </>
  ),
  VOO_RAPIDO: <path d="M21 12l-7-2-4-7H8l2 7-5 1-2-2H2l1 3-1 3h1l2-2 5 1-2 7h2l4-7z" />,
  ARMAZEM_GRANDE: (
    <>
      <path d="M2 10l10-6 10 6v11H2z" />
      <path d="M6 21v-8h12v8M6 16h12" />
    </>
  ),
};

type PassivesProps = {
  me: PlayerView;
  rules: RulesView | null;
  busy: boolean;
  onSave: (values: Record<PassiveName, number>) => void;
};

function PassivesForm({ me, rules, busy, onSave }: PassivesProps) {
  const saved = me.skills.passives;
  const [values, setValues] = useState<Record<PassiveName, number>>(saved.values);
  useEffect(() => setValues(saved.values), [saved.values]);
  const used = PASSIVES.reduce((sum, passive) => sum + (values[passive] || 0), 0);
  const tooMany = used > saved.points;
  const outOfRange = PASSIVES.some((p) => values[p] < 0 || values[p] > saved.max[p] || !Number.isInteger(values[p]));

  return (
    <div className="card prof-box" aria-label="Passivas">
      <h3 className="lbl">
        Passivas · {used}/{saved.points} pontos
      </h3>
      <p className="sm mut">1 ponto por nível. Redistribuir é grátis.</p>
      <div className="passive-grid">
        {PASSIVES.map((passive) => {
          const value = values[passive] || 0;
          const max = saved.max[passive];
          const full = value >= max || used >= saved.points;
          return (
            <div key={passive} className={`passive-tile passive-${passive.toLowerCase()}`}>
              <svg className="passive-icon" viewBox="0 0 24 24" aria-hidden="true">
                {PASSIVE_ICONS[passive]}
              </svg>
              <button
                type="button"
                className="passive-add"
                disabled={busy || full}
                aria-label={`Pôr um ponto em ${passiveLabel[passive]}`}
                onClick={() => setValues({ ...values, [passive]: value + 1 })}
              >
                <span className="passive-name">{passiveLabel[passive]}</span>
                <span className="passive-level fig">
                  {value}/{max}
                </span>
                {rules && (
                  <span className="passive-effect sm">
                    {value > 0 ? `Agora: ${passiveEffect(passive, value, rules)}` : "Sem pontos"}
                    <br />
                    <span className="mut">Cada ponto: {passiveEffect(passive, 1, rules)}</span>
                  </span>
                )}
              </button>
              <button
                type="button"
                className="passive-minus"
                disabled={busy || value <= 0}
                aria-label={`Tirar um ponto de ${passiveLabel[passive]}`}
                onClick={() => setValues({ ...values, [passive]: value - 1 })}
              >
                −
              </button>
            </div>
          );
        })}
      </div>
      {tooMany && <p className="lobby-error">Você distribuiu mais pontos do que tem.</p>}
      <button type="button" className="btn" disabled={busy || tooMany || outOfRange}
        onClick={() => onSave(values)}>
        Salvar passivas
      </button>
    </div>
  );
}
