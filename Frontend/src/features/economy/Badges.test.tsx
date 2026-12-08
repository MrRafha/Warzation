import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { playerView } from "../../test/worldFixtures";
import { BadgesCard, NewBadgeNotice } from "./Badges";

describe("Insígnias", () => {
  it("mostra o total, a divisão por categoria e as vitórias", () => {
    const me = playerView();
    me.honors = {
      badges: [
        { badge: "PRIMEIRO_PASSO", category: "SOCIAL", earnedAt: "2026-12-06T12:05:00Z" },
        { badge: "OPERARIO", category: "ECONOMIA", earnedAt: "2026-12-06T13:00:00Z" },
      ],
      warWins: 3,
    };
    render(<BadgesCard honors={me.honors} />);
    const card = within(screen.getByLabelText("Insígnias"));
    expect(card.getByRole("heading", { name: "Insígnias · 2" })).toBeInTheDocument();
    expect(card.getByText(/Social 1 · Economia 1 · Política 0 · Guerra 0 · Vitórias 3/)).toBeInTheDocument();
    expect(card.getByText("Operário")).toBeInTheDocument();
  });

  it("avisa só das insígnias ganhas durante a sessão", () => {
    const me = playerView();
    me.honors = { badges: [{ badge: "PRIMEIRO_PASSO", category: "SOCIAL", earnedAt: "2026-12-06T12:05:00Z" }], warWins: 0 };
    const { rerender } = render(<NewBadgeNotice me={me} />);
    expect(screen.queryByRole("status")).not.toBeInTheDocument();

    const after = playerView();
    after.honors = {
      badges: [...me.honors.badges, { badge: "EMPREENDEDOR", category: "ECONOMIA", earnedAt: "2026-12-06T13:00:00Z" }],
      warWins: 0,
    };
    rerender(<NewBadgeNotice me={after} />);
    expect(screen.getByRole("status")).toHaveTextContent("Nova insígnia! Empreendedor");
    fireEvent.click(screen.getByRole("button", { name: "Fechar" }));
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });
});
