import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { playerWithClass } from "../../../test/worldFixtures";
import { ResourceChips, SideRail } from "./Frame";

describe("SideRail", () => {
  it("mostra as 6 telas, as seções do menu sem repetir as telas e o jogador", () => {
    const onSelect = vi.fn();
    const onOpen = vi.fn();
    render(
      <SideRail
        me={playerWithClass()}
        active="inicio"
        missionsLeft={2}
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
    expect(menu.queryByRole("button", { name: "Mapa mundial" })).not.toBeInTheDocument();
    fireEvent.click(menu.getByRole("button", { name: "Parlamento" }));
    expect(onOpen).toHaveBeenCalledWith("parlamento");
    expect(screen.getByRole("button", { name: "Sair do mundo" })).toBeEnabled();
  });

  it("lista os 6 recursos com nome acessível", () => {
    render(<ResourceChips me={playerWithClass()} />);
    const list = within(screen.getByRole("list", { name: "Seus recursos" }));
    expect(list.getAllByRole("listitem")).toHaveLength(6);
    expect(list.getByText(/Petróleo/)).toBeInTheDocument();
  });
});
