import { lazy, Suspense, useState, type FormEvent, type ReactNode } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import type { WorldView } from "../world/types";
import { CONTACT_EMAIL, MIN_AGE, TERMS_PATH } from "../legal/TermsPage";
import { loginWithPassword, registerAccount, requestPasswordReset } from "./authApi";
import logo from "../../assets/logo.svg";
import logoDark from "../../assets/logo-borda-branca.svg";
import "../../styles/auth.css";

const Globe = lazy(() => import("./Globe").then((module) => ({ default: module.Globe })));

/**
 * Logo do jogo. No tema escuro (o padrão) vai a versão de borda branca; no
 * claro, a normal. O CSS escolhe qual das duas aparece pelo tema.
 */
export function BrandMark({ size = 96 }: { size?: number }) {
  return (
    <span className="auth-mark" style={{ width: size, height: size }}>
      <img className="auth-mark-dark" src={logoDark} width={size} height={size} alt="" />
      <img className="auth-mark-light" src={logo} width={size} height={size} alt="" />
    </span>
  );
}

function message(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return "E-mail ou senha incorretos.";
    if (error.status === 404 || error.status === 405) return "O login por e-mail ainda não está neste servidor.";
    if (error.status === 409) return error.message || "Já existe uma conta com esse e-mail ou nome.";
    if (error.status === 429) return error.message || "Muitas tentativas. Espere alguns minutos.";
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
  /** Recebe o token da sessão (do login ou do cadastro). */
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
  const [accepted, setAccepted] = useState(false);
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
      setError("Escreva o seu e-mail para pedir uma senha nova.");
      return;
    }
    try {
      await requestPasswordReset(api, email.trim());
      setInfo("Pedido registrado. Se o e-mail tiver conta, a equipe do jogo manda uma senha provisória para ele.");
    } catch (failure) {
      setError(message(failure, "Não foi possível registrar o pedido agora."));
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
        {tab === "criar" && (
          <label className="sm auth-terms">
            <input type="checkbox" required checked={accepted} onChange={(event) => setAccepted(event.target.checked)} />
            <span>
              Tenho {MIN_AGE} anos ou mais e li e aceito os{" "}
              <a href={TERMS_PATH} target="_blank" rel="noreferrer">
                Termos e regras
              </a>
              .
            </span>
          </label>
        )}
        <button type="submit" className="btn" disabled={busy || (tab === "criar" && !accepted)}>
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
        <p className="sm mut auth-legal">
          <a href={TERMS_PATH} target="_blank" rel="noreferrer">
            Termos e regras
          </a>{" "}
          · {CONTACT_EMAIL}
        </p>
      </form>

      {tokenError && (
        <p className="auth-error" role="alert">
          {tokenError}
        </p>
      )}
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
          <BrandMark size={128} />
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
