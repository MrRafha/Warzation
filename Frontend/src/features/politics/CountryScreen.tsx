import type { PlayerView } from "../world/types";
import type { PoliticsSection } from "./PoliticsTab";
import type { PoliticsView } from "./types";

type Props = {
  me: PlayerView;
  politics: PoliticsView;
  onSection: (section: PoliticsSection) => void;
};

/** País (esqueleto). */
export function CountryScreen(_props: Props) {
  return <p className="pol-muted">País</p>;
}
