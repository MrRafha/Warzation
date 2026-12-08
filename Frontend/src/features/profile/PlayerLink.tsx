import { createContext, useContext, type ReactNode } from "react";

/** Abre o perfil de um jogador; nulo fora da tela do mundo. */
export const ProfileOpener = createContext<((accountId: string) => void) | null>(null);

/** Nome de jogador que abre o perfil dele (página Oyuncu Profili: parlamento, guerra, artigos). */
export function PlayerLink({ accountId, children }: { accountId: string; children: ReactNode }) {
  const open = useContext(ProfileOpener);
  if (!open) {
    return <>{children}</>;
  }
  return (
    <button type="button" className="link-button player-link" onClick={() => open(accountId)}>
      {children}
    </button>
  );
}
