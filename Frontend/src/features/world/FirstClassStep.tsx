import type { ApiClient } from "../../lib/apiClient";
import { ClassCard } from "../economy/ClassCard";
import { chooseClass } from "../economy/economyApi";
import type { RulesView } from "../economy/types";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

/**
 * Primeiro acesso (Docs/06, E3): como no Diplomacia, a classe é escolhida
 * logo ao entrar, antes do resto do jogo.
 */
export function FirstClassStep({ api, worldId, me, rules, onPlayer }: Props) {
  const { busy, error, run } = useCommand();
  const where = [me.location?.name, me.citizenship?.name].filter(Boolean).join(", ");

  const choose = async (value: Parameters<typeof chooseClass>[2]) => {
    const result = await run(() => chooseClass(api, worldId, value));
    if (result) {
      onPlayer(result.player);
    }
  };

  return (
    <section className="tab-panel" aria-labelledby="first-class-title">
      <h2 id="first-class-title">Bem-vindo</h2>
      {where && <p>Você começa em {where}.</p>}
      <p className="muted">Escolha sua classe para começar a jogar.</p>
      <ClassCard me={me} rules={rules} busy={busy} onChoose={(value) => void choose(value)} />
      <ErrorLine message={error} />
    </section>
  );
}
