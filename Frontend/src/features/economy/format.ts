import type { BadgeCategory, BadgeName, PassiveName, PlayerClassName, SkillName } from "../world/types";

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

/** Nome e condição de cada insígnia (página Rozetler & Başarımlar). */
export const badgeLabel: Record<BadgeName, { name: string; how: string }> = {
  PRIMEIRO_PASSO: { name: "Primeiro Passo", how: "entrar no mundo" },
  CIDADAO: { name: "Cidadão", how: "ter cidadania de um país" },
  TENENTE: { name: "Tenente", how: "nível 5" },
  MAJOR: { name: "Major", how: "nível 10" },
  CORONEL: { name: "Coronel", how: "nível 20" },
  IMPERADOR: { name: "Imperador", how: "nível 50" },
  EMPREENDEDOR: { name: "Empreendedor", how: "abrir a primeira fábrica" },
  GIGANTE_INDUSTRIAL: { name: "Gigante Industrial", how: "ter 5 fábricas" },
  OPERARIO: { name: "Operário", how: "trabalhar 1 vez" },
  TRABALHADOR: { name: "Trabalhador", how: "trabalhar 10 vezes" },
  MAQUINA_DE_PRODUCAO: { name: "Máquina de Produção", how: "trabalhar 100 vezes" },
  RICO: { name: "Rico", how: "ter R$ 1.000.000" },
  BILIONARIO: { name: "Bilionário", how: "ter R$ 1.000.000.000" },
  MESTRE_DE_FABRICA: { name: "Mestre de Fábrica", how: "uma fábrica no nível 10" },
  LENDA_INDUSTRIAL: { name: "Lenda Industrial", how: "uma fábrica no nível 50" },
  MEMBRO_DO_GABINETE: { name: "Membro do Gabinete", how: "ser nomeado ministro" },
  CHEFE_DE_ESTADO: { name: "Chefe de Estado", how: "chefiar um país" },
  PRIMEIRA_VITORIA: { name: "Primeira Vitória", how: "vencer 1 guerra" },
  GUERREIRO: { name: "Guerreiro", how: "vencer 10 guerras" },
  COMANDANTE: { name: "Comandante", how: "vencer 50 guerras" },
  ISYANCI: { name: "Rebelde", how: "fundar um Estado pela independência" },
};

export const badgeCategoryLabel: Record<BadgeCategory, string> = {
  SOCIAL: "Social",
  ECONOMIA: "Economia",
  POLITICA: "Política",
  GUERRA: "Guerra",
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

/** Dono da fábrica como aparece nas listas: "Estado" na fábrica do Estado. */
export function ownerLabel(factory: { state: boolean; owner: { name: string } | null }): string {
  return factory.state || !factory.owner ? "Estado" : factory.owner.name;
}

/** Vagas como aparecem nas listas; a fábrica do Estado não tem limite. */
export function slotsLabel(factory: { state: boolean; workers: number; slots: number }): string {
  return factory.state ? `${factory.workers} trabalhando · sem limite de vagas` : `${factory.workers}/${factory.slots} vagas`;
}

export function isFull(factory: { state: boolean; workers: number; slots: number }): boolean {
  return !factory.state && factory.workers >= factory.slots;
}

export function wageLabel(wage: { mode: string; value: number }): string {
  return wage.mode === "FIXED" ? `${money.format(wage.value)} por turno` : `${wage.value}% da produção`;
}
