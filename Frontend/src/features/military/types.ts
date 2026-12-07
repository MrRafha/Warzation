export type UnitType = "INFANTARIA" | "TANQUE" | "NAVIO" | "CACA" | "MISSIL";
export type ArmyTarget = "MAIN" | "RESERVE";

export type UnitView = {
  unit: UnitType;
  power: number;
  money: number;
  resources: Partial<Record<"COURO" | "TRM" | "PETROLEO" | "OURO", number>>;
  quartelLevel: number;
  unlocked: boolean;
  main: number;
  reserve: number;
};

/** Quartel do jogador (GET /worlds/{id}/me/army). */
export type ArmyView = {
  quartelLevel: number;
  capacity: number;
  reserveCapacity: number;
  mainUnits: number;
  reserveUnits: number;
  power: number;
  discountBp: number;
  units: UnitView[];
};

export type ArmyResult = { commandId: string; status: string; army: ArmyView };
