import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import type { EmbargoesView } from "./diplomacyApi";
import { EmbargoSection } from "./EmbargoSection";

function embargoes(overrides: Partial<EmbargoesView> = {}): EmbargoesView {
  return {
    countryId: "PI",
    countryName: "Piauí",
    imposed: [],
    received: [{ countryId: "MA", countryName: "Maranhão", since: "2026-12-07T10:00:00Z" }],
    canManage: true,
    targets: [{ countryId: "CE", countryName: "Ceará" }],
    ...overrides,
  };
}

describe("EmbargoSection", () => {
  it("o chefe de Estado embarga um país e depois tira", async () => {
    const get = vi.fn().mockResolvedValue(embargoes());
    const post = vi
      .fn()
      .mockResolvedValueOnce({
        status: "APPLIED",
        embargoes: embargoes({
          imposed: [{ countryId: "CE", countryName: "Ceará", since: "2026-12-07T11:00:00Z" }],
          targets: [],
        }),
      })
      .mockResolvedValueOnce({ status: "APPLIED", embargoes: embargoes() });
    render(<EmbargoSection api={{ get, post } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText("Maranhão")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Embargar"), { target: { value: "CE" } });
    fireEvent.click(screen.getByRole("button", { name: "Impor embargo" }));
    fireEvent.click(await screen.findByRole("button", { name: "Tirar embargo" }));
    expect(post).toHaveBeenLastCalledWith(
      "/api/v1/worlds/w1/countries/PI/embargoes",
      expect.objectContaining({ targetCountryId: "CE", action: "TIRAR" }),
    );
  });

  it("quem não decide só vê", async () => {
    const get = vi.fn().mockResolvedValue(embargoes({ canManage: false, targets: [] }));
    render(<EmbargoSection api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" countryId="PI" />);
    expect(await screen.findByText("Maranhão")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Impor embargo" })).toBeNull();
  });
});
