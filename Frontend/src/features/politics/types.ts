/** Formatos da API de política (Docs/03, seção 9): país, eleições, leis e partidos. */
import type { CommandStatus } from "../economy/types";
import type { PlayerView } from "../world/types";

export type Person = { accountId: string; name: string };

/** Quem votou numa candidatura e quando: o voto é público. */
export type Voter = Person & { at: string };

/** Cidadão ativo do país, para nomear ministros e governadores. */
export type Citizen = { accountId: string; name: string; level: number };

export type GovernmentForm = "REPUBLICA" | "REPUBLICA_PARLAMENTARISTA" | "MONARQUIA_CONSTITUCIONAL" | "DITADURA";
export type CabinetRole =
  "DEFESA" | "INTERIOR" | "RELACOES_EXTERIORES" | "ECONOMIA" | "INTELIGENCIA" | "URBANISMO" | "EDUCACAO";
export type ElectionKind = "PRESIDENCIAL" | "PARLAMENTAR";
export type ElectionPhase = "CANDIDATURA" | "VOTACAO" | "ENCERRADA";

/**
 * Candidatura de um partido. {@code seats} só vem depois da apuração; {@code valid}
 * é falso se ela caiu no fim da votação e os votos não contam.
 */
export type Candidate = {
  partyId: string;
  partyName: string;
  candidate: Person | null;
  votes: number;
  seats: number | null;
  valid: boolean;
  voters: Voter[];
};

export type ElectionView = {
  id: string;
  phase: ElectionPhase;
  candidacyAt: string;
  votingStartsAt: string;
  votingEndsAt: string;
  seats: number;
  president: Person | null;
  presidential: Candidate[];
  parliamentary: Candidate[];
};

export type Bench = { partyId: string; partyName: string; seats: number; deputies: Person[]; vacant: number };

/** GET /worlds/{id}/countries/{countryId}/politics */
export type PoliticsView = {
  countryId: string;
  countryName: string;
  governmentForm: GovernmentForm;
  /** Chefe de Estado; no parlamentarismo, o presidente simbólico. */
  head: Person | null;
  /** Primeiro-ministro no parlamentarismo e na monarquia; nulo nas outras formas. */
  primeMinister: Person | null;
  /** Até quando a forma de governo não pode mudar de novo; nulo se não há trava. */
  formLockedUntil: string | null;
  /** Cadeiras a partir da próxima eleição. */
  parliamentSize: number;
  election: ElectionView | null;
  previous: ElectionView | null;
  parliament: { seats: number; parties: Bench[] } | null;
  /** Partido em que o jogador votou na eleição em curso, por tipo. */
  myVotes: Partial<Record<ElectionKind, string>>;
  /** Imposto do país por tipo de fábrica, em %. */
  taxes: Record<string, number>;
  /** Ministros por cargo; cargo vago não aparece. */
  cabinet: Partial<Record<CabinetRole, Person>>;
  governors: Array<{ provinceId: string; provinceName: string; governor: Person | null }>;
  academicRequests: Array<{ player: Person; provinceId: string; provinceName: string; requestedAt: string }>;
  /** Monarquia: prestígio, herdeiros, regente e títulos; nulo nas outras formas. */
  monarchy: MonarchyView | null;
  /** Fronteiras fechadas: estrangeiros só entram com visto. */
  bordersClosed?: boolean;
  /** Censura de imprensa: sela os jornais com sede no país, menos o oficial. */
  pressCensored?: boolean;
  /** Felicidade do povo, de 0 a 100; abaixo de 50 abre revolta. */
  happiness?: { value: number; taxes: number; wars: number; bonus: number };
};

export type NobleRank = "DUQUE" | "CONDE" | "BARAO";

export type MonarchyView = {
  /** Prestígio dinástico, de 0 a 100. */
  prestige: number;
  heir1: Person | null;
  heir2: Person | null;
  /** 1º herdeiro quando o monarca passa 48 h sem votar. */
  regent: Person | null;
  /** Último voto do monarca (ou a coroação). */
  monarchActiveAt: string | null;
  titles: Array<{ person: Person; rank: NobleRank }>;
};

export type VoteResult = { commandId: string; status: CommandStatus; politics: PoliticsView };

export type BillKind =
  | "LEI_GENERICA"
  | "IMPOSTO"
  | "ORCAMENTO"
  | "TAMANHO_PARLAMENTO"
  | "NOME_DO_ESTADO"
  | "FORMA_DE_GOVERNO"
  | "MOCAO_DE_CENSURA"
  | "APROVACAO_DE_HERDEIRO"
  | "DECLARACAO_DE_DITADURA"
  | "DECLARACAO_DE_REPUBLICA"
  | "TRANSFERENCIA_DE_PROVINCIA"
  | "APROVACAO_DE_TRANSFERENCIA"
  | "INDEPENDENCIA_DE_PROVINCIA"
  | "POLITICA_DE_FRONTEIRAS"
  | "CENSURA_DE_IMPRENSA"
  | "AUTORIZACAO_DE_GUERRA";
export type BillStatus = "ABERTO" | "APROVADO" | "NAO_APLICADO" | "REJEITADO" | "VETADO" | "RETIRADO";

export type BillView = {
  id: string;
  kind: BillKind;
  majority: "SIMPLES" | "ABSOLUTA" | "ABSOLUTA_70" | "ABSOLUTA_80";
  vetoable: boolean;
  /** No parlamentarismo e na monarquia, o tipo pode ser devolvido ao parlamento uma vez. */
  returnable: boolean;
  /** Quando foi devolvido; nulo se não foi. Devolvido precisa também de 60% de sim entre os votos dados. */
  returnedAt: string | null;
  title: string;
  description: string;
  /**
   * IMPOSTO: "OURO:10" ou "TODOS:10"; TAMANHO_PARLAMENTO: "100"; NOME_DO_ESTADO: o nome;
   * FORMA_DE_GOVERNO: a forma nova ("MONARQUIA_CONSTITUCIONAL:<id do monarca>");
   * MOCAO_DE_CENSURA: o id do novo primeiro-ministro; APROVACAO_DE_HERDEIRO: o id do herdeiro.
   */
  params: string | null;
  proposer: Person | null;
  proposedAt: string;
  endsAt: string;
  status: BillStatus;
  closedAt: string | null;
  yes: number;
  no: number;
  /** Quantos podem votar (deputados e gabinete); nulo se desconhecido. */
  eligible: number | null;
  /** Voto do jogador: true = sim; nulo se não votou. */
  myVote: boolean | null;
  yesVoters: Person[];
  noVoters: Person[];
  /** Transferência: "Província para País" ou, na aprovação, "Província de País". */
  subject: string | null;
};

/** GET /worlds/{id}/countries/{countryId}/bills */
export type BillsView = {
  countryId: string;
  /** O jogador pode propor e votar (deputado ou gabinete). */
  legislator: boolean;
  /** O jogador é o chefe de Estado da república e pode vetar. */
  canVeto: boolean;
  /** O jogador é o chefe de Estado do parlamentarismo ou da monarquia e pode devolver projetos. */
  canReturn: boolean;
  open: BillView[];
  recent: BillView[];
  /** Para a lei de transferência: o que o país pode entregar e a quem; nulo para quem não legisla. */
  transfer: TransferOptions | null;
  /** Frentes da autorização de guerra: províncias do país e as vizinhas que podem ser alvo. */
  war?: WarFront[] | null;
};

export type TransferOptions = {
  provinces: Array<{ id: string; name: string }>;
  countries: Array<{ id: string; name: string }>;
};

export type BillCommandResult = { commandId: string; status: CommandStatus; billId: string | null; bills: BillsView };

export type Proposal = {
  kind: BillKind;
  title: string;
  description: string;
  resource?: string;
  percent?: number;
  size?: number;
  name?: string;
  form?: GovernmentForm;
  accountId?: string;
  provinceId?: string;
  countryId?: string;
  closed?: boolean;
  targetProvinceId?: string;
};

export type WarFront = {
  province: { id: string; name: string };
  targets: { provinceId: string; provinceName: string; countryId: string; countryName: string }[];
};

export type PartyRole = "LIDER" | "VICE" | "PORTA_VOZ" | "SECRETARIO" | "MEMBRO";
export type PartyBuilding = "SEDE_FORMACAO" | "QUARTEL_GENERAL" | "AGENCIA_VIAGENS" | "ASSESSORIA_IMPRENSA";
export type LedgerKind = "DOACAO" | "SAQUE" | "DISSOLUCAO" | "SALARIO" | "PREDIO" | "SEDE";

export type PartyMember = {
  accountId: string;
  name: string;
  role: PartyRole;
  level: number;
  joinedAt: string;
  active: boolean;
  /** Receberia salário e geraria diamantes se a virada do dia fosse agora. */
  elite: boolean;
};

/** GET /worlds/{id}/parties/{partyId}; o livro-caixa vem vazio para quem não é membro. */
export type PartyView = {
  id: string;
  name: string;
  acronym: string | null;
  manifesto: string | null;
  ideology: string | null;
  openAccess: boolean;
  hqProvinceId: string;
  /** Nome da província sede, do cenário. */
  hqProvinceName: string;
  countryId: string;
  treasury: number;
  /** Salário diário por pessoa de cada cargo pago (o líder não recebe). */
  salaries: Partial<Record<PartyRole, number>>;
  /** Nível de cada prédio, contando a obra que já terminou. */
  buildings: Record<PartyBuilding, number>;
  /** {@code startedAt} é nulo nas obras de antes de o início ser gravado. */
  construction: { building: PartyBuilding; startedAt: string | null; endsAt: string } | null;
  invested: number;
  maintenancePerDay: number;
  maintenanceDebt: number;
  /** Quando a sede pode mudar de novo; nulo se nunca mudou. */
  hqMoveAllowedAt: string | null;
  /** Só para o líder: a província onde ele está, o país dela e o custo de levar a sede para lá. */
  hqMove: {
    provinceId: string;
    provinceName: string;
    countryId: string | null;
    otherCountry: boolean;
    cost: number;
    traveling: boolean;
  } | null;
  foundedAt: string;
  dissolvedAt: string | null;
  members: PartyMember[];
  requests: Array<{ accountId: string; name: string; level: number; requestedAt: string }>;
  ledger: Array<{ accountId: string; name: string; kind: LedgerKind; amount: number; at: string }>;
};

/** Linha de GET /worlds/{id}/parties. */
export type PartySummary = {
  id: string;
  name: string;
  acronym: string | null;
  ideology: string | null;
  openAccess: boolean;
  hqProvinceId: string;
  countryId: string;
  members: number;
  leaderName: string;
};

export type PartyCommandResult = {
  commandId: string;
  status: CommandStatus;
  party: PartyView | null;
  player: PlayerView;
};

/** Seção "politics" de GET /api/v1/rules. */
export type PoliticsRules = {
  partyFoundLevel: number;
  partyNameMin: number;
  partyNameMax: number;
  partyAcronymMax: number;
  partyManifestoMax: number;
  partyMinDonation: number;
  ideologies: string[];
  voteLevel: number;
  seatLevel: number;
  electionCandidacyHours: number;
  electionVotingHours: number;
  electionIntervalDays: number;
  billVotingHours: number;
  billTitleMax: number;
  billDescriptionMax: number;
  parliamentSizes: number[];
  stateNameMin: number;
  stateNameMax: number;
  partySalaryMax: number;
  partyEliteDays: number;
  partyEliteLevel: number;
  partyDiamondsPerElite: number;
  partyInactiveDays: number;
  partyBuildingCosts: number[];
  partyBuildingHours: number[];
  partyMaintenancePermille: number;
  partyBonusDays: number;
  partyXpBpPerLevel: number;
  partyDamageBpPerLevel: number;
  partyTravelBpPerLevel: number;
  partyHqMoveDays: number;
  partyHqMoveCostSameCountry: number;
  partyHqMoveCostOtherCountry: number;
  formLockDays: number;
  returnedBillMinPercent: number;
  officeCandidateLevel: number;
  officeCandidateAccountDays: number;
  stateSalaryPrimeMinisterPercent: number;
  stateSalaryPresidentPercent: number;
  monarchRegentHours: number;
  monarchInactiveDays: number;
  prestigeVotedPoints: number;
  prestigeIdlePenalty: number;
  titleDukes: number;
  titleCounts: number;
  titleBarons: number;
  stateSalaryMonarchMinPercent: number;
  stateSalaryMonarchMaxPercent: number;
  dictatorshipCountryAgeDays: number;
  dictatorshipSalaryPercent: number;
  dictatorshipSalaryAfterDays: number;
  provinceTransferApprovalHours: number;
  provinceTransferLockHours: number;
  chatMessageMax: number;
  chatCooldownSeconds: number;
  chatHistory: number;
  announcementMax: number;
  privateMessageMax: number;
  inboxHistory: number;
  stateMessageMax: number;
  stateMessageIntervalHours: number;
};

export type VisaStatus = "PENDENTE" | "APROVADO" | "RECUSADO" | "REVOGADO" | "SUBSTITUIDO";

export type VisaHolder = { accountId: string; name: string | null; citizenship: string | null; at: string };

/** Vistos de um país (GET .../countries/{id}/visas); as listas só vêm para quem decide. */
export type VisasView = {
  countryId: string;
  countryName: string;
  bordersClosed: boolean;
  myVisa: VisaStatus | null;
  canRequest: boolean;
  canDecide: boolean;
  pending: VisaHolder[];
  approved: VisaHolder[];
};

export type VisaResult = { commandId: string; status: string; visas: VisasView };
