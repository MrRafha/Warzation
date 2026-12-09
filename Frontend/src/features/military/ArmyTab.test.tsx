import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { playerView } from "../../test/worldFixtures";
import { ArmyTab } from "./ArmyTab";
import type { ArmyView } from "./types";

const A = "/api/v1/worlds/w1/me/army";

function army(overrides: Partial<ArmyView> = {}): ArmyView {
  return {
    quartelLevel: 1,
    capacity: 401,
    reserveCapacity: 200,
    mainUnits: 300,
    reserveUnits: 0,
    power: 600,
    discountBp: 0,
    units: [
      {
        unit: "INFANTARIA",
        power: 1,
        money: 5250,
        resources: { COURO: 122, OURO: 61 },
        quartelLevel: 1,
        unlocked: true,
        main: 200,
        reserve: 0,
      },
      {
        unit: "TANQUE",
        power: 2,
        money: 10500,
        resources: { TRM: 182, PETROLEO: 122 },
        quartelLevel: 5,
        unlocked: false,
        main: 0,
        reserve: 0,
      },
      {
        unit: "CACA",
        power: 4,
        money: 42000,
        resources: { PETROLEO: 122, COURO: 243 },
        quartelLevel: 30,
        unlocked: false,
        main: 100,
        reserve: 0,
      },
    ],
    ...overrides,
  };
}

describe("ArmyTab", () => {
  it("treina infantaria e explica o que falta", async () => {
    const me = playerView({
      money: 100000,
      warehouse: { couro: 500, trm: 0, petroleo: 0, ouro: 500, used: 1000, capacity: 5000 },
    });
    const get = vi.fn((path: string) => Promise.resolve(path === A ? army() : me));
    const post = vi.fn().mockResolvedValue({
      commandId: "c",
      status: "APPLIED",
      army: army({ mainUnits: 302, power: 602 }),
    });
    const onPlayer = vi.fn();
    render(<ArmyTab api={{ get, post } as unknown as ApiClient} worldId="w1" me={me} onPlayer={onPlayer} />);
    expect(await screen.findByRole("region", { name: "Resumo do exército" })).toHaveTextContent("Poder militar 600");
    expect(screen.getByText("Libera com Quartel nível 5")).toBeTruthy();

    fireEvent.change(screen.getAllByLabelText("Quantidade")[0], { target: { value: "5" } });
    expect(screen.getByText("Falta couro no armazém.")).toBeTruthy();
    fireEvent.change(screen.getAllByLabelText("Quantidade")[0], { target: { value: "2" } });
    fireEvent.click(screen.getByRole("button", { name: "Treinar" }));
    await vi.waitFor(() =>
      expect(screen.getByRole("region", { name: "Resumo do exército" })).toHaveTextContent("Poder militar 602"),
    );
    expect(post).toHaveBeenCalledWith(
      `${A}/train`,
      expect.objectContaining({ unit: "INFANTARIA", amount: 2, target: "MAIN" }),
    );
    expect(onPlayer).toHaveBeenCalledWith(me);

    fireEvent.change(screen.getAllByLabelText("Unidade")[0], { target: { value: "TANQUE" } });
    expect(screen.getByText("Pede Quartel nível 5; o seu é 1.")).toBeTruthy();
  });
});
