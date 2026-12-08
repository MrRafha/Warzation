import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { worldView } from "../../test/worldFixtures";
import { WorldLobby } from "./WorldLobby";

function fakeApi(post = vi.fn().mockResolvedValue({ status: "APPLIED", world: worldView() })) {
  return { api: { get: vi.fn(), post } as unknown as ApiClient, post };
}

describe("WorldLobby (entrada no jogo)", () => {
  it("entra no jogo sem escolher mundo nem país e abre o mundo", async () => {
    const { api, post } = fakeApi();
    const onOpen = vi.fn();
    render(<WorldLobby api={api} accountId="jogador-1" activeWorldId={null} onOpen={onOpen} />);
    expect(screen.queryByRole("combobox")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Entrar no jogo" }));
    await vi.waitFor(() => expect(onOpen).toHaveBeenCalledWith(worldView().id));
    expect(post).toHaveBeenCalledWith("/api/v1/enter", { commandId: expect.any(String) });
  });

  it("quem já está num mundo volta para ele", () => {
    const onOpen = vi.fn();
    render(<WorldLobby api={fakeApi().api} accountId="jogador-1" activeWorldId="w9" onOpen={onOpen} />);
    fireEvent.click(screen.getByRole("button", { name: "Voltar ao jogo" }));
    expect(onOpen).toHaveBeenCalledWith("w9");
  });

  it("sem mundo aberto, mostra o aviso do servidor", async () => {
    const post = vi.fn().mockRejectedValue(
      new ApiError("http", "Nenhum mundo aberto agora: espere o admin abrir um", 409),
    );
    render(<WorldLobby api={fakeApi(post).api} accountId="jogador-1" activeWorldId={null} onOpen={vi.fn()} />);
    fireEvent.click(screen.getByRole("button", { name: "Entrar no jogo" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Nenhum mundo aberto");
  });

  it("sem conta, pede para entrar como jogador", () => {
    render(<WorldLobby api={fakeApi().api} accountId={null} activeWorldId={null} onOpen={vi.fn()} />);
    expect(screen.queryByRole("button", { name: "Entrar no jogo" })).not.toBeInTheDocument();
  });
});
