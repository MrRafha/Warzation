import { useCallback, useEffect, useId, useState, type FormEvent } from "react";
import type { ApiClient } from "../../lib/apiClient";
import {
  listAccounts,
  listPasswordRequests,
  setCredentials,
  type AccountSummary,
  type AdminCall,
  type Credentials,
  type PasswordRequest,
} from "./adminApi";
import { messageOf, when } from "./adminFormat";

type Props = { api: ApiClient; call: AdminCall };

/**
 * Contas (login por e-mail e senha): pedidos de "Esqueci minha senha", senha
 * provisória e e-mail para as contas antigas dos jogadores de teste. O jogo
 * não manda e-mail: o admin passa a senha provisória para a pessoa.
 */
export function AccountsView({ api, call }: Props) {
  const id = useId();
  const [accounts, setAccounts] = useState<AccountSummary[] | null>(null);
  const [requests, setRequests] = useState<PasswordRequest[]>([]);
  const [accountId, setAccountId] = useState("");
  const [email, setEmail] = useState("");
  const [issued, setIssued] = useState<Credentials | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [filter, setFilter] = useState("");

  const reload = useCallback(async () => {
    const [foundAccounts, foundRequests] = await Promise.all([
      call((token) => listAccounts(api, token)),
      call((token) => listPasswordRequests(api, token)),
    ]);
    setAccounts(Array.isArray(foundAccounts) ? foundAccounts : []);
    setRequests(Array.isArray(foundRequests) ? foundRequests : []);
  }, [api, call]);

  useEffect(() => {
    reload().catch((caught) => setError(messageOf(caught)));
  }, [reload]);

  async function issue(targetId: string, targetEmail: string) {
    setBusy(true);
    setIssued(null);
    try {
      const result = await call((token) => setCredentials(api, token, targetId, targetEmail.trim() || null));
      setIssued(result);
      setError(null);
      setEmail("");
      await reload();
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  const query = filter.trim().toLowerCase();
  const shown = (accounts ?? []).filter(
    (account) =>
      !query ||
      account.id.toLowerCase().includes(query) ||
      account.name.toLowerCase().includes(query) ||
      (account.email ?? "").includes(query),
  );

  return (
    <div className="pol-layout">
      <div className="pol-column">
        <section className="pol-section" aria-labelledby={`${id}-pedidos`}>
          <h3 id={`${id}-pedidos`}>Pedidos de senha</h3>
          <p className="pol-help">
            Quem clica em "Esqueci minha senha" aparece aqui. Gere uma senha provisória e mande para o e-mail da pessoa.
          </p>
          {requests.length === 0 ? (
            <p className="pol-muted">Nenhum pedido em aberto.</p>
          ) : (
            <ul className="pol-list" aria-label="Pedidos de senha">
              {requests.map((request) => (
                <li key={request.id}>
                  <span className="pol-grow">
                    <strong>{request.name}</strong> · {request.email}
                    <br />
                    <span className="pol-muted pol-small">pedido {when(request.requestedAt)}</span>
                  </span>
                  <button
                    type="button"
                    className="pol-button accent"
                    disabled={busy}
                    onClick={() => void issue(request.accountId, "")}
                  >
                    Gerar senha
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>

        <form
          className="pol-section"
          aria-labelledby={`${id}-ligar`}
          onSubmit={(event: FormEvent) => {
            event.preventDefault();
            if (accountId.trim()) {
              void issue(accountId.trim(), email);
            }
          }}
        >
          <h3 id={`${id}-ligar`}>E-mail e senha de uma conta</h3>
          <p className="pol-help">
            Liga um e-mail a uma conta antiga (ex.: <code>jogador-1</code>) sem perder o progresso, ou troca o e-mail.
            Gera sempre uma senha provisória nova e tira a conta de todos os aparelhos.
          </p>
          <div className="pol-field">
            <label htmlFor={`${id}-conta`}>Id da conta</label>
            <input id={`${id}-conta`} value={accountId} onChange={(event) => setAccountId(event.target.value)} />
          </div>
          <div className="pol-field">
            <label htmlFor={`${id}-email`}>E-mail (vazio mantém o atual)</label>
            <input
              id={`${id}-email`}
              type="email"
              value={email}
              maxLength={254}
              onChange={(event) => setEmail(event.target.value)}
            />
          </div>
          <div className="pol-actions">
            <button type="submit" className="pol-button accent" disabled={busy || !accountId.trim()}>
              Gerar senha provisória
            </button>
          </div>
        </form>

        {issued && (
          <div className="pol-well warn" role="status">
            <p>
              Senha provisória de <strong>{issued.name}</strong> ({issued.email}):{" "}
              <code className="admin-temp-password">{issued.password}</code>
            </p>
            <p className="pol-small">Ela só aparece agora. Mande para a pessoa e peça para trocar depois de entrar.</p>
          </div>
        )}
        {error && (
          <p className="pol-error" role="alert">
            {error}
          </p>
        )}
      </div>

      <section className="pol-section" aria-labelledby={`${id}-contas`}>
        <h3 id={`${id}-contas`}>Contas</h3>
        <div className="pol-field">
          <label htmlFor={`${id}-busca`}>Buscar por nome, id ou e-mail</label>
          <input id={`${id}-busca`} value={filter} onChange={(event) => setFilter(event.target.value)} />
        </div>
        {accounts === null ? (
          <p className="pol-muted">Carregando contas…</p>
        ) : (
          <ul className="pol-list" aria-label="Contas">
            {shown.slice(0, 200).map((account) => (
              <li key={account.id}>
                <span className="pol-grow">
                  <strong>{account.name}</strong> <span className="pol-muted pol-small">{account.id}</span>
                  <br />
                  <span className="pol-small">
                    {account.email ?? "sem e-mail"}
                    {account.hasPassword ? "" : " · sem senha"}
                    {account.banned ? " · banida" : ""}
                  </span>
                </span>
                <button
                  type="button"
                  className="pol-button ghost"
                  onClick={() => {
                    setAccountId(account.id);
                    setEmail("");
                  }}
                >
                  Escolher
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
