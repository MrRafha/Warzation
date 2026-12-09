import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { playerWithClass } from "../../../test/worldFixtures";
import { ResourceChips, SideRail } from "./Frame";

describe("SideRail", () => {
  it("mostra o jogador, as 6 telas e as seções do menu", () => {
    const onSelect = vi.fn();
    const onOpen = vi.fn();
    render(
      <SideRail
        me={playerWithClass()}
        active="inicio"
        missionsLeft={2}
        unread={1}
        onSelect={onSelect}
        onOpen={onOpen}
        onLeave={vi.fn()}
        leaving={false}
      />,
    );
    const tabs = within(screen.getByRole("navigation", { name: "Telas do mundo" }));
    expect(tabs.getAllByRole("button")).toHaveLength(6);
    expect(tabs.getByRole("button", { name: "Início" })).toHaveAttribute("aria-current", "page");
    fireEvent.click(tabs.getByRole("button", { name: "Guerras" }));
    expect(onSelect).toHaveBeenCalledWith("guerras");

    const menu = within(screen.getByRole("navigation", { name: "Seções do menu" }));
    expect(menu.getByRole("region", { name: "Tarefas" })).toBeInTheDocument();
    expect(menu.getByRole("button", { name: /Mensagens/ })).toHaveTextContent("1");
    fireEvent.click(menu.getByRole("button", { name: /Parlamento/ }));
    expect(onOpen).toHaveBeenCalledWith("parlamento");
    expect(screen.getByRole("progressbar", { name: "XP" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sair do mundo" })).toBeEnabled();
  });

  it("lista os 6 recursos com nome acessível", () => {
    render(<ResourceChips me={playerWithClass()} />);
    const list = within(screen.getByRole("list", { name: "Seus recursos" }));
    expect(list.getAllByRole("listitem")).toHaveLength(6);
    expect(list.getByText(/Petróleo/)).toBeInTheDocument();
  });

  it("troca o tema e guarda a escolha", () => {
    localStorage.removeItem("warzation.theme");
    document.documentElement.dataset.theme = "dark";
    render(
      <SideRail
        me={playerWithClass()}
        active="inicio"
        missionsLeft={0}
        unread={0}
        onSelect={vi.fn()}
        onOpen={vi.fn()}
        onLeave={vi.fn()}
        leaving={false}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Tema claro" }));
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(localStorage.getItem("warzation.theme")).toBe("light");
    fireEvent.click(screen.getByRole("button", { name: "Tema escuro" }));
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(localStorage.getItem("warzation.theme")).toBe("dark");
  });
});
