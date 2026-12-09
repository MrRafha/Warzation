import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { AdminOffices } from "./AdminOffices";
import type { AdminCall, AdminPlayer, OfficeOptions } from "./adminApi";

const call: AdminCall = (run) => run("token-admin");

const ana = { accountId: "jogador-1", name: "Ana", countryId: "PI" } as AdminPlayer;
const options: OfficeOptions = {
  countryId: "PI",
  headId: "jogador-9",
  headName: "Zé",
  provinces: [
    { id: "pi-teresina", name: "Teresina", governorId: null, governorName: null },
    { id: "pi-picos", name: "Picos", governorId: "jogador-9", governorName: "Zé" },
  ],
};

describe("Cargos no painel do admin", () => {
  it("põe o jogador como chefe de Estado e como governador", async () => {
    const get = vi.fn().mockResolvedValue(options);
    const post = vi.fn(async (path: string) =>
      path.endsWith("/head") ? { ...options, headId: "jogador-1", headName: "Ana" } : options,
    );
    const onDone = vi.fn();
    render(
      <AdminOffices api={{ get, post } as unknown as ApiClient} call={call} worldId="w1" player={ana}
        onClose={vi.fn()} onDone={onDone} />,
    );
    const group = within(screen.getByRole("group", { name: "Cargos de Ana" }));
    expect(await group.findByText("Chefe de Estado de PI agora: Zé.")).toBeInTheDocument();

    fireEvent.click(group.getByRole("button", { name: "Pôr como chefe de Estado" }));
    await vi.waitFor(() => expect(onDone).toHaveBeenCalledWith("Ana agora é chefe de Estado de PI."));
    expect(post).toHaveBeenCalledWith("/api/v1/admin/worlds/w1/players/jogador-1/head", {}, expect.anything());

    fireEvent.change(group.getByLabelText("Província"), { target: { value: "pi-picos" } });
    fireEvent.click(group.getByRole("button", { name: "Pôr como governador" }));
    await vi.waitFor(() => expect(onDone).toHaveBeenCalledWith("Ana agora governa Picos."));
    expect(post).toHaveBeenCalledWith(
      "/api/v1/admin/worlds/w1/players/jogador-1/governor",
      { provinceId: "pi-picos" },
      expect.anything(),
    );
  });
});
