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
  /** Dia do mundo, a partir de 0. */
  day: number;
  /** Nulos em mundo sem temporada (Fase A, mundo único como no Diplomacia). */
  seasonDays: number | null;
  opensAt: string;
  registrationEndsAt: string | null;
  endsAt: string | null;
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

/** "dia 3" sem temporada; "dia 3/45" com temporada. */
export function dayLabel(world: Pick<WorldView, "day" | "seasonDays">): string {
  return world.seasonDays == null ? `dia ${world.day}` : `dia ${world.day}/${world.seasonDays}`;
}
