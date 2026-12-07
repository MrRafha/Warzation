import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { playerView } from "../../test/worldFixtures";
import { MessagesTab } from "./MessagesTab";
import type { InboxView } from "./types";

const W = "/api/v1/worlds/w1";

function inboxView(overrides: Partial<InboxView> = {}): InboxView {
  return {
    unread: 1,
    nextSendAt: null,
    stateMessage: null,
    contacts: [
      { accountId: "jogador-2", name: "Jogador 2", countryName: "Piauí" },
      { accountId: "jogador-3", name: "Jogador 3", countryName: "Ceará" },
    ],
    messages: [
      {
        id: "m2",
        from: { accountId: "jogador-2", name: "Jogador 2" },
        to: { accountId: "jogador-1", name: "Jogador 1" },
        stateCountry: "Piauí",
        body: "Reunião às 20h",
        sentAt: "2026-12-07T12:00:00Z",
        unread: true,
      },
      {
        id: "m1",
        from: { accountId: "jogador-3", name: "Jogador 3" },
        to: { accountId: "jogador-1", name: "Jogador 1" },
        stateCountry: null,
        body: "Paz?",
        sentAt: "2026-12-07T11:00:00Z",
        unread: false,
      },
    ],
    ...overrides,
  };
}

function fakeApi(view: InboxView) {
  const get = vi.fn().mockResolvedValue(view);
  const post = vi.fn().mockResolvedValue({ commandId: "c", status: "APPLIED", inbox: { ...view, unread: 0 } });
  return { api: { get, post } as unknown as ApiClient, get, post };
}

describe("Mensagens", () => {
  it("mostra a caixa, marca como lidas, responde e envia", async () => {
    const fake = fakeApi(inboxView());
    const onUnread = vi.fn();
    render(<MessagesTab api={fake.api} worldId="w1" me={playerView()} rules={politicsRules()} onUnread={onUnread} />);

    const list = await screen.findByRole("list", { name: "Caixa" });
    const items = within(list).getAllByRole("listitem");
    expect(within(items[0]).getByText("Mensagem de Estado de Piauí, por Jogador 2")).toBeInTheDocument();
    expect(within(items[0]).getByText("nova")).toBeInTheDocument();
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${W}/messages/read`, { commandId: expect.any(String) }),
    );
    await vi.waitFor(() => expect(onUnread).toHaveBeenCalledWith(0));
    expect(screen.queryByRole("heading", { name: "Mensagem de Estado" })).not.toBeInTheDocument();

    expect(screen.getByText("Escolha para quem escrever.")).toBeInTheDocument();
    fireEvent.click(within(items[1]).getByRole("button", { name: "Responder" }));
    expect(screen.getByLabelText("Para")).toHaveValue("jogador-3");
    fireEvent.change(screen.getByLabelText("Mensagem"), { target: { value: " Sim " } });
    fireEvent.click(screen.getByRole("button", { name: "Enviar" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${W}/messages`, {
        commandId: expect.any(String),
        toAccountId: "jogador-3",
        body: "Sim",
      }),
    );
  });

  it("o Ministro do Interior manda a mensagem de Estado, uma por dia", async () => {
    const view = inboxView({
      unread: 0,
      stateMessage: { countryId: "PI", countryName: "Piauí", nextAt: null },
    });
    const fake = fakeApi(view);
    render(<MessagesTab api={fake.api} worldId="w1" me={playerView()} rules={politicsRules()} />);

    const field = await screen.findByLabelText("Mensagem a todos os cidadãos de Piauí");
    expect(screen.getByRole("button", { name: "Mandar a todos" })).toBeDisabled();
    fireEvent.change(field, { target: { value: "Reunião às 20h" } });
    fireEvent.click(screen.getByRole("button", { name: "Mandar a todos" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${W}/countries/PI/state-message`, {
        commandId: expect.any(String),
        body: "Reunião às 20h",
      }),
    );
    expect(fake.post).not.toHaveBeenCalledWith(`${W}/messages/read`, expect.anything());
  });

  it("trava a próxima mensagem de Estado até o horário", async () => {
    const later = new Date(Date.now() + 3_600_000).toISOString();
    const fake = fakeApi(
      inboxView({ unread: 0, stateMessage: { countryId: "PI", countryName: "Piauí", nextAt: later } }),
    );
    render(<MessagesTab api={fake.api} worldId="w1" me={playerView()} rules={politicsRules()} />);
    expect(await screen.findByText(/A mensagem de Estado já saiu; a próxima a partir de/)).toBeInTheDocument();
  });
});
