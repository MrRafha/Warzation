import type { PlayerView } from "../world/types";
import { Avatar } from "../profile/Avatar";
import { BadgesCard } from "./Badges";
import { classLabel, money, number, percentOf } from "./format";

/** Perfil (Docs/05, 4.17): dados do jogador no mundo. */
export function ProfileTab({ me, onCountry, onParty }: { me: PlayerView; onCountry?: () => void; onParty?: () => void }) {
  const joined = new Date(me.joinedAt).toLocaleDateString("pt-BR");
  const percent = me.xpToNextLevel > 0 ? Math.min(100, (me.xp / me.xpToNextLevel) * 100) : 0;
  return (
    <section className="tab-panel prof" aria-labelledby="profile-title">
      <section className="card prof-head">
        <div className="prof-id">
          <Avatar id={me.accountId} name={me.name} size="lg" />
          <div className="prof-id-text">
            <div className="prof-name">
              <h2 id="profile-title">{me.name}</h2>
              <span className="lbl brand">Nv {me.level}</span>
              <span className="fig sm mut">
                {number.format(me.xp)}/{number.format(me.xpToNextLevel)}
              </span>
            </div>
            <div className="prof-bar" aria-hidden="true">
              <div style={{ width: `${percent}%` }} />
            </div>
          </div>
        </div>
        <div className="prof-links sm">
          <span>
            <span className="mut">Classe</span>{" "}
            {me.skills.playerClass.current ? classLabel[me.skills.playerClass.current] : "Nenhuma"}
          </span>
          {onCountry ? (
            <button type="button" onClick={onCountry}>
              <span className="mut">Cidadania</span> {me.citizenship.name} ›
            </button>
          ) : (
            <span>
              <span className="mut">Cidadania</span> {me.citizenship.name}
            </span>
          )}
          {me.party && onParty && (
            <button type="button" onClick={onParty}>
              <span className="mut">Partido</span> Meu partido ›
            </button>
          )}
        </div>
      </section>

      <BadgesCard honors={me.honors} />

      <section className="prof-stats" aria-label="Estatísticas">
        <h3 className="lbl">Estatísticas</h3>
        <dl>
          <div className="card">
            <dd className="fig">{money.format(me.money)}</dd>
            <dt>dinheiro</dt>
          </div>
          <div className="card">
            <dd className="fig">{number.format(me.diamonds)}</dd>
            <dt>diamantes</dt>
          </div>
          <div className="card">
            <dd className="fig">{number.format(me.reputation)}</dd>
            <dt>reputação</dt>
          </div>
          <div className="card">
            <dd className="fig">{number.format(me.honors.warWins)}</dd>
            <dt>guerras vencidas</dt>
          </div>
        </dl>
        <p className="sm mut">
          No mundo desde {joined}
          {me.skills.academic &&
            ` · carreira acadêmica em ${me.skills.academic.province.name} (−${percentOf(me.skills.academic.reductionBp)})`}
        </p>
      </section>
    </section>
  );
}
