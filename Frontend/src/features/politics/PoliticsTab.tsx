import { useCallback, useEffect, useState } from "react";
import { ErrorState } from "../states/States";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { RulesView } from "../economy/types";
import type { PlayerView } from "../world/types";
import { CountryScreen } from "./CountryScreen";
import { ElectionScreen } from "./ElectionScreen";
import { ParliamentScreen } from "./ParliamentScreen";
import { PartyScreen } from "./PartyScreen";
import { EmbargoSection } from "../diplomacy/EmbargoSection";
import { getPolitics } from "./politicsApi";
import { markExplored } from "../tasks/tasksApi";
import type { BillKind, PoliticsView } from "./types";
import "../../styles/politics.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
  /** Seção aberta primeiro (o menu lateral abre direto no parlamento, na eleição ou no partido). */
  initialSection?: PoliticsSection;
  /** Abre o parlamento já na proposta deste tipo (Declarar guerra, Docs/06, L5). */
  proposeKind?: BillKind;
};

const SECTIONS = [
  { id: "pais", label: "País" },
  { id: "parlamento", label: "Parlamento" },
  { id: "eleicao", label: "Eleição" },
  { id: "partido", label: "Partido" },
  { id: "diplomacia", label: "Diplomacia" },
] as const;

export type PoliticsSection = (typeof SECTIONS)[number]["id"];

/**
 * Aba Política (Docs/05): país, parlamento, eleição e partido do país de
 * cidadania do jogador. A política do país é lida uma vez aqui e repassada;
 * cada voto devolve a versão nova.
 */
export function PoliticsTab({ api, worldId, me, rules, onPlayer, initialSection = "pais", proposeKind }: Props) {
  const [section, setSection] = useState<PoliticsSection>(initialSection);
  const [politics, setPolitics] = useState<PoliticsView | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (section === "parlamento") {
      markExplored(api, worldId, "PARLAMENTO");
    } else if (section === "eleicao") {
      markExplored(api, worldId, "ELEICOES");
    }
  }, [api, worldId, section]);
  const countryId = me.citizenship.id;

  const reload = useCallback(async () => {
    try {
      setPolitics(await getPolitics(api, worldId, countryId));
      setError(null);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro ao carregar a política");
    }
  }, [api, worldId, countryId]);

  useEffect(() => {
    void reload();
  }, [reload, section]);

  const shared = { api, worldId, me, rules: rules?.politics ?? null };
  let content = null;
  if (section === "partido") {
    content = <PartyScreen {...shared} onPlayer={onPlayer} />;
  } else if (section === "diplomacia") {
    // Diplomacia (Docs/06, L4): embargos do país. Alianças e blocos não existem no Warzation.
    content = <EmbargoSection api={api} worldId={worldId} countryId={countryId} />;
  } else if (politics) {
    if (section === "pais") {
      content = (
        <CountryScreen api={api} worldId={worldId} me={me} politics={politics} onPolitics={setPolitics} onSection={setSection} rules={shared.rules} />
      );
    } else if (section === "parlamento") {
      content = (
        <ParliamentScreen
          {...shared}
          politics={politics}
          onPolitics={setPolitics}
          proposeKind={section === initialSection ? proposeKind : undefined}
        />
      );
    } else {
      content = <ElectionScreen {...shared} politics={politics} onPolitics={setPolitics} />;
    }
  } else if (!error) {
    content = <p className="pol-muted">Carregando a política do país...</p>;
  }

  return (
    <section className="pol" aria-label="Política">
      <div className="pol-subnav">
        <span className="pol-country">{politics?.countryName ?? me.citizenship.name}</span>
        <nav className="pol-tabs" aria-label="Seções da política">
          {SECTIONS.map((item) => (
            <button
              key={item.id}
              type="button"
              aria-current={section === item.id ? "page" : undefined}
              onClick={() => setSection(item.id)}
            >
              {item.label}
            </button>
          ))}
        </nav>
      </div>
      {error && <ErrorState message={error} onRetry={() => void reload()} />}
      {content}
    </section>
  );
}
