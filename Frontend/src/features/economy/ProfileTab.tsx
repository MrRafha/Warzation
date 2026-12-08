import type { PassiveName, PlayerView } from "../world/types";
import { BadgesCard } from "./Badges";
import { classLabel, money, number, passiveLabel, percentOf, skillLabel } from "./format";

/** Perfil (Docs/05, 4.17): dados do jogador no mundo. */
export function ProfileTab({ me }: { me: PlayerView }) {
  const joined = new Date(me.joinedAt).toLocaleDateString("pt-BR");
  return (
    <section className="tab-panel" aria-labelledby="profile-title">
      <h2 id="profile-title">{me.name}</h2>
      <dl className="facts card">
        <dt>Nível</dt>
        <dd>
          {me.level} ({number.format(me.xp)}/{number.format(me.xpToNextLevel)} XP)
        </dd>
        <dt>Classe</dt>
        <dd>{me.skills.playerClass.current ? classLabel[me.skills.playerClass.current] : "Nenhuma"}</dd>
        <dt>Cidadania</dt>
        <dd>{me.citizenship.name}</dd>
        <dt>No mundo desde</dt>
        <dd>{joined}</dd>
        <dt>Dinheiro</dt>
        <dd>{money.format(me.money)}</dd>
        <dt>Diamantes</dt>
        <dd>{number.format(me.diamonds)}</dd>
        <dt>Reputação</dt>
        <dd>{number.format(me.reputation)}</dd>
        <dt>Carreira acadêmica</dt>
        <dd>
          {me.skills.academic
            ? `${me.skills.academic.province.name} (−${percentOf(me.skills.academic.reductionBp)})`
            : "Nenhuma"}
        </dd>
      </dl>
      <BadgesCard honors={me.honors} />
      <h3>Habilidades</h3>
      <ul className="player-card" aria-label="Níveis das habilidades">
        {me.skills.levels.map((level) => (
          <li key={level.skill}>
            <span>{skillLabel[level.skill]}</span> {level.level}
          </li>
        ))}
      </ul>
      <h3>Passivas</h3>
      <ul className="player-card" aria-label="Passivas distribuídas">
        {(Object.keys(me.skills.passives.values) as PassiveName[]).map((passive) => (
          <li key={passive}>
            <span>{passiveLabel[passive]}</span> {me.skills.passives.values[passive]}
          </li>
        ))}
      </ul>
    </section>
  );
}
