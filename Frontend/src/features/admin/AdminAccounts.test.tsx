import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { AccountsView } from "./AdminAccounts";
import type { AdminCall } from "./adminApi";

const call: AdminCall = (run) => run("token-admin");
/** Senha provisória gerada a cada execução. */
const TEMP = crypto.randomUUID().slice(0, 12);

describe("Contas no painel do admin", () => {
  it("atende um pedido de senha e liga e-mail a uma conta antiga", async () => {
    const get = vi.fn(async (path: string) =>
      path.endsWith("/password-requests")
        ? [{ id: "r1", accountId: "c1", name: "Maria", email: "maria@exemplo.com", requestedAt: "2026-12-09T10:00:00Z" }]
        : [
            { id: "c1", name: "Maria", email: "maria@exemplo.com", hasPassword: true, banned: false, createdAt: "2026-12-01T00:00:00Z" },
            { id: "jogador-1", name: "Jogador 1", email: null, hasPassword: false, banned: false, createdAt: "2026-11-01T00:00:00Z" },
          ],
    );
    const post = vi.fn(async (path: string, body: { email?: string }) => ({
      accountId: path.includes("jogador-1") ? "jogador-1" : "c1",
      name: path.includes("jogador-1") ? "Jogador 1" : "Maria",
      email: body.email ?? "maria@exemplo.com",
      password: TEMP,
    }));
    render(<AccountsView api={{ get, post } as unknown as ApiClient} call={call} />);

    const requests = within(await screen.findByRole("list", { name: "Pedidos de senha" }));
    fireEvent.click(requests.getByRole("button", { name: "Gerar senha" }));
    expect(await screen.findByText(TEMP)).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(
      "/api/v1/admin/accounts/c1/credentials",
      {},
      { headers: { "X-Admin-Token": "token-admin" } },
    );

    const accounts = within(screen.getByRole("list", { name: "Contas" }));
    expect(accounts.getByText(/sem e-mail · sem senha/)).toBeInTheDocument();
    fireEvent.click(accounts.getAllByRole("button", { name: "Escolher" })[1]);
    expect(screen.getByLabelText("Id da conta")).toHaveValue("jogador-1");
    fireEvent.change(screen.getByLabelText(/E-mail \(vazio/), { target: { value: "um@exemplo.com" } });
    fireEvent.click(screen.getByRole("button", { name: "Gerar senha provisória" }));
    await vi.waitFor(() =>
      expect(post).toHaveBeenLastCalledWith(
        "/api/v1/admin/accounts/jogador-1/credentials",
        { email: "um@exemplo.com" },
        { headers: { "X-Admin-Token": "token-admin" } },
      ),
    );
  });
});
