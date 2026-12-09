import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { LoginScreen } from "./LoginScreen";

function api(post = vi.fn()) {
  return { get: vi.fn(), post } as unknown as ApiClient;
}

describe("LoginScreen", () => {
  it("entra com e-mail e senha e entrega o token", async () => {
    const post = vi.fn().mockResolvedValue({ token: "t-1" });
    const onToken = vi.fn();
    render(<LoginScreen api={api(post)} world={null} wide={false} onToken={onToken} />);
    fireEvent.change(screen.getByLabelText("E-mail"), { target: { value: "a@b.com" } });
    fireEvent.change(screen.getByLabelText("Senha"), { target: { value: "segredo123" } });
    fireEvent.click(screen.getByRole("button", { name: "Entrar" }));
    await vi.waitFor(() => expect(onToken).toHaveBeenCalledWith("t-1"));
    expect(post).toHaveBeenCalledWith("/api/v1/auth/login", { email: "a@b.com", password: "segredo123" });
  });

  it("troca para Criar conta pela aba e confere a confirmação da senha", () => {
    render(<LoginScreen api={api()} world={null} wide={false} onToken={vi.fn()} />);
    fireEvent.click(screen.getByRole("tab", { name: "Criar conta" }));
    expect(screen.getByLabelText("Nome de usuário")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Senha"), { target: { value: "segredo123" } });
    fireEvent.change(screen.getByLabelText(/Confirmar senha/), { target: { value: "outra" } });
    expect(screen.getByText("As senhas não batem.")).toBeInTheDocument();
  });

  it("só cria a conta com o aceite dos Termos e regras", async () => {
    const post = vi.fn().mockResolvedValue({ token: "t-2" });
    const onToken = vi.fn();
    const password = crypto.randomUUID();
    render(<LoginScreen api={api(post)} world={null} wide={false} onToken={onToken} />);
    fireEvent.click(screen.getByRole("tab", { name: "Criar conta" }));
    fireEvent.change(screen.getByLabelText("Nome de usuário"), { target: { value: "Maria" } });
    fireEvent.change(screen.getByLabelText("E-mail"), { target: { value: "m@b.com" } });
    fireEvent.change(screen.getByLabelText("Senha"), { target: { value: password } });
    fireEvent.change(screen.getByLabelText(/Confirmar senha/), { target: { value: password } });
    const create = screen.getByRole("button", { name: "Criar conta e entrar" });
    expect(create).toBeDisabled();
    expect(screen.getAllByRole("link", { name: "Termos e regras" })[0]).toHaveAttribute("href", "/termos");

    fireEvent.click(screen.getByRole("checkbox", { name: /16 anos ou mais e li e aceito/ }));
    fireEvent.click(create);
    await vi.waitFor(() => expect(onToken).toHaveBeenCalledWith("t-2"));
    expect(post).toHaveBeenCalledWith("/api/v1/auth/register", {
      name: "Maria",
      email: "m@b.com",
      password,
      acceptTerms: true,
    });
  });

  it("avisa quando o servidor ainda não tem login por e-mail", async () => {
    const post = vi.fn().mockRejectedValue(new ApiError("http", "Not Found", 404));
    render(<LoginScreen api={api(post)} world={null} wide={false} onToken={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("E-mail"), { target: { value: "a@b.com" } });
    fireEvent.change(screen.getByLabelText("Senha"), { target: { value: "x" } });
    fireEvent.click(screen.getByRole("button", { name: "Entrar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent(/ainda não está neste servidor/);
    expect(screen.queryByText(/token de teste/i)).not.toBeInTheDocument();
  });

  it("mostra a trava de tentativas e o pedido de senha nova", async () => {
    const post = vi
      .fn()
      .mockRejectedValueOnce(new ApiError("http", "Muitas tentativas erradas. Tente de novo em 15 min.", 429))
      .mockResolvedValueOnce(undefined);
    render(<LoginScreen api={api(post)} world={null} wide={false} onToken={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("E-mail"), { target: { value: "a@b.com" } });
    fireEvent.change(screen.getByLabelText("Senha"), { target: { value: "x" } });
    fireEvent.click(screen.getByRole("button", { name: "Entrar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Tente de novo em 15 min.");

    fireEvent.click(screen.getByRole("button", { name: "Esqueci minha senha" }));
    expect(await screen.findByRole("status")).toHaveTextContent(/senha provisória/);
    expect(post).toHaveBeenLastCalledWith("/api/v1/auth/forgot-password", { email: "a@b.com" });
  });
});
