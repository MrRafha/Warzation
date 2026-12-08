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
    seasonDays: null,
    opensAt: "2026-12-06T12:00:00Z",
    registrationEndsAt: null,
    endsAt: null,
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
    xpToNextLevel: 50,
    hp: 100,
    maxHp: 100,
    regen: { perTick: 3, tickSeconds: 360, nextAt: null, fullAt: null },
    money: 5000,
    diamonds: 0,
    pills: 0,
    pillReadyAt: null,
    citizenship: { id: "PI", name: "Piauí" },
    location: { id: "pi-teresina", name: "Teresina" },
    travel: null,
    job: null,
    warehouse: { couro: 0, trm: 0, petroleo: 0, ouro: 0, used: 0, capacity: 90450 },
    skills: {
      levels: [
        { skill: "QUARTEL", level: 1, nextCost: 1000, nextSeconds: 68 },
        { skill: "TECNICAS_DE_GUERRA", level: 1, nextCost: 1000, nextSeconds: 68 },
        { skill: "CIENTISTA", level: 1, nextCost: 1000, nextSeconds: 68 },
        { skill: "SUPRIMENTO", level: 1, nextCost: 1000, nextSeconds: 68 },
      ],
      upgrade: null,
      passives: {
        points: 1,
        used: 0,
        values: { PROPAGANDA: 0, IMPOSTOS: 0, VOO_RAPIDO: 0, ARMAZEM_GRANDE: 0 },
        max: { PROPAGANDA: 30, IMPOSTOS: 30, VOO_RAPIDO: 25, ARMAZEM_GRANDE: 25 },
      },
      academic: null,
      playerClass: { current: null, chosenAt: null, lockedUntil: null, available: ["MILITAR", "BUROCRACIA", "ACADEMICO"] },
    },
    party: null,
    partyRequestId: null,
    joinedAt: "2026-12-06T12:05:00Z",
    honors: { badges: [], warWins: 0 },
    reputation: 0,
    ...overrides,
  };
}

/** Jogador que já escolheu a classe: passa direto pelo primeiro acesso (Docs/06, E3). */
export function playerWithClass(overrides: Partial<PlayerView> = {}): PlayerView {
  const me = playerView(overrides);
  me.skills.playerClass = { current: "MILITAR", chosenAt: "2026-12-06T12:05:00Z", lockedUntil: null, available: [] };
  return me;
}
