import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { ApiClient } from "../../lib/apiClient";
import { politicsRules } from "../../test/economyFixtures";
import { playerView } from "../../test/worldFixtures";
import { CountryChat } from "./CountryChat";
import type { ChatView } from "./types";

const C = "/api/v1/worlds/w1/countries/PI";

function chatView(overrides: Partial<ChatView> = {}): ChatView {
  return {
    countryId: "PI",
    announcement: {
      text: "Eleição no domingo",
      author: { accountId: "jogador-1", name: "Jogador 1" },
      at: "2026-12-07T10:00:00Z",
    },
    moderator: false,
    nextPostAt: null,
    messages: [
      {
        id: "m1",
        author: { accountId: "jogador-2", name: "Jogador 2" },
        body: "Bom dia, Piauí",
        postedAt: "2026-12-07T11:00:00Z",
        reports: null,
        reportedByMe: false,
      },
      {
        id: "m2",
        author: { accountId: "jogador-1", name: "Jogador 1" },
        body: "Bom dia",
        postedAt: "2026-12-07T11:01:00Z",
        reports: null,
        reportedByMe: false,
      },
    ],
    ...overrides,
  };
}

function fakeApi(view: ChatView) {
  const get = vi.fn().mockResolvedValue(view);
  const post = vi.fn().mockResolvedValue({ commandId: "c", status: "APPLIED", chat: view });
  return { api: { get, post } as unknown as ApiClient, get, post };
}

describe("Chat do país", () => {
  it("mostra o anúncio e as mensagens, denuncia a dos outros e envia", async () => {
    const fake = fakeApi(chatView());
    render(<CountryChat api={fake.api} worldId="w1" me={playerView()} rules={politicsRules()} />);

    expect(await screen.findByText("Eleição no domingo")).toBeInTheDocument();
    const list = screen.getByRole("list", { name: "Mensagens" });
    const items = within(list).getAllByRole("listitem");
    expect(within(items[1]).getByText("Jogador 1 (você)")).toBeInTheDocument();
    expect(within(items[1]).queryByRole("button", { name: "Denunciar" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Apagar" })).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Anúncio do país")).not.toBeInTheDocument();

    fireEvent.click(within(items[0]).getByRole("button", { name: "Denunciar" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/chat/m1/report`, { commandId: expect.any(String) }),
    );

    expect(screen.getByRole("button", { name: "Enviar" })).toBeDisabled();
    expect(screen.getByText("Escreva a mensagem.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Mensagem"), { target: { value: "  Olá  " } });
    fireEvent.click(screen.getByRole("button", { name: "Enviar" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/chat`, { commandId: expect.any(String), body: "Olá" }),
    );
  });

  it("o governo vê as denúncias, apaga e escreve o anúncio; a espera trava o envio", async () => {
    const view = chatView({
      moderator: true,
      nextPostAt: new Date(Date.now() + 8_000).toISOString(),
      messages: [{ ...chatView().messages[0], reports: 2 }],
    });
    const fake = fakeApi(view);
    render(<CountryChat api={fake.api} worldId="w1" me={playerView()} rules={politicsRules()} />);

    expect(await screen.findByText("2 denúncias")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Mensagem"), { target: { value: "Oi" } });
    expect(screen.getByRole("button", { name: "Enviar" })).toBeDisabled();
    expect(screen.getByText(/Espere \d+ s para a próxima mensagem/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Apagar" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/chat/m1/remove`, { commandId: expect.any(String) }),
    );

    expect(screen.getByRole("button", { name: "Salvar anúncio" })).toBeDisabled();
    fireEvent.change(screen.getByLabelText("Anúncio do país"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Tirar anúncio" }));
    await vi.waitFor(() =>
      expect(fake.post).toHaveBeenCalledWith(`${C}/announcement`, { commandId: expect.any(String), text: "" }),
    );
  });

  it("some para quem não é cidadão", async () => {
    const { ApiError } = await import("../../lib/apiClient");
    const get = vi.fn().mockRejectedValue(new ApiError("http", "Só cidadãos", 403));
    const { container } = render(
      <CountryChat api={{ get, post: vi.fn() } as unknown as ApiClient} worldId="w1" me={playerView()} rules={null} />,
    );
    await vi.waitFor(() => expect(get).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });
});
