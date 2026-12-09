import { lazy, Suspense, useState, type FormEvent, type ReactNode } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { WorldView } from "../world/types";
import { loginWithPassword, registerAccount, requestPasswordReset } from "./authApi";
import "../../styles/auth.css";

const Globe = lazy(() => import("./Globe").then((module) => ({ default: module.Globe })));

/** Capacete com caneta: o ícone do jogo (design/design-system/assets/Marca). */
export function BrandMark({ size = 56 }: { size?: number }) {
  return (
    <svg className="auth-mark" viewBox="0 0 64 64" width={size} height={size} aria-hidden="true" focusable="false">
      <path d="M8 44a22 22 0 0 1 44 0z" fill="var(--brand)" />
      <rect x="3" y="44" width="54" height="7" rx="2" fill="var(--brand)" />
      <path d="M38 6l14 14-17 17-11 2 2-11z" fill="var(--ink)" stroke="var(--bg)" strokeWidth="2" />
    </svg>
  );
}

function message(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return "E-mail ou senha incorretos.";
    if (error.status === 404 || error.status === 405) return "O login por e-mail ainda não está no servidor. Use o token de teste.";
    if (error.status === 409) return "Já existe uma conta com esse e-mail ou nome.";
    return error.message || fallback;
  }
  return fallback;
}

/**
 * Entrada do jogo (design/telas/escuro/Login, CriarConta, LoginPC): abas
 * Entrar | Criar conta. Sem escolha de mundo: a conta entra sempre no mundo
 * mais recente. No PC, o globo fica no canto inferior esquerdo.
 */
export function LoginScreen({
  api,
  world,
  wide,
  onToken,
  tokenError,
  status,
}: {
  api: ApiClient;
  /** Mundo mais recente, para a linha de boas-vindas. */
  world: WorldView | null;
  wide: boolean;
  /** Recebe o token da sessão (do login, do cadastro ou do jogador de teste). */
  onToken: (token: string) => void;
  tokenError?: string;
  /** Estado da conexão com o servidor, no rodapé. */
  status?: ReactNode;
}) {
  const [tab, setTab] = useState<"entrar" | "criar">("entrar");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [testToken, setTestToken] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  const mismatch = tab === "criar" && confirm.length > 0 && confirm !== password;

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setInfo(null);
    if (mismatch) {
      return;
    }
    setBusy(true);
    try {
      const result =
        tab === "entrar"
          ? await loginWithPassword(api, email.trim(), password)
          : await registerAccount(api, name.trim(), email.trim(), password);
      onToken(result.token);
    } catch (failure) {
      setError(message(failure, tab === "entrar" ? "Não foi possível entrar agora." : "Não foi possível criar a conta agora."));
    } finally {
      setBusy(false);
    }
  }

  async function forgot() {
    setError(null);
    if (!email.trim()) {
      setError("Escreva o seu e-mail para receber o link.");
      return;
    }
    try {
      await requestPasswordReset(api, email.trim());
      setInfo("Se o e-mail tiver conta, chega um link para trocar a senha.");
    } catch (failure) {
      setError(message(failure, "Não foi possível enviar o link agora."));
    }
  }

  const worldLine = world ? (
    <>
      Mundo atual: <b>{world.name}</b> · <span className="fig">{world.players}</span>{" "}
      {world.players === 1 ? "jogador" : "jogadores"}
    </>
  ) : null;

  const form = (
    <div className="auth-box">
      {wide && <h2 className="auth-title">{tab === "entrar" ? "Bem-vindo de volta" : "Crie sua conta"}</h2>}
      <div className="auth-tabs" role="tablist" aria-label="Entrar ou criar conta">
        <button type="button" role="tab" aria-selected={tab === "entrar"} onClick={() => setTab("entrar")}>
          Entrar
        </button>
        <button type="button" role="tab" aria-selected={tab === "criar"} onClick={() => setTab("criar")}>
          Criar conta
        </button>
      </div>
      <form className="auth-form" onSubmit={(event) => void submit(event)}>
        {tab === "criar" && (
          <label className="sm mut">
            Nome de usuário
            <input type="text" autoComplete="username" required minLength={3} maxLength={24} value={name}
              onChange={(event) => setName(event.target.value)} />
          </label>
        )}
        <label className="sm mut">
          E-mail
          <input type="email" autoComplete="email" required value={email} onChange={(event) => setEmail(event.target.value)} />
        </label>
        <label className="sm mut">
          Senha
          <input type="password" autoComplete={tab === "entrar" ? "current-password" : "new-password"} required
            minLength={tab === "criar" ? 8 : undefined} value={password} onChange={(event) => setPassword(event.target.value)} />
        </label>
        {tab === "criar" && (
          <label className="sm mut">
            Confirmar senha
            <input type="password" autoComplete="new-password" required value={confirm}
              aria-invalid={mismatch} onChange={(event) => setConfirm(event.target.value)} />
            {mismatch && <span className="auth-error">As senhas não batem.</span>}
          </label>
        )}
        <button type="submit" className="btn" disabled={busy}>
          {tab === "entrar" ? "Entrar" : "Criar conta e entrar"}
        </button>
        {tab === "entrar" ? (
          <button type="button" className="auth-link sm" onClick={() => void forgot()}>
            Esqueci minha senha
          </button>
        ) : (
          world && (
            <span className="sm mut">
              Contas novas entram no mundo mais recente: <b>{world.name}</b>.
            </span>
          )
        )}
        {error && (
          <p className="auth-error" role="alert">
            {error}
          </p>
        )}
        {info && (
          <p className="sm mut" role="status">
            {info}
          </p>
        )}
      </form>

      <details className="auth-dev">
        <summary className="sm mut">Entrar com token de teste</summary>
        <form
          className="auth-form"
          onSubmit={(event) => {
            event.preventDefault();
            if (testToken.trim()) {
              onToken(testToken.trim());
              setTestToken("");
            }
          }}
        >
          <input
            type="password"
            placeholder="Token do jogador de teste"
            aria-label="Token do jogador de teste"
            value={testToken}
            onChange={(event) => setTestToken(event.target.value)}
          />
          <button type="submit" className="btn2">
            Entrar como jogador
          </button>
        </form>
        {tokenError && (
          <p className="auth-error" role="alert">
            {tokenError}
          </p>
        )}
      </details>
      {status && <div className="auth-status">{status}</div>}
    </div>
  );

  if (!wide) {
    return (
      <div className="auth auth-cel">
        <div className="auth-cel-head">
          <BrandMark />
          <h1>Warzation</h1>
          <p className="sm mut">Estratégia política no Nordeste. {worldLine}</p>
        </div>
        {form}
      </div>
    );
  }

  return (
    <div className="auth auth-pc">
      <section className="auth-hero">
        <div className="auth-hero-text">
          <h1>Warzation</h1>
          <p>Trabalhe, vote, escreva e lute pelo seu estado. {worldLine}</p>
        </div>
        <Suspense fallback={null}>
          <Globe />
        </Suspense>
      </section>
      <section className="auth-side">{form}</section>
    </div>
  );
}
