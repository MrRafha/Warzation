import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { LevelUpDialog, useLevelUp } from "./LevelUp";

function Host({ level }: { level: number | null }) {
  const { levelUp, closeLevelUp } = useLevelUp(level);
  return levelUp ? <LevelUpDialog from={levelUp.from} to={levelUp.to} onClose={closeLevelUp} /> : null;
}

describe("Subiu de nível", () => {
  it("não abre na primeira carga e abre quando o nível sobe", () => {
    const { rerender } = render(<Host level={null} />);
    rerender(<Host level={4} />);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();

    rerender(<Host level={5} />);
    expect(screen.getByRole("dialog", { name: "Subiu de nível!" })).toBeInTheDocument();
    expect(screen.getByLabelText("Do nível 4 para o nível 5")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Continuar" })).toHaveFocus();

    // Dois níveis seguidos antes de fechar: mostra do primeiro ao último.
    rerender(<Host level={6} />);
    expect(screen.getByLabelText("Do nível 4 para o nível 6")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Continuar" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    rerender(<Host level={6} />);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });
});
