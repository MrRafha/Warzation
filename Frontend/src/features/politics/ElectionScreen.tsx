import type { ApiClient } from "../../lib/apiClient";
import type { PlayerView } from "../world/types";
import type { PoliticsRules, PoliticsView } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  onPolitics: (politics: PoliticsView) => void;
};

/** Eleição do país (esqueleto: a tela de verdade vem a seguir). */
export function ElectionScreen(_props: Props) {
  return <p className="pol-muted">Eleição</p>;
}
