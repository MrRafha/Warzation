import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { observerApi } from "./ObserverScreen";

describe("observerApi", () => {
  it("lê com o token de admin e bloqueia ações de jogo", async () => {
    const base = { get: vi.fn().mockResolvedValue({ ok: true }), post: vi.fn() } as unknown as ApiClient;
    const api = observerApi(base, "adm");
    await api.get("/api/v1/worlds/w1/me");
    expect(base.get).toHaveBeenCalledWith("/api/v1/worlds/w1/me", { headers: { "X-Admin-Token": "adm" } });
    await expect(api.post("/api/v1/worlds/w1/work", {})).rejects.toThrow(/modo observador/);
    expect(base.post).not.toHaveBeenCalled();
  });
});
