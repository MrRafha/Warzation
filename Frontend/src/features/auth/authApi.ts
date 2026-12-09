import type { ApiClient } from "../../lib/apiClient";

/**
 * Conta com e-mail e senha (backend ainda por fazer; ver design/README.md,
 * "Endpoints que o frontend já usa"). Os dois devolvem o token da sessão,
 * o mesmo que o jogador de teste usa hoje em /api/v1/players/me.
 */
export type AuthResult = { token: string };

export function loginWithPassword(api: ApiClient, email: string, password: string): Promise<AuthResult> {
  return api.post<AuthResult>("/api/v1/auth/login", { email, password });
}

export function registerAccount(api: ApiClient, name: string, email: string, password: string): Promise<AuthResult> {
  // Só chega aqui com a caixa de aceite marcada (LoginScreen).
  return api.post<AuthResult>("/api/v1/auth/register", { name, email, password, acceptTerms: true });
}

export function requestPasswordReset(api: ApiClient, email: string): Promise<void> {
  return api.post<void>("/api/v1/auth/forgot-password", { email });
}
