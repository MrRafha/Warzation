/** Formatos da API de economia, habilidades e províncias (Docs/03, seção 9). */
import type { PoliticsRules } from "../politics/types";
import type { Place, PlayerView, SkillName } from "../world/types";

export type CommandStatus = "APPLIED" | "DUPLICATE";

export type PlayerCommandResult = { commandId: string; status: CommandStatus; player: PlayerView };

export type FactoryView = {
  id: string;
  type: string;
  /** Nulo na fábrica de diamante, que rende dinheiro. */
  resource: string | null;
  province: Place;
  /** Nulo na fábrica do Estado. */
  owner: Place | null;
  level: number;
  wage: { mode: "FIXED" | "PERCENT"; value: number };
  cash: number;
  workers: number;
  /** Zero na fábrica do Estado, que não tem limite de vagas. */
  slots: number;
  upgradeDiamonds: number;
  /**
   * Fábrica do Estado: uma por província, sem dono e sem limite de vagas.
   * Quem trabalha fica com a porcentagem do salário; o resto vai ao tesouro
   * do país. Na de recurso, o Estado compra a produção e paga em dinheiro.
   */
  state: boolean;
  /** Nome dado pelo dono, ou o automático ("Fábrica de couro em Teresina"). */
  name: string;
  named: boolean;
  /** Experiência juntada desde o último nível e a que o próximo pede. */
  xp: number;
  upgradeXp: number;
  /** Versão do ícone enviado pelo dono; nulo usa o ícone do recurso. */
  iconVersion: number | null;
};

export type WorkView = {
  unit: string;
  produced: number;
  workerShare: number;
  ownerShare: number;
  ownerLost: number;
  wagePaid: number;
  quotaLeft: number | null;
  hpSpent: number;
  xpGained: number;
  /** Diamantes do turno (só na fábrica de diamante, até a cota diária da província). */
  diamonds: number;
};

export type FactoryCommandResult = {
  commandId: string;
  status: CommandStatus;
  player: PlayerView;
  factory: FactoryView | null;
  work: WorkView | null;
};

export type TravelQuote = {
  from: Place;
  to: Place;
  route: Place[];
  hops: number;
  cost: number;
  seconds: number;
  affordable: boolean;
  /** Países de fronteiras fechadas na rota em que falta visto. */
  visasNeeded?: Place[];
};

export type ProvinceView = {
  id: string;
  name: string;
  countryId: string;
  countryName: string;
  terrain: string;
  coastal: boolean;
  deposits: Array<{ resource: string; abundance: string }>;
  playersHere: number;
  buildings: Array<{
    type: string;
    /** "0" a "10" ou "10+". */
    index: string;
    count: number;
    nextMoney: number;
    nextResources: Record<string, number>;
  }>;
  treasury: { money: number; couro: number; trm: number; petroleo: number; ouro: number };
  /** Bônus da região por tipo de fábrica, em % (3 a 20). */
  factoryBonus: Record<string, number>;
};

export type ProvinceCommandResult = {
  commandId: string;
  status: CommandStatus;
  province: ProvinceView;
  player: PlayerView;
};

/** Parte de GET /api/v1/rules que as telas usam para descrever custos e efeitos. */
export type RulesView = {
  speed: number;
  skills: {
    maxLevel: number;
    quartelPowerBp: number;
    quartelCapacityPerLevel: number;
    tecnicasDamageBp: number;
    suprimentoXpBp: number;
    suprimentoUnitCostBp: number;
    propagandaMinutesPerPoint: number;
    impostosBpPerPoint: number;
    vooRapidoBpPerPoint: number;
    armazemGrandeBpPerPoint: number;
  };
  buildings: {
    maxPerAction: number;
    /** Efeito de cada ponto de índice (pontos-base) e o do "10+" (topo do ranking). */
    educationBpPerPoint: number;
    educationTopBp: number;
    militaryBpPerPoint: number;
    militaryTopBp: number;
    developmentDiamondBpPerPoint: number;
    developmentDiamondTopBp: number;
    developmentResourceBpPerPoint: number;
    developmentResourceTopBp: number;
    /** HP a cada 6 minutos por índice de Saúde (0 a 10) e no "10+". */
    healthRegenByIndex: number[];
    healthRegenTop: number;
  };
  economy: {
    workHpCost: number;
    scientistIncomeBp: number;
    scientistProductionBp: number;
    scientistWarehouseBp: number;
    provinceDailyQuota: number;
    factories: Record<string, { buildCost: number; scientistRequired: number }>;
  };
  politics: PoliticsRules;
  /** Nome e foto: diamantes da troca de nome, horas entre fotos. */
  profile?: { renameDiamonds: number; photoEveryHours: number; photoMaxBytes: number };
  /** Renda própria da província: unidades por 1% de bônus por dia e % das vendas no mercado. */
  provinceIncome?: { unitsPerBonusPercent: number; marketPercent: number };
  classes: {
    changeLockDays: number;
    startSkillPoints: number;
    academicStartLevel: number;
    militaryDamageBp: number;
    bureaucracyDiamondBp: number;
    bureaucracyResourceBp: number;
    academicTimeBp: number;
    rebelDamageBp: number;
    rebelIndependenceDiamonds: number;
  };
};

export type { SkillName };
