import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { politicsView } from "../../test/politicsFixtures";
import { playerView } from "../../test/worldFixtures";
import { CountryScreen } from "./CountryScreen";

describe("País", () => {
  it("mostra governo, gabinete com vagas, governadores e impostos", () => {
    const onSection = vi.fn();
    render(<CountryScreen me={playerView()} politics={politicsView()} onSection={onSection} />);

    expect(screen.getByRole("heading", { name: "Piauí" })).toBeInTheDocument();
    expect(screen.getByText("República")).toBeInTheDocument();
    expect(screen.getByText("Jogador 1 (você)")).toBeInTheDocument();
    expect(screen.getByText("1 de 7 ministérios ocupados")).toBeInTheDocument();

    const governors = within(screen.getByRole("list", { name: "Governadores" })).getAllByRole("listitem");
    expect(governors[0]).toHaveTextContent("Teresina");
    expect(governors[1]).toHaveTextContent("Vago");
    expect(screen.getByRole("cell", { name: "Couro" }).nextSibling).toHaveTextContent("5%");

    fireEvent.click(screen.getByRole("button", { name: "Ver eleição" }));
    expect(onSection).toHaveBeenCalledWith("eleicao");
  });
});
