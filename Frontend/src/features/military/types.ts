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

export type WarSide = "ATAQUE" | "DEFESA";
export type WarResult = "ATAQUE" | "DEFESA" | "EMPATE" | "SEM_EFEITO";
type Place = { id: string; name: string };

export type WarView = {
  id: string;
  kind: "CONQUISTA";
  attacker: { id: string; name: string };
  defender: { id: string; name: string };
  attackerProvince: Place;
  targetProvince: Place;
  declaredAt: string;
  startsAt: string;
  endsAt: string;
  attackDamage: number;
  defenseDamage: number;
  result: WarResult | null;
  mySide: WarSide | null;
  myDamage: number;
  top: { accountId: string; name: string | null; side: WarSide; damage: number; hits: number }[];
};

/** Guerras do mundo (GET /worlds/{id}/wars). */
export type WarsView = {
  active: WarView[];
  recent: WarView[];
  freeAttackReadyAt: string | null;
  attackHpCost: number;
  location: Place;
};

export type AttackResult = {
  commandId: string;
  status: string;
  hit: { damage: number; xp: number; free: boolean; casualties: Record<string, number> } | null;
  wars: WarsView;
};
