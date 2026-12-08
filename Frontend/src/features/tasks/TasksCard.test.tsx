import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { TasksCard } from "./TasksCard";
import type { TasksView } from "./tasksApi";

function tasks(overrides: Partial<TasksView> = {}): TasksView {
  return {
    daily: [
      {
        key: "TRABALHAR_1",
        kind: "TRABALHO",
        goal: 1,
        progress: 1,
        money: 5000,
        xp: 50,
        diamonds: 20,
        minLevel: 1,
        done: true,
        claimed: false,
        problem: null,
      },
      {
        key: "LEITOR",
        kind: "IMPRENSA",
        goal: 5,
        progress: 2,
        money: 0,
        xp: 0,
        diamonds: 40,
        minLevel: 10,
        done: false,
        claimed: false,
        problem: "missão ainda não concluída",
      },
    ],
    resetsAt: "2099-01-01T00:00:00Z",
    starter: { step: 4, total: 6, key: "EXPLORAR", money: 50000, diamonds: 150, explored: ["MAPA"] },
    starterJustDone: ["PARTIDO"],
    xp24h: 50,
    xpHistory: [{ source: "TRABALHO", amount: 50, at: "2026-11-16T12:00:00Z" }],
    ...overrides,
  };
}

describe("TasksCard", () => {
  it("mostra a tarefa de início, parabeniza e resgata a missão concluída", async () => {
    const get = vi.fn().mockResolvedValue(tasks());
    const claimed = tasks({ starterJustDone: [] });
    claimed.daily[0] = { ...claimed.daily[0], claimed: true };
    const post = vi.fn().mockResolvedValue({ status: "APPLIED", tasks: claimed });
    const onChanged = vi.fn();
    render(<TasksCard api={{ get, post } as unknown as ApiClient} worldId="w1" onChanged={onChanged} />);

    expect(await screen.findByText("Tarefa 4/6")).toBeInTheDocument();
    expect(screen.getByText(/Telas vistas: 1 de 3/)).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Parabéns, comandante!");
    expect(screen.getAllByRole("button", { name: "Resgatar" })).toHaveLength(1);

    fireEvent.click(screen.getByRole("button", { name: "Resgatar" }));
    expect(await screen.findByText("resgatado")).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith("/api/v1/worlds/w1/tasks/claim", expect.objectContaining({ key: "TRABALHAR_1" }));
    expect(onChanged).toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Ver histórico" }));
    expect(screen.getByRole("list", { name: "Histórico de XP" })).toHaveTextContent("+50 XP de trabalho");
  });
});
