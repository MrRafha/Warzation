import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { worldView } from "../../test/worldFixtures";
import { WorldLobby } from "./WorldLobby";
import type { WorldView } from "./types";

function fakeApi(worlds: WorldView[]) {
  const get = vi.fn().mockResolvedValue(worlds);
  const post = vi.fn().mockResolvedValue({});
  return { api: { get, post } as unknown as ApiClient, get, post };
}

describe("WorldLobby", () => {
  it("lista os mundos com dia da temporada e vagas", async () => {
    const { api } = fakeApi([worldView()]);
    render(<WorldLobby api={api} accountId={null} activeWorldId={null} onOpen={vi.fn()} />);

    expect(await screen.findByText("Mundo de teste")).toBeInTheDocument();
    expect(screen.getByText(/cadastro aberto · dia 3\/45 · 2\/300 jogadores/)).toBeInTheDocument();
    expect(screen.getByText(/Entre como jogador de teste/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Entrar" })).not.toBeInTheDocument();
  });

  it("entra no país escolhido e abre o mundo; sugere o país mais vazio", async () => {
    const { api, post } = fakeApi([worldView()]);
    const onOpen = vi.fn();
    render(<WorldLobby api={api} accountId="jogador-2" activeWorldId={null} onOpen={onOpen} />);

    const select = await screen.findByLabelText("País em Mundo de teste");
    expect(select).toHaveValue("PE");

    fireEvent.change(select, { target: { value: "BA" } });
    fireEvent.click(screen.getByRole("button", { name: "Entrar" }));

    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/worlds/w1/join", { commandId: expect.any(String), countryId: "BA" }),
    );
    await vi.waitFor(() => expect(onOpen).toHaveBeenCalledWith("w1"));
  });

  it("não deixa entrar com outro mundo ativo e oferece abrir o atual", async () => {
    const { api } = fakeApi([worldView(), worldView({ id: "w2", name: "Outro mundo" })]);
    const onOpen = vi.fn();
    render(<WorldLobby api={api} accountId="jogador-1" activeWorldId="w1" onOpen={onOpen} />);

    fireEvent.click(await screen.findByRole("button", { name: "Abrir mundo" }));
    expect(onOpen).toHaveBeenCalledWith("w1");
    expect(screen.queryByLabelText("País em Outro mundo")).not.toBeInTheDocument();
  });

  it("não oferece entrada em mundo com cadastro encerrado", async () => {
    const { api } = fakeApi([worldView({ acceptingPlayers: false, status: "RUNNING" })]);
    render(<WorldLobby api={api} accountId="jogador-2" activeWorldId={null} onOpen={vi.fn()} />);

    expect(await screen.findByText(/em andamento/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Entrar" })).not.toBeInTheDocument();
  });

  it("abre um mundo novo com o nome informado", async () => {
    const { api, post } = fakeApi([]);
    render(<WorldLobby api={api} accountId="jogador-1" activeWorldId={null} onOpen={vi.fn()} />);

    expect(await screen.findByText("Nenhum mundo aberto.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Nome do novo mundo"), { target: { value: "Mundo 7" } });
    fireEvent.click(screen.getByRole("button", { name: "Abrir mundo novo" }));

    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/worlds", {
        commandId: expect.any(String),
        scenarioId: "nordeste-teste",
        name: "Mundo 7",
      }),
    );
  });
});
