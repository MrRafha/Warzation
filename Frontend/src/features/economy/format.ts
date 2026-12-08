import type { PassiveName, PlayerClassName, SkillName } from "../world/types";

export const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL", maximumFractionDigits: 0 });
export const number = new Intl.NumberFormat("pt-BR");

/** Pontos-base em porcentagem: 25 → "0,25%". */
export function percentOf(bp: number): string {
  return `${new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 2 }).format(bp / 100)}%`;
}

export const skillLabel: Record<SkillName, string> = {
  QUARTEL: "Quartel",
  TECNICAS_DE_GUERRA: "Técnicas de Guerra",
  CIENTISTA: "Cientista",
  SUPRIMENTO: "Suprimento e Instrução",
};

export const classLabel: Record<PlayerClassName, string> = {
  MILITAR: "Militar",
  BUROCRACIA: "Burocracia",
  ACADEMICO: "Acadêmico",
  REBELDE: "Rebelde",
};

export const passiveLabel: Record<PassiveName, string> = {
  PROPAGANDA: "Propaganda",
  IMPOSTOS: "Especialista em Impostos",
  VOO_RAPIDO: "Voo Rápido",
  ARMAZEM_GRANDE: "Armazém Grande",
};

/** Campo do corpo de POST /me/passives para cada passiva. */
export const passiveField: Record<PassiveName, string> = {
  PROPAGANDA: "propaganda",
  IMPOSTOS: "impostos",
  VOO_RAPIDO: "vooRapido",
  ARMAZEM_GRANDE: "armazemGrande",
};

export const factoryLabel: Record<string, string> = {
  DIAMANTE: "Diamante",
  COURO: "Couro",
  TRM: "TRM",
  PETROLEO: "Petróleo",
  OURO: "Ouro",
};

export const resourceName: Record<string, string> = {
  MONEY: "reais",
  COURO: "couro",
  TRM: "TRM",
  PETROLEO: "petróleo",
  OURO: "ouro",
};

export const buildingLabel: Record<string, { name: string; index: string }> = {
  ESCOLA: { name: "Escola", index: "Educação" },
  BASE_MILITAR: { name: "Base Militar", index: "Militar" },
  ESTRADA: { name: "Estrada", index: "Desenvolvimento" },
  HOSPITAL: { name: "Hospital", index: "Saúde" },
};

export function wageLabel(wage: { mode: string; value: number }): string {
  return wage.mode === "FIXED" ? `${money.format(wage.value)} por turno` : `${wage.value}% da produção`;
}
