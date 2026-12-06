/** Formatos da API de mundos (Docs/03, seção 9, "Mundos"). */

export type WorldStatus = "SCHEDULED" | "OPEN" | "RUNNING" | "FINISHED" | "ARCHIVED";

export type WorldView = {
  id: string;
  name: string;
  scenarioId: string;
  status: WorldStatus;
  acceptingPlayers: boolean;
  players: number;
  maxPlayers: number;
  /** Dia da temporada, a partir de 0. */
  day: number;
  seasonDays: number;
  opensAt: string;
  registrationEndsAt: string;
  endsAt: string;
  createdBy: string;
  countries: Array<{ id: string; name: string; players: number; provinces: number }>;
};

export type WorldCommandResult = {
  commandId: string;
  status: "APPLIED" | "DUPLICATE";
  world: WorldView;
};

export type WorldMapView = {
  worldId: string;
  scenarioId: string;
  countries: Array<{ id: string; name: string }>;
  provinces: Array<{ id: string; countryId: string }>;
};

export type PlayerView = {
  worldId: string;
  accountId: string;
  name: string;
  level: number;
  xp: number;
  hp: number;
  maxHp: number;
  money: number;
  diamonds: number;
  pills: number;
  citizenship: { id: string; name: string };
  location: { id: string; name: string };
  joinedAt: string;
};

export type AccountView = { id: string; name: string; activeWorldId: string | null };

/** Payload de WORLD_STATE no WebSocket. */
export type WorldSnapshot = { world: WorldView; map: WorldMapView };
