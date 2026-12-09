/**
 * Token da sessão (login por e-mail e senha) guardado em localStorage: vale em
 * todas as abas e depois de fechar o navegador, até sair da conta ou expirar
 * no servidor (30 dias sem uso). O armazenamento pode falhar (modo privado,
 * iframe), então toda leitura e escrita é protegida.
 */
const KEY = "warzation.playerToken";

export function readStoredToken(): string | null {
  try {
    const stored = localStorage.getItem(KEY);
    if (stored) {
      return stored;
    }
    // Versões antigas guardavam por aba; traz para o localStorage.
    const legacy = sessionStorage.getItem(KEY);
    if (legacy) {
      localStorage.setItem(KEY, legacy);
      sessionStorage.removeItem(KEY);
    }
    return legacy;
  } catch {
    return null;
  }
}

export function storeToken(token: string): void {
  try {
    localStorage.setItem(KEY, token);
  } catch {
    // sem persistência: o jogador precisará entrar de novo ao recarregar
  }
}

export function clearStoredToken(): void {
  try {
    localStorage.removeItem(KEY);
    sessionStorage.removeItem(KEY);
  } catch {
    // nada a limpar
  }
}
