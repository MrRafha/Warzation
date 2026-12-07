import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "../world/types";
import type { PoliticsRules } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  /** Nulo enquanto GET /rules não respondeu. */
  rules: PoliticsRules | null;
  onPlayer: (player: PlayerView) => void;
};

/** Partido do jogador (esqueleto: a tela de verdade vem a seguir). */
export function PartyScreen(_props: Props) {
  return <p className="pol-muted">Partido</p>;
}
