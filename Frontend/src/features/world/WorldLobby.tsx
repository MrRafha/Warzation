import { useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { enterGame } from "./worldApi";

type Props = {
  api: ApiClient;
  /** Conta da aba; sem ela, só pede para entrar como jogador. */
  accountId: string | null;
  /** Mundo ativo da conta, se houver. */
  activeWorldId: string | null;
  /** Abre o mundo (depois de entrar ou pelo botão). */
  onOpen: (worldId: string) => void;
};

/**
 * Entrada no jogo (Docs/06, E1 e E2): como no Diplomacia, não há lista de
 * mundos nem escolha de país. O servidor põe o jogador no mundo aberto, na
 * região de menos jogadores; quem já tem personagem volta para ele.
 */
export function WorldLobby({ api, accountId, activeWorldId, onOpen }: Props) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function enter() {
    setBusy(true);
    try {
      const result = await enterGame(api);
      setError(null);
      onOpen(result.world.id);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro inesperado");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="world-lobby" aria-labelledby="lobby-title">
      <h2 id="lobby-title">Jogar</h2>
      {!accountId ? (
        <p className="muted">Entre como jogador de teste para jogar.</p>
      ) : activeWorldId ? (
        <button type="button" className="primary-button" onClick={() => onOpen(activeWorldId)}>
          Voltar ao jogo
        </button>
      ) : (
        <>
          <p className="muted">O jogo escolhe a sua região inicial: a de menos jogadores.</p>
          <button type="button" className="primary-button" disabled={busy} onClick={() => void enter()}>
            Entrar no jogo
          </button>
        </>
      )}
      {error && (
        <p className="lobby-error" role="alert">
          {error}
        </p>
      )}
    </section>
  );
}
