import type { PlayerView, WorldMapView, WorldView } from "../features/world/types";

export function worldView(overrides: Partial<WorldView> = {}): WorldView {
  return {
    id: "w1",
    name: "Mundo de teste",
    scenarioId: "nordeste-teste",
    status: "OPEN",
    acceptingPlayers: true,
    players: 2,
    maxPlayers: 300,
    day: 3,
    seasonDays: 45,
    opensAt: "2026-12-06T12:00:00Z",
    registrationEndsAt: "2026-12-21T12:00:00Z",
    endsAt: "2027-01-20T12:00:00Z",
    createdBy: "jogador-1",
    countries: [
      { id: "PI", name: "Piauí", players: 1, provinces: 3 },
      { id: "PE", name: "Pernambuco", players: 0, provinces: 3 },
      { id: "BA", name: "Bahia", players: 1, provinces: 3 },
    ],
    ...overrides,
  };
}

/** Mapa resumido: Teresina do Piauí, Salvador da Bahia, Recife de Pernambuco. */
export function worldMap(overrides: Partial<WorldMapView> = {}): WorldMapView {
  return {
    worldId: "w1",
    scenarioId: "nordeste-teste",
    countries: [
      { id: "PI", name: "Piauí" },
      { id: "PE", name: "Pernambuco" },
      { id: "BA", name: "Bahia" },
    ],
    provinces: [
      { id: "pi-teresina", countryId: "PI" },
      { id: "pe-recife", countryId: "PE" },
      { id: "ba-salvador", countryId: "BA" },
    ],
    ...overrides,
  };
}

export function playerView(overrides: Partial<PlayerView> = {}): PlayerView {
  return {
    worldId: "w1",
    accountId: "jogador-1",
    name: "Jogador 1",
    level: 1,
    xp: 0,
    hp: 100,
    maxHp: 100,
    money: 5000,
    diamonds: 0,
    pills: 0,
    citizenship: { id: "PI", name: "Piauí" },
    location: { id: "pi-teresina", name: "Teresina" },
    joinedAt: "2026-12-06T12:05:00Z",
    ...overrides,
  };
}
