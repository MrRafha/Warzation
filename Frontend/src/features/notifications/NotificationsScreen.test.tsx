import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { NotificationsScreen } from "./NotificationsScreen";

const now = new Date().toISOString();

describe("NotificationsScreen", () => {
  it("lista, filtra e leva à tela da notificação", async () => {
    const view = {
      unread: 1,
      items: [
        { id: "n1", kind: "GUERRA", title: "Ceará atacou Picos", body: "Faltam 5 h.", at: now, read: false, action: "Ir para a guerra", target: { screen: "guerras" } },
        { id: "n2", kind: "DINHEIRO", title: "Salário recebido", body: "+ R$ 1.250", at: now, read: true },
      ],
    };
    const api = { get: vi.fn().mockResolvedValue(view), post: vi.fn().mockResolvedValue(view) } as unknown as ApiClient;
    const onOpen = vi.fn();
    render(<NotificationsScreen api={api} worldId="w1" onOpen={onOpen} />);
    expect(await screen.findByText("Ceará atacou Picos")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Dinheiro" }));
    expect(screen.queryByText("Ceará atacou Picos")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Todas" }));
    fireEvent.click(screen.getByRole("button", { name: "Ir para a guerra" }));
    expect(onOpen).toHaveBeenCalledWith("guerras");
  });

  it("sem a rota no servidor, mostra o vazio", async () => {
    const api = { get: vi.fn().mockRejectedValue(new Error("404")), post: vi.fn() } as unknown as ApiClient;
    render(<NotificationsScreen api={api} worldId="w1" onOpen={vi.fn()} />);
    expect(await screen.findByRole("heading", { name: "Nenhuma notificação" })).toBeInTheDocument();
  });
});
