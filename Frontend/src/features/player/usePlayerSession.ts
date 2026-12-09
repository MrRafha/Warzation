import { useCallback, useEffect, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { clearStoredToken, readStoredToken, storeToken } from "../../lib/playerSession";

export type Player = { id: string; name: string };

export type PlayerSession =
  | { status: "checking" }
  | { status: "anonymous"; error?: string }
  | { status: "authenticated"; player: Player; token: string };

/** Conta logada neste navegador, confirmada pelo servidor em /api/v1/players/me. */
export function usePlayerSession(api: ApiClient) {
  const [session, setSession] = useState<PlayerSession>(() =>
    readStoredToken() ? { status: "checking" } : { status: "anonymous" },
  );

  const verify = useCallback(
    async (token: string) => {
      setSession({ status: "checking" });
      try {
        const player = await api.get<Player>("/api/v1/players/me", { token });
        storeToken(token);
        setSession({ status: "authenticated", player, token });
      } catch (error) {
        const rejected = error instanceof ApiError && error.status === 401;
        // Só um 401 apaga o token salvo; Backend fora do ar não deve deslogar a aba.
        if (rejected) {
          clearStoredToken();
        }
        setSession({
          status: "anonymous",
          error: rejected ? "Sua sessão expirou. Entre de novo." : "Não foi possível confirmar a conta agora.",
        });
      }
    },
    [api],
  );

  useEffect(() => {
    const stored = readStoredToken();
    if (stored) {
      void verify(stored);
    }
  }, [verify]);

  const login = useCallback((token: string) => verify(token.trim()), [verify]);

  /** Encerra a sessão no servidor (se der) e esquece o token neste navegador. */
  const logout = useCallback(() => {
    const token = readStoredToken();
    clearStoredToken();
    setSession({ status: "anonymous" });
    if (token) {
      api.post<void>("/api/v1/auth/logout", undefined, { token }).catch(() => undefined);
    }
  }, [api]);

  return { session, login, logout };
}
