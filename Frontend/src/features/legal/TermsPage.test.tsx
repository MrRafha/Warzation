import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { CONTACT_EMAIL, isTermsPath, TermsPage } from "./TermsPage";

describe("Termos e regras", () => {
  it("abre em /termos com as regras principais e o contato", () => {
    expect(isTermsPath("/termos")).toBe(true);
    expect(isTermsPath("/termos/")).toBe(true);
    expect(isTermsPath("/admin")).toBe(false);

    render(<TermsPage />);
    expect(screen.getByRole("heading", { level: 1, name: "Termos e regras do Warzation" })).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: "Seções" })).toBeInTheDocument();
    expect(screen.getByText(/Cada pessoa pode ter uma única conta/)).toBeInTheDocument();
    expect(screen.getByText(/16 anos/)).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "7. Privacidade e dados pessoais" })).toBeInTheDocument();
    expect(screen.getAllByRole("link", { name: CONTACT_EMAIL })[0]).toHaveAttribute("href", `mailto:${CONTACT_EMAIL}`);
  });
});
