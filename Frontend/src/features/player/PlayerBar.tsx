import type { PlayerSession } from "./usePlayerSession";

type Props = {
  session: PlayerSession;
  onLogout: () => void;
};

/** Conta logada no cabeçalho do lobby, com Sair. A entrada fica na tela de login. */
export function PlayerBar({ session, onLogout }: Props) {
  if (session.status !== "authenticated") {
    return null;
  }
  return (
    <p className="player-bar">
      Jogando como <strong>{session.player.name}</strong>{" "}
      <button type="button" className="link-button" onClick={onLogout}>
        Sair da conta
      </button>
    </p>
  );
}
