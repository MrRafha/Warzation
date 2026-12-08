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
export type WarResult = "ATAQUE" | "DEFESA" | "EMPATE" | "SEM_EFEITO" | "CESSAR_FOGO";
export type CeasefireAction = "PROPOR" | "ACEITAR" | "RECUSAR" | "RETIRAR";
type Place = { id: string; name: string };

export type WarView = {
  id: string;
  kind: "CONQUISTA" | "OPERACAO" | "REVOLTA" | "INDEPENDENCIA" | "EVENTO";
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
  /** País que propôs cessar-fogo, pendente; nulo se não há proposta. */
  ceasefireBy?: string | null;
  /** País que o jogador representa nesta guerra (chefe de Estado ou Relações Exteriores); nulo se nenhum. */
  negotiatorFor?: string | null;
};

/** Guerras do mundo (GET /worlds/{id}/wars). */
export type WarsView = {
  active: WarView[];
  recent: WarView[];
  freeAttackReadyAt: string | null;
  attackHpCost: number;
  location: Place;
  /** Guerra automática ou operação em curso; nula se nenhuma. */
  auto: AutoView | null;
  /** Operação militar aberta na província onde o jogador está; nula se ninguém abriu. */
  operation: OperationView | null;
  pills: number;
  /** País do jogador: felicidade e por que não pode abrir revolta (nulo se pode); nulo sem cidadania. */
  country: CountryMood | null;
  /** Guerras de evento abertas e as últimas encerradas. */
  events: EventWarView[];
};

/** Guerra de evento: dois lados com nome, de qualquer lugar, XP multiplicado e prêmio ao lado vencedor. */
export type EventWarView = {
  id: string;
  name: string;
  attackLabel: string;
  defenseLabel: string;
  endsAt: string;
  attackDamage: number;
  defenseDamage: number;
  xpMultiplier: number;
  prizeMoney: number;
  result: WarResult | null;
  closedAt: string | null;
  mySide: WarSide | null;
  myDamage: number;
  top: WarView["top"];
};

export type Happiness = { value: number; taxes: number; wars: number; bonus: number };

export type CountryMood = {
  id: string;
  name: string;
  happiness: Happiness;
  revoltBelow: number;
  revoltProblem: string | null;
};

export type AutoMode = "NORMAL" | "FOCO_TOTAL";

export type AutoView = {
  warId: string;
  kind: "CONQUISTA" | "OPERACAO";
  side: WarSide;
  mode: AutoMode | "OPERACAO";
  province: Place;
  nextAt: string | null;
  until: string;
};

export type OperationView = {
  id: string;
  province: Place;
  endsAt: string;
  damage: number;
  myDamage: number;
  top: WarView["top"];
};

export type AttackResult = {
  commandId: string;
  status: string;
  hit: { damage: number; xp: number; free: boolean; casualties: Record<string, number> } | null;
  wars: WarsView;
};

/** Sala da guerra (Docs/06, T2). */
export type WarRoomView = {
  warId: string;
  fighters: Array<{
    accountId: string;
    name: string | null;
    partyAcronym: string | null;
    side: WarSide;
    damage: number;
    hits: number;
  }>;
  parties: Array<{
    partyId: string | null;
    name: string;
    acronym: string | null;
    side: WarSide;
    damage: number;
    fighters: number;
  }>;
  hours: Array<{ hour: string; attack: number; defense: number }>;
  chat: {
    open: boolean;
    nextPostAt: string | null;
    messages: Array<{
      id: string;
      author: { accountId: string; name: string | null };
      body: string;
      postedAt: string;
      reportedByMe: boolean;
    }>;
  };
};

export type WarRoomResult = { commandId: string; status: string; room: WarRoomView };
