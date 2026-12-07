import type {
  BillView,
  BillsView,
  Candidate,
  ElectionView,
  PartyView,
  PoliticsView,
} from "../features/politics/types";

const person = (accountId: string, name: string) => ({ accountId, name });

/** Candidatura com {@code count} eleitores fictícios na lista pública. */
export function candidate(overrides: Partial<Candidate> = {}): Candidate {
  return {
    partyId: "mca",
    partyName: "Movimento Caatinga",
    candidate: person("jogador-1", "Jogador 1"),
    votes: 0,
    seats: null,
    valid: true,
    voters: [],
    ...overrides,
  };
}

/** Eleição do Piauí em votação, com três partidos. */
export function electionView(overrides: Partial<ElectionView> = {}): ElectionView {
  return {
    id: "e2",
    phase: "VOTACAO",
    candidacyAt: "2026-12-06T21:00:00Z",
    votingStartsAt: "2026-12-07T21:00:00Z",
    votingEndsAt: "2026-12-08T21:00:00Z",
    seats: 50,
    president: null,
    presidential: [
      candidate({ partyId: "mca", partyName: "Movimento Caatinga", candidate: person("jogador-1", "Jogador 1"), votes: 3 }),
      candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: person("jogador-2", "Jogador 2"), votes: 2 }),
    ],
    parliamentary: [
      candidate({ partyId: "mca", partyName: "Movimento Caatinga", candidate: null, votes: 3 }),
      candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: null, votes: 2 }),
      candidate({ partyId: "ada", partyName: "Aliança do Agreste", candidate: null, votes: 1 }),
    ],
    ...overrides,
  };
}

/**
 * Eleição encerrada com a apuração do mockup: 175/118/77/42 votos (412),
 * 21/14/10/5 cadeiras pelo Hamilton (a sobra foi para a ADA).
 */
export function closedElection(overrides: Partial<ElectionView> = {}): ElectionView {
  return electionView({
    id: "e1",
    phase: "ENCERRADA",
    candidacyAt: "2026-11-29T21:00:00Z",
    votingStartsAt: "2026-11-30T21:00:00Z",
    votingEndsAt: "2026-12-01T21:00:00Z",
    president: person("jogador-1", "Jogador 1"),
    presidential: [
      candidate({ partyId: "mca", partyName: "Movimento Caatinga", candidate: person("jogador-1", "Jogador 1"), votes: 168 }),
      candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: person("jogador-2", "Jogador 2"), votes: 141 }),
      candidate({ partyId: "ada", partyName: "Aliança do Agreste", candidate: person("jogador-3", "Jogador 3"), votes: 103 }),
    ],
    parliamentary: [
      candidate({ partyId: "mca", partyName: "Movimento Caatinga", candidate: null, votes: 175, seats: 21 }),
      candidate({ partyId: "urb", partyName: "União Ribeirinha", candidate: null, votes: 118, seats: 14 }),
      candidate({ partyId: "ada", partyName: "Aliança do Agreste", candidate: null, votes: 77, seats: 10 }),
      candidate({ partyId: "pvm", partyName: "Verde-Mar", candidate: null, votes: 42, seats: 5 }),
    ],
    ...overrides,
  });
}

const deputies = (prefix: string, count: number) =>
  Array.from({ length: count }, (_, index) => person(`${prefix}-${index + 1}`, `Deputado ${prefix.toUpperCase()} ${index + 1}`));

export function politicsView(overrides: Partial<PoliticsView> = {}): PoliticsView {
  return {
    countryId: "PI",
    countryName: "Piauí",
    governmentForm: "REPUBLICA",
    head: person("jogador-1", "Jogador 1"),
    primeMinister: null,
    formLockedUntil: null,
    monarchy: null,
    parliamentSize: 50,
    election: electionView(),
    previous: closedElection(),
    parliament: {
      seats: 50,
      parties: [
        { partyId: "mca", partyName: "Movimento Caatinga", seats: 21, deputies: [person("jogador-1", "Jogador 1"), ...deputies("mca", 20)], vacant: 0 },
        { partyId: "urb", partyName: "União Ribeirinha", seats: 14, deputies: deputies("urb", 14), vacant: 0 },
        { partyId: "ada", partyName: "Aliança do Agreste", seats: 10, deputies: deputies("ada", 9), vacant: 1 },
        { partyId: "pvm", partyName: "Verde-Mar", seats: 5, deputies: deputies("pvm", 5), vacant: 0 },
      ],
    },
    myVotes: {},
    taxes: { DIAMANTE: 0, COURO: 5, TRM: 5, PETROLEO: 5, OURO: 5 },
    cabinet: { ECONOMIA: person("jogador-2", "Jogador 2") },
    governors: [
      { provinceId: "pi-teresina", provinceName: "Teresina", governor: person("jogador-1", "Jogador 1") },
      { provinceId: "pi-sudoeste", provinceName: "Sudoeste Piauiense", governor: null },
    ],
    academicRequests: [],
    ...overrides,
  };
}

export function billView(overrides: Partial<BillView> = {}): BillView {
  return {
    id: "b1",
    kind: "IMPOSTO",
    majority: "SIMPLES",
    vetoable: true,
    returnable: true,
    returnedAt: null,
    title: "Diamante a 10%",
    description: "Imposto de 10% sobre as fábricas de diamante.",
    params: "DIAMANTE:10",
    proposer: person("mca-1", "Deputado MCA 1"),
    proposedAt: "2026-12-07T09:00:00Z",
    endsAt: "2026-12-08T09:00:00Z",
    status: "ABERTO",
    closedAt: null,
    yes: 18,
    no: 11,
    eligible: 49,
    myVote: null,
    yesVoters: [],
    noVoters: [],
    subject: null,
    ...overrides,
  };
}

export function billsView(overrides: Partial<BillsView> = {}): BillsView {
  return {
    countryId: "PI",
    legislator: true,
    canVeto: true,
    canReturn: false,
    open: [
      billView(),
      billView({ id: "b2", kind: "TAMANHO_PARLAMENTO", title: "100 cadeiras", params: "100", yes: 12, no: 20, myVote: false }),
    ],
    recent: [
      billView({ id: "b0", kind: "LEI_GENERICA", title: "Poços do sertão", params: null, status: "APROVADO", closedAt: "2026-12-06T09:00:00Z", yes: 31, no: 9 }),
    ],
    transfer: {
      provinces: [
        { id: "pi-floriano", name: "Floriano" },
        { id: "pi-parnaiba", name: "Parnaíba" },
      ],
      countries: [{ id: "CE", name: "Ceará" }],
    },
    ...overrides,
  };
}

/** Partido do jogador 1 (líder), com um pedido de entrada e uma obra em curso. */
export function partyView(overrides: Partial<PartyView> = {}): PartyView {
  return {
    id: "mca",
    name: "Movimento Caatinga",
    acronym: "MCA",
    manifesto: "Água e trabalho no sertão.",
    ideology: "VERDE",
    openAccess: false,
    hqProvinceId: "pi-teresina",
    hqProvinceName: "Teresina",
    countryId: "PI",
    treasury: 48250000,
    salaries: { VICE: 1000000, PORTA_VOZ: 750000, SECRETARIO: 500000, MEMBRO: 0 },
    buildings: { SEDE_FORMACAO: 2, QUARTEL_GENERAL: 1, AGENCIA_VIAGENS: 3, ASSESSORIA_IMPRENSA: 0 },
    construction: { building: "AGENCIA_VIAGENS", startedAt: "2026-12-07T02:00:00Z", endsAt: "2026-12-07T18:00:00Z" },
    invested: 155000000,
    maintenancePerDay: 775000,
    maintenanceDebt: 0,
    hqMoveAllowedAt: null,
    hqMove: null,
    foundedAt: "2026-12-01T12:00:00Z",
    dissolvedAt: null,
    members: [
      { accountId: "jogador-1", name: "Jogador 1", role: "LIDER", level: 88, joinedAt: "2026-12-01T12:00:00Z", active: true, elite: true },
      { accountId: "jogador-2", name: "Jogador 2", role: "VICE", level: 81, joinedAt: "2026-12-01T13:00:00Z", active: true, elite: true },
      { accountId: "jogador-3", name: "Jogador 3", role: "MEMBRO", level: 40, joinedAt: "2026-12-06T13:00:00Z", active: true, elite: false },
    ],
    requests: [{ accountId: "jogador-4", name: "Jogador 4", level: 41, requestedAt: "2026-12-07T08:00:00Z" }],
    ledger: [
      { accountId: "jogador-1", name: "Jogador 1", kind: "PREDIO", amount: 75000000, at: "2026-12-07T02:00:00Z" },
      { accountId: "jogador-2", name: "Jogador 2", kind: "DOACAO", amount: 5000000, at: "2026-12-06T20:00:00Z" },
    ],
    ...overrides,
  };
}
