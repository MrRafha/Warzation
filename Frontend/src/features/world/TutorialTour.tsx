import { useEffect, useRef } from "react";
import type { TabId } from "./frame/Frame";
import "../../styles/tutorial.css";

/** Passos 2 a 6 do tutorial (design/telas/escuro/TutorialTour): um por tela principal. */
export const TOUR: { tab: TabId; title: string; text: string }[] = [
  {
    tab: "inicio",
    title: "Início",
    text: "Seu resumo: nível, dinheiro, emprego, a situação do mundo e as notícias. O chat do país fica aqui também.",
  },
  {
    tab: "guerras",
    title: "Guerras",
    text: "Aqui ficam as guerras do seu país. Cada ataque custa vida, e o lado com mais dano no fim leva a província.",
  },
  {
    tab: "mapa",
    title: "Mapa",
    text: "O Nordeste dividido em províncias. Toque numa para ver o dono, as conexões e viajar até lá.",
  },
  {
    tab: "negocios",
    title: "Negócios",
    text: "Trabalhe numa fábrica para ganhar dinheiro e XP, abra a sua e venda recursos no mercado.",
  },
  {
    tab: "imprensa",
    title: "Imprensa",
    text: "Artigos de jornais, partidos e jogadores. Escreva o seu: o mais votado do dia ganha diamantes.",
  },
];

const TABS_ORDER: TabId[] = ["inicio", "guerras", "mapa", "negocios", "imprensa", "perfil"];

const KEY = (accountId: string) => `warzation.tour.${accountId}`;

export function tourDone(accountId: string): boolean {
  try {
    return localStorage.getItem(KEY(accountId)) === "1";
  } catch {
    return true;
  }
}

export function markTourDone(accountId: string): void {
  try {
    localStorage.setItem(KEY(accountId), "1");
  } catch {
    // sem armazenamento: o tour pode reaparecer
  }
}

/** Cartão do tour em cima da tela atual; troca de aba a cada passo. */
export function TutorialTour({
  step,
  onStep,
  onTab,
  onClose,
}: {
  step: number;
  onStep: (step: number) => void;
  onTab: (tab: TabId) => void;
  onClose: () => void;
}) {
  const current = TOUR[step];
  const onTabRef = useRef(onTab);
  onTabRef.current = onTab;
  useEffect(() => {
    onTabRef.current(current.tab);
  }, [current.tab]);
  const last = step === TOUR.length - 1;
  return (
    <section className="tut-tour" style={{ ["--tut-row" as string]: TABS_ORDER.indexOf(current.tab) }} role="dialog" aria-label={`Tutorial, passo ${step + 2}: ${current.title}`}>
      <div className="tut-steps" aria-hidden="true">
        {Array.from({ length: 6 }, (_, i) => (
          <span key={i} className={i <= step + 1 ? "on" : ""} />
        ))}
      </div>
      <p className="lbl">
        Passo {step + 2} de 6 · {current.title}
      </p>
      <p>{current.text}</p>
      <div className="tut-actions">
        <button type="button" className="tut-skip sm" onClick={onClose}>
          Pular tour
        </button>
        {step > 0 && (
          <button type="button" className="btn2" onClick={() => onStep(step - 1)}>
            Voltar
          </button>
        )}
        <button type="button" className="btn" onClick={() => (last ? onClose() : onStep(step + 1))}>
          {last ? "Começar a jogar" : `Próximo: ${TOUR[step + 1].title}`}
        </button>
      </div>
    </section>
  );
}
