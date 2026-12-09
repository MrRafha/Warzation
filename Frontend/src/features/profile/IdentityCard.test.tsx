import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { rulesView } from "../../test/economyFixtures";
import { playerView } from "../../test/worldFixtures";
import { IdentityCard } from "./IdentityCard";

describe("IdentityCard", () => {
  it("troca o nome por 250 diamantes depois de confirmar", async () => {
    const renamed = playerView({ name: "Rafa Nova", diamonds: 50 });
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", player: renamed });
    const api = { get: vi.fn(), post } as unknown as ApiClient;
    const me = playerView({ diamonds: 300 });
    me.skills.playerClass.current = "MILITAR";
    const onPlayer = vi.fn();
    render(<IdentityCard api={api} worldId="w1" me={me} rules={rulesView()} onPlayer={onPlayer} />);

    expect(screen.getByText(/Custa 250 diamantes; você tem 300/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Novo nome"), { target: { value: "Rafa Nova" } });
    fireEvent.click(screen.getByRole("button", { name: "Trocar nome" }));
    const confirm = within(screen.getByRole("group", { name: "Confirmar nome" }));
    expect(confirm.getByText(/por/)).toHaveTextContent(/250 diamantes\?/);
    expect(post).not.toHaveBeenCalled();
    fireEvent.click(confirm.getByRole("button", { name: "Confirmar" }));

    await vi.waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/worlds/w1/me/name", { commandId: expect.any(String), name: "Rafa Nova" }),
    );
    expect(await screen.findByText("Agora você é Rafa Nova.")).toBeInTheDocument();
    expect(onPlayer).toHaveBeenCalledWith(renamed);
  });

  it("recusa foto grande ou em formato errado antes de enviar", async () => {
    const api = { get: vi.fn(), post: vi.fn() } as unknown as ApiClient;
    render(<IdentityCard api={api} worldId="w1" me={playerView()} rules={rulesView()} onPlayer={vi.fn()} />);
    const input = screen.getByLabelText("Escolher foto");

    fireEvent.change(input, { target: { files: [new File(["x"], "a.gif", { type: "image/gif" })] } });
    expect(await screen.findByText("Use uma imagem JPG, PNG ou WEBP.")).toBeInTheDocument();
    const big = new File([new Uint8Array(5 * 1024 * 1024 + 1)], "a.png", { type: "image/png" });
    fireEvent.change(input, { target: { files: [big] } });
    expect(await screen.findByText("A imagem passa de 5 MB.")).toBeInTheDocument();
  });
});
