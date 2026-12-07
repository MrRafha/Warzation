import type { FactoryView, ProvinceView, RulesView } from "../features/economy/types";

export function factoryView(overrides: Partial<FactoryView> = {}): FactoryView {
  return {
    id: "f1",
    type: "DIAMANTE",
    resource: null,
    province: { id: "pi-teresina", name: "Teresina" },
    owner: { id: "jogador-2", name: "Jogador 2" },
    level: 1,
    wage: { mode: "PERCENT", value: 50 },
    cash: 0,
    workers: 0,
    slots: 5,
    upgradeDiamonds: 10,
    ...overrides,
  };
}

export function provinceView(overrides: Partial<ProvinceView> = {}): ProvinceView {
  const next = { OURO: 440, COURO: 400, TRM: 300 };
  return {
    id: "pi-teresina",
    name: "Teresina",
    countryId: "PI",
    countryName: "Piauí",
    terrain: "CERRADO",
    coastal: false,
    deposits: [],
    playersHere: 1,
    buildings: [
      { type: "ESCOLA", index: "0", count: 0, nextMoney: 100000, nextResources: next },
      { type: "BASE_MILITAR", index: "0", count: 0, nextMoney: 120000, nextResources: next },
      { type: "ESTRADA", index: "0", count: 0, nextMoney: 100000, nextResources: next },
      { type: "HOSPITAL", index: "10+", count: 1, nextMoney: 110000, nextResources: next },
    ],
    treasury: { money: 250000, couro: 0, trm: 0, petroleo: 0, ouro: 0 },
    factoryBonus: { DIAMANTE: 10, COURO: 6, TRM: 3, PETROLEO: 3, OURO: 3 },
    ...overrides,
  };
}

export function rulesView(): RulesView {
  return {
    speed: 1,
    skills: {
      maxLevel: 999,
      quartelPowerBp: 30,
      quartelCapacityPerLevel: 1,
      tecnicasDamageBp: 50,
      suprimentoXpBp: 25,
      suprimentoUnitCostBp: 5,
      propagandaMinutesPerPoint: 1,
      impostosBpPerPoint: 50,
      vooRapidoBpPerPoint: 200,
      armazemGrandeBpPerPoint: 100,
    },
    buildings: { maxPerAction: 100 },
    economy: {
      workHpCost: 100,
      scientistIncomeBp: 25,
      scientistProductionBp: 50,
      scientistWarehouseBp: 50,
      provinceDailyQuota: 1700,
      factories: {
        DIAMANTE: { buildCost: 10000, scientistRequired: 0 },
        COURO: { buildCost: 10000, scientistRequired: 100 },
        TRM: { buildCost: 10000, scientistRequired: 100 },
        PETROLEO: { buildCost: 10000, scientistRequired: 100 },
        OURO: { buildCost: 10000, scientistRequired: 100 },
      },
    },
  };
}
