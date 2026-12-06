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

export const NEUTRAL_COLOR = "#4a5560";
/** Uma cor por país, na ordem dos estados do cenário (9 no Nordeste). */
export const COUNTRY_COLORS = [
  "#3f8f73",
  "#c78a3b",
  "#5b7fc7",
  "#b0566a",
  "#8a6fc2",
  "#6b9e3a",
  "#c2603f",
  "#3f9bb0",
  "#a8923a",
];
