import type { FactoryView, ProvinceView, RulesView } from "../features/economy/types";
import type { PoliticsRules } from "../features/politics/types";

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
    politics: politicsRules(),
  };
}

/** Seção "politics" das regras, com os valores de Backend/data/rules/game-rules.json. */
export function politicsRules(): PoliticsRules {
  return {
    partyFoundLevel: 20,
    partyNameMin: 3,
    partyNameMax: 50,
    partyAcronymMax: 5,
    partyManifestoMax: 500,
    partyMinDonation: 1000,
    ideologies: ["NACIONALISMO", "LIBERALISMO", "VERDE", "POPULISMO"],
    voteLevel: 15,
    seatLevel: 20,
    electionCandidacyHours: 24,
    electionVotingHours: 24,
    electionIntervalDays: 7,
    billVotingHours: 24,
    billTitleMax: 100,
    billDescriptionMax: 1000,
    parliamentSizes: [50, 100, 150, 200],
    stateNameMin: 3,
    stateNameMax: 50,
    partySalaryMax: 2500000,
    partyEliteDays: 3,
    partyEliteLevel: 70,
    partyDiamondsPerElite: 10,
    partyInactiveDays: 14,
    partyBuildingCosts: [5000000, 15000000, 35000000, 75000000, 150000000],
    partyBuildingHours: [1, 3, 8, 16, 24],
    partyMaintenancePermille: 5,
    partyBonusDays: 3,
    partyXpBpPerLevel: 200,
    partyDamageBpPerLevel: 150,
    partyTravelBpPerLevel: 300,
    partyHqMoveDays: 7,
    partyHqMoveCostSameCountry: 5000000,
    partyHqMoveCostOtherCountry: 25000000,
    formLockDays: 7,
    returnedBillMinPercent: 60,
    officeCandidateLevel: 20,
    officeCandidateAccountDays: 14,
    stateSalaryPrimeMinisterPercent: 25,
    stateSalaryPresidentPercent: 10,
    monarchRegentHours: 48,
    monarchInactiveDays: 7,
    prestigeVotedPoints: 2,
    prestigeIdlePenalty: 3,
    titleDukes: 3,
    titleCounts: 5,
    titleBarons: 10,
    stateSalaryMonarchMinPercent: 10,
    stateSalaryMonarchMaxPercent: 20,
    dictatorshipCountryAgeDays: 14,
    dictatorshipSalaryPercent: 50,
    dictatorshipSalaryAfterDays: 7,
    provinceTransferApprovalHours: 1,
    provinceTransferLockHours: 72,
    chatMessageMax: 300,
    chatCooldownSeconds: 10,
    chatHistory: 50,
    announcementMax: 500,
    privateMessageMax: 1000,
    inboxHistory: 100,
    stateMessageMax: 200,
    stateMessageIntervalHours: 24,
  };
}
