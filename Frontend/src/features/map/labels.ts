import type { Abundance, Resource } from "./types";

export const resourceLabel: Record<Resource, string> = {
  PEDRA: "Pedra",
  METAL: "Metal",
  PETROLEO: "Petróleo",
};

export const abundanceLabel: Record<Abundance, string> = {
  BAIXA: "baixa",
  MEDIA: "média",
  ALTA: "alta",
};

/** Cores por terreno; terrenos novos caem na cor neutra. */
export const terrainColor: Record<string, string> = {
  PLANICIE_FERTIL: "#3f7f5a",
  PASTAGEM: "#7f8f45",
  CERRADO: "#9a8550",
  CAATINGA: "#8a6a4f",
  FLORESTA: "#2f5f45",
};

export const DEFAULT_TERRAIN_COLOR = "#4a5560";

/** Província sem dono: token surface-300. */
export const NEUTRAL_COLOR = "#28332e";
/** Uma cor por país, na ordem dos estados do cenário (9 no Nordeste). */
/** Cores dos países: tokens country-1..10 do design system (tema escuro). */
export const COUNTRY_COLORS = [
  "#6b4f8a",
  "#a8643a",
  "#3f7f8c",
  "#7d7436",
  "#4f6fa8",
  "#9c4a4a",
  "#5f8a3f",
  "#8f6f8a",
  "#3f6a5a",
  "#6a6f6c",
];
