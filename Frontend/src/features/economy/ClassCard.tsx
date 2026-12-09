import { useState } from "react";
import type { PlayerClassName, PlayerView } from "../world/types";
import { classLabel, number, percentOf } from "./format";
import type { RulesView } from "./types";

/** Bônus permanente da classe, com os números das regras do servidor (Docs/01, seção 5.6). */
export function classEffect(value: PlayerClassName, rules: RulesView): string {
  const c = rules.classes;
  switch (value) {
    case "MILITAR":
      return `+${percentOf(c.militaryDamageBp)} de dano em toda guerra`;
    case "BUROCRACIA":
      return `+${percentOf(c.bureaucracyDiamondBp)} no dinheiro da fábrica de diamante, +${percentOf(c.bureaucracyResourceBp)} na produção da de recurso`;
    case "ACADEMICO":
      return `−${percentOf(c.academicTimeBp)} no tempo das habilidades`;
    case "REBELDE":
      return `+${percentOf(c.rebelDamageBp)} de dano do lado rebelde em revolta e independência; assina a independência por ${number.format(c.rebelIndependenceDiamonds)} diamantes`;
  }
}

/** Bônus da primeira escolha; nas trocas ele não se repete. */
export function classStartBonus(value: PlayerClassName, rules: RulesView): string | null {
  const points = rules.classes.startSkillPoints;
  switch (value) {
    case "MILITAR":
      return `+${points} em Técnicas de Guerra`;
    case "BUROCRACIA":
      return `+${points} em Quartel`;
    case "ACADEMICO":
      return `+${points} em Cientista e nível ${rules.classes.academicStartLevel}`;
    case "REBELDE":
      return null;
  }
}

type Props = {
  me: PlayerView;
  rules: RulesView | null;
  busy: boolean;
  onChoose: (value: PlayerClassName) => void;
};

/** Classe do jogador: a atual, a trava de troca e a escolha (Docs/05, 4.5). */
export function ClassCard({ me, rules, busy, onChoose }: Props) {
  const info = me.skills.playerClass;
  const [picked, setPicked] = useState<PlayerClassName | null>(null);
  const first = info.current == null;
  const choice = picked && info.available.includes(picked) ? picked : null;

  return (
    <div className="card prof-box" aria-label="Classe">
      <h3 className="lbl">Classe{info.current && ` · ${classLabel[info.current]}`}</h3>
      {info.current && rules ? (
        <p>{classEffect(info.current, rules)}.</p>
      ) : (
        !info.current && <p className="muted">Sem classe. A primeira escolha dá um bônus inicial.</p>
      )}
      {info.lockedUntil && (
        <p className="muted small">Troca travada até {new Date(info.lockedUntil).toLocaleString("pt-BR")}.</p>
      )}
      {info.available.length > 0 && (
        <fieldset className="class-choice">
          <legend className="muted small">
            {first
              ? `Depois de escolher, a troca fica travada por ${rules?.classes.changeLockDays ?? 7} dias.`
              : "Trocar não repete o bônus inicial."}
          </legend>
          {info.available.map((value) => {
            const start = first && rules ? classStartBonus(value, rules) : null;
            return (
              <label key={value} className="passive-row">
                <input type="radio" name="player-class" value={value} checked={choice === value}
                  onChange={() => setPicked(value)} />
                <span>
                  {classLabel[value]}
                  {rules && <small className="muted"> · {classEffect(value, rules)}{start && `; ao escolher, ${start}`}</small>}
                </span>
              </label>
            );
          })}
          <button type="button" className="btn" disabled={busy || !choice}
            onClick={() => choice && onChoose(choice)}>
            {first ? "Escolher classe" : "Trocar de classe"}
          </button>
        </fieldset>
      )}
    </div>
  );
}
