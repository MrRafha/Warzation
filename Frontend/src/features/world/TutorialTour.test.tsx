import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { TutorialTour } from "./TutorialTour";

describe("TutorialTour", () => {
  it("leva para a tela de cada passo e avança", () => {
    const onTab = vi.fn();
    const onStep = vi.fn();
    render(<TutorialTour step={1} onStep={onStep} onTab={onTab} onClose={vi.fn()} />);
    expect(screen.getByRole("dialog", { name: "Tutorial, passo 3: Guerras" })).toBeInTheDocument();
    expect(onTab).toHaveBeenCalledWith("guerras");
    fireEvent.click(screen.getByRole("button", { name: "Próximo: Mapa" }));
    expect(onStep).toHaveBeenCalledWith(2);
  });

  it("no último passo, fecha o tour", () => {
    const onClose = vi.fn();
    render(<TutorialTour step={4} onStep={vi.fn()} onTab={vi.fn()} onClose={onClose} />);
    fireEvent.click(screen.getByRole("button", { name: "Começar a jogar" }));
    expect(onClose).toHaveBeenCalled();
  });
});
