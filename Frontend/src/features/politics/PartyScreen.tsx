import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "../world/types";
import { NoParty } from "./party/NoParty";
import { PartyHome } from "./party/PartyHome";
import type { PoliticsRules } from "./types";
import "../../styles/politics-party.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  /** Nulo enquanto GET /rules não respondeu. */
  rules: PoliticsRules | null;
  onPlayer: (player: PlayerView) => void;
};

/**
 * Partido do jogador (Docs/05): sem partido, os partidos do país e o
 * formulário para fundar; com partido, o resumo, o caixa e as abas
 * Membros, Caixa, Prédios e Sede.
 */
export function PartyScreen({ api, worldId, me, rules, onPlayer }: Props) {
  if (!me.party) {
    return <NoParty api={api} worldId={worldId} me={me} rules={rules} onPlayer={onPlayer} />;
  }
  return (
    <PartyHome
      key={me.party.id}
      api={api}
      worldId={worldId}
      me={me}
      rules={rules}
      partyId={me.party.id}
      role={me.party.role}
      onPlayer={onPlayer}
    />
  );
}
