// Warzation — tailwind.config.ts gerado de tokens.json do design system.
// Use junto com tokens.css (importe no globals.css). As cores vêm de variáveis CSS,
// então o tema claro funciona trocando data-theme no <html>, sem classes dark: duplicadas.
// Exemplos: bg-surface-100, text-ink-muted, border-line, text-attack, bg-res-oil, rounded-sm,
// p-4 (= space-4), text-figure font-mono, h-tap-min, tablet:, desktop:.
import type { Config } from "tailwindcss";

const config: Config = {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    screens: {
      "tablet": "768px",
      "desktop": "1200px"
},
    extend: {
      colors: {
      "bg": "var(--bg)",
      "surface-100": "var(--surface-100)",
      "surface-200": "var(--surface-200)",
      "surface-300": "var(--surface-300)",
      "line": "var(--line)",
      "line-strong": "var(--line-strong)",
      "ink": "var(--ink)",
      "ink-muted": "var(--ink-muted)",
      "brand": "var(--brand)",
      "on-brand": "var(--on-brand)",
      "attack": "var(--attack)",
      "defense": "var(--defense)",
      "positive": "var(--positive)",
      "negative": "var(--negative)",
      "notice": "var(--notice)",
      "res-money": "var(--res-money)",
      "res-diamond": "var(--res-diamond)",
      "res-gold": "var(--res-gold)",
      "res-oil": "var(--res-oil)",
      "res-leather": "var(--res-leather)",
      "res-trm": "var(--res-trm)",
      "highlight-bg": "var(--highlight-bg)",
      "auto-bg": "var(--auto-bg)",
      "auto-line": "var(--auto-line)",
      "alert-war-bg": "var(--alert-war-bg)",
      "alert-war-line": "var(--alert-war-line)",
      "alert-danger-bg": "var(--alert-danger-bg)",
      "alert-danger-line": "var(--alert-danger-line)",
      "map-area": "var(--map-area)",
      "tile-war-bg": "var(--tile-war-bg)",
      "tile-war-line": "var(--tile-war-line)",
      "tile-province-bg": "var(--tile-province-bg)",
      "tile-province-line": "var(--tile-province-line)",
      "tile-country-bg": "var(--tile-country-bg)",
      "tile-country-line": "var(--tile-country-line)",
      "tile-party-bg": "var(--tile-party-bg)",
      "tile-party-line": "var(--tile-party-line)",
      "tile-players-bg": "var(--tile-players-bg)",
      "tile-players-line": "var(--tile-players-line)",
      "tile-factory-bg": "var(--tile-factory-bg)",
      "tile-factory-line": "var(--tile-factory-line)",
      "tile-active-bg": "var(--tile-active-bg)",
      "tile-active-line": "var(--tile-active-line)",
      "tile-label": "var(--tile-label)",
      "scrim": "var(--scrim)",
      "avatar-1": "var(--avatar-1)",
      "avatar-2": "var(--avatar-2)",
      "avatar-3": "var(--avatar-3)",
      "avatar-4": "var(--avatar-4)",
      "avatar-5": "var(--avatar-5)",
      "avatar-6": "var(--avatar-6)",
      "avatar-7": "var(--avatar-7)",
      "avatar-8": "var(--avatar-8)",
      "avatar-ink": "var(--avatar-ink)",
      "country-1": "var(--country-1)",
      "country-2": "var(--country-2)",
      "country-3": "var(--country-3)",
      "country-4": "var(--country-4)",
      "country-5": "var(--country-5)",
      "country-6": "var(--country-6)",
      "country-7": "var(--country-7)",
      "country-8": "var(--country-8)",
      "country-9": "var(--country-9)",
      "country-10": "var(--country-10)"
},
      spacing: {
      "1": "var(--space-1)",
      "2": "var(--space-2)",
      "3": "var(--space-3)",
      "4": "var(--space-4)",
      "6": "var(--space-6)",
      "8": "var(--space-8)"
},
      borderRadius: {
      "sm": "var(--radius-sm)",
      "md": "var(--radius-md)",
      "pill": "var(--radius-pill)",
      "avatar": "var(--radius-avatar)"
},
      height: {
      "tap-min": "var(--tap-min)",
      "tabbar-h": "var(--tabbar-h)",
      "topbar-h": "var(--topbar-h)",
      "sidebar-w": "var(--sidebar-w)",
      "content-max": "var(--content-max)",
      "avatar-sm": "var(--avatar-sm)",
      "avatar-md": "var(--avatar-md)",
      "avatar-lg": "var(--avatar-lg)",
      "avatar-xl": "var(--avatar-xl)"
},
      width: {
      "tap-min": "var(--tap-min)",
      "tabbar-h": "var(--tabbar-h)",
      "topbar-h": "var(--topbar-h)",
      "sidebar-w": "var(--sidebar-w)",
      "content-max": "var(--content-max)",
      "avatar-sm": "var(--avatar-sm)",
      "avatar-md": "var(--avatar-md)",
      "avatar-lg": "var(--avatar-lg)",
      "avatar-xl": "var(--avatar-xl)"
},
      fontFamily: {
      "display": [
            "var(--font-display)"
      ],
      "sans": [
            "var(--font-sans)"
      ],
      "mono": [
            "var(--font-mono)"
      ]
},
      fontSize: {
      "display": [
            "36px",
            {
                  "lineHeight": "36px",
                  "fontWeight": "800"
            }
      ],
      "title": [
            "24px",
            {
                  "lineHeight": "28px",
                  "fontWeight": "700"
            }
      ],
      "label": [
            "12px",
            {
                  "lineHeight": "16px",
                  "fontWeight": "700",
                  "letterSpacing": "0.08em"
            }
      ],
      "heading": [
            "17px",
            {
                  "lineHeight": "22px",
                  "fontWeight": "600"
            }
      ],
      "body": [
            "15px",
            {
                  "lineHeight": "22px",
                  "fontWeight": "400"
            }
      ],
      "caption": [
            "13px",
            {
                  "lineHeight": "18px",
                  "fontWeight": "400"
            }
      ],
      "figure": [
            "15px",
            {
                  "lineHeight": "20px",
                  "fontWeight": "500"
            }
      ],
      "timer": [
            "13px",
            {
                  "lineHeight": "16px",
                  "fontWeight": "500"
            }
      ]
},
      keyframes: { pulse: { "0%,100%": { opacity: "1" }, "50%": { opacity: ".45" } } },
      animation: { skeleton: "pulse 1.4s ease-in-out infinite" },
    },
  },
  plugins: [],
};

export default config;
