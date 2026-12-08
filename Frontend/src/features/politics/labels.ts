import type {
  BillKind,
  BillStatus,
  CabinetRole,
  GovernmentForm,
  LedgerKind,
  NobleRank,
  PartyBuilding,
  Person,
  PartyRole,
} from "./types";

export const roleLabel: Record<PartyRole, string> = {
  LIDER: "Líder",
  VICE: "Vice",
  PORTA_VOZ: "Porta-voz",
  SECRETARIO: "Secretário",
  MEMBRO: "Membro",
};

/** Cargos na ordem da tela, do mais alto ao mais baixo. */
export const ROLES: PartyRole[] = ["LIDER", "VICE", "PORTA_VOZ", "SECRETARIO", "MEMBRO"];

/** Cargos que podem receber salário (o líder não recebe). */
export const PAID_ROLES: PartyRole[] = ["VICE", "PORTA_VOZ", "SECRETARIO", "MEMBRO"];

export const BUILDINGS: PartyBuilding[] = ["SEDE_FORMACAO", "QUARTEL_GENERAL", "AGENCIA_VIAGENS", "ASSESSORIA_IMPRENSA"];

export const buildingLabel: Record<PartyBuilding, string> = {
  SEDE_FORMACAO: "Sede de formação",
  QUARTEL_GENERAL: "Quartel-general",
  AGENCIA_VIAGENS: "Agência de viagens",
  ASSESSORIA_IMPRENSA: "Assessoria de imprensa",
};

export const ledgerLabel: Record<LedgerKind, string> = {
  DOACAO: "Doação",
  SAQUE: "Saque",
  DISSOLUCAO: "Partilha",
  SALARIO: "Salário",
  PREDIO: "Prédio",
  SEDE: "Sede",
};

/** Lançamento que entra no caixa; os outros saem. */
export const ledgerIncome = (kind: LedgerKind) => kind === "DOACAO";

export const governmentLabel: Record<GovernmentForm, string> = {
  REPUBLICA: "República",
  REPUBLICA_PARLAMENTARISTA: "República parlamentarista",
  MONARQUIA_CONSTITUCIONAL: "Monarquia constitucional",
  DITADURA: "Ditadura",
};

/** Governa um primeiro-ministro; o chefe de Estado devolve leis em vez de vetar. */
export const isParliamentary = (form: GovernmentForm) =>
  form === "REPUBLICA_PARLAMENTARISTA" || form === "MONARQUIA_CONSTITUCIONAL";

/** Quem exerce os poderes do chefe de Estado: o primeiro-ministro no parlamentarismo e na monarquia. */
export const rulerOf = (politics: { governmentForm: GovernmentForm; head: Person | null; primeMinister: Person | null }) =>
  isParliamentary(politics.governmentForm) ? politics.primeMinister : politics.head;

export const CABINET: CabinetRole[] = [
  "DEFESA",
  "INTERIOR",
  "RELACOES_EXTERIORES",
  "ECONOMIA",
  "INTELIGENCIA",
  "URBANISMO",
  "EDUCACAO",
];

export const cabinetLabel: Record<CabinetRole, string> = {
  DEFESA: "Defesa",
  INTERIOR: "Interior",
  RELACOES_EXTERIORES: "Relações Exteriores",
  ECONOMIA: "Economia",
  INTELIGENCIA: "Inteligência",
  URBANISMO: "Urbanismo",
  EDUCACAO: "Educação",
};

export const billKindLabel: Record<BillKind, string> = {
  LEI_GENERICA: "Lei genérica",
  IMPOSTO: "Imposto",
  ORCAMENTO: "Orçamento",
  TAMANHO_PARLAMENTO: "Tamanho do parlamento",
  NOME_DO_ESTADO: "Nome do Estado",
  FORMA_DE_GOVERNO: "Forma de governo",
  MOCAO_DE_CENSURA: "Moção de censura",
  APROVACAO_DE_HERDEIRO: "Aprovação de herdeiro",
  DECLARACAO_DE_DITADURA: "Declaração de ditadura",
  DECLARACAO_DE_REPUBLICA: "Declaração de república",
  TRANSFERENCIA_DE_PROVINCIA: "Transferência de província",
  APROVACAO_DE_TRANSFERENCIA: "Aprovação de transferência",
  INDEPENDENCIA_DE_PROVINCIA: "Independência de província",
  POLITICA_DE_FRONTEIRAS: "Política de fronteiras",
  CENSURA_DE_IMPRENSA: "Censura de imprensa",
  AUTORIZACAO_DE_GUERRA: "Autorização de guerra",
};

export const RANKS: NobleRank[] = ["DUQUE", "CONDE", "BARAO"];

export const rankLabel: Record<NobleRank, string> = {
  DUQUE: "Duque",
  CONDE: "Conde",
  BARAO: "Barão",
};

/** Plural do grau, para os limites ("3 duques"). */
export const rankPlural: Record<NobleRank, string> = {
  DUQUE: "duques",
  CONDE: "condes",
  BARAO: "barões",
};

export const billStatusLabel: Record<BillStatus, string> = {
  ABERTO: "Em votação",
  APROVADO: "Aprovada",
  NAO_APLICADO: "Aprovada, mas não aplicada",
  REJEITADO: "Rejeitada",
  VETADO: "Vetada",
  RETIRADO: "Retirada",
};

export const ideologyLabel: Record<string, string> = {
  NACIONALISMO: "Nacionalismo",
  LIBERALISMO: "Liberalismo",
  CONSERVADORISMO: "Conservadorismo",
  SOCIALISMO: "Socialismo",
  COMUNISMO: "Comunismo",
  ANARQUISMO: "Anarquismo",
  VERDE: "Verde",
  POPULISMO: "Populismo",
  TECNOCRACIA: "Tecnocracia",
  TEOCRACIA: "Teocracia",
  MONARQUISMO: "Monarquismo",
};

/** Recursos da lei de imposto: os tipos de fábrica, ou todos de uma vez. */
export const TAX_RESOURCES = ["TODOS", "COURO", "TRM", "PETROLEO", "OURO", "DIAMANTE"] as const;

/**
 * Cores dos partidos (Direção visual da política): uma escada de luminosidade,
 * não só de matiz. O partido do jogador fica com o menta do destaque.
 */
export const OWN_PARTY_COLOR = "#7ed6b2";
const PARTY_COLORS = ["#ecd58a", "#7cb0ee", "#d0739a", "#e8a36b", "#b8a6e6", "#a7c77a"];
export const VACANT_COLOR = "#6f8590";

/**
 * Cor de cada partido, estável dentro da mesma lista: o do jogador em menta e
 * os demais na ordem dos ids.
 */
export function partyColors(partyIds: string[], ownPartyId: string | null | undefined): Map<string, string> {
  const colors = new Map<string, string>();
  [...new Set(partyIds)]
    .filter((id) => id !== ownPartyId)
    .sort()
    .forEach((id, index) => colors.set(id, PARTY_COLORS[index % PARTY_COLORS.length]));
  if (ownPartyId) {
    colors.set(ownPartyId, OWN_PARTY_COLOR);
  }
  return colors;
}
