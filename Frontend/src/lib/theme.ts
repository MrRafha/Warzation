import { useCallback, useState } from "react";

/** Tema da interface (design/design-system: escuro é o padrão, claro para jogar de dia). */
export type Theme = "dark" | "light";

const KEY = "warzation.theme";
const META_COLOR: Record<Theme, string> = { dark: "#0f1412", light: "#f3efe6" };

export function storedTheme(): Theme {
  try {
    return localStorage.getItem(KEY) === "light" ? "light" : "dark";
  } catch {
    return "dark";
  }
}

/** Põe o tema no <html> e na cor da barra do navegador. */
export function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", META_COLOR[theme]);
}

export function useTheme(): [Theme, () => void] {
  const [theme, setTheme] = useState<Theme>(storedTheme);
  const toggle = useCallback(() => {
    setTheme((current) => {
      const next: Theme = current === "dark" ? "light" : "dark";
      try {
        localStorage.setItem(KEY, next);
      } catch {
        // Sem armazenamento: o tema vale só até recarregar.
      }
      applyTheme(next);
      return next;
    });
  }, []);
  return [theme, toggle];
}
