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
  /** Aviso do admin para todos os jogadores do mundo (painel, Docs/06, seção 8.3). */
  notice?: { text: string; at: string } | null;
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

export type Place = { id: string; name: string };

export type SkillName = "QUARTEL" | "TECNICAS_DE_GUERRA" | "CIENTISTA" | "SUPRIMENTO";
export type PlayerClassName = "MILITAR" | "BUROCRACIA" | "ACADEMICO" | "REBELDE";

export type BadgeName =
  | "PRIMEIRO_PASSO"
  | "CIDADAO"
  | "TENENTE"
  | "MAJOR"
  | "CORONEL"
  | "IMPERADOR"
  | "EMPREENDEDOR"
  | "GIGANTE_INDUSTRIAL"
  | "OPERARIO"
  | "TRABALHADOR"
  | "MAQUINA_DE_PRODUCAO"
  | "RICO"
  | "BILIONARIO"
  | "MESTRE_DE_FABRICA"
  | "LENDA_INDUSTRIAL"
  | "MEMBRO_DO_GABINETE"
  | "CHEFE_DE_ESTADO"
  | "PRIMEIRA_VITORIA"
  | "GUERREIRO"
  | "COMANDANTE"
  | "ISYANCI";

export type BadgeCategory = "SOCIAL" | "ECONOMIA" | "POLITICA" | "GUERRA";

export type PassiveName = "PROPAGANDA" | "IMPOSTOS" | "VOO_RAPIDO" | "ARMAZEM_GRANDE";

/** Estado do próprio jogador (GET /worlds/{id}/me), já com HP, viagem e upgrade resolvidos no servidor. */
export type PlayerView = {
  worldId: string;
  accountId: string;
  name: string;
  level: number;
  xp: number;
  xpToNextLevel: number;
  hp: number;
  maxHp: number;
  /** HP a cada intervalo (índice de Saúde de onde o jogador está); nextAt/fullAt nulos com HP cheio. */
  regen: { perTick: number; tickSeconds: number; nextAt: string | null; fullAt: string | null };
  money: number;
  diamonds: number;
  pills: number;
  pillReadyAt: string | null;
  citizenship: Place;
  location: Place;
  travel: { to: Place; arrivesAt: string } | null;
  job: { factoryId: string; type: string; province: Place } | null;
  warehouse: { couro: number; trm: number; petroleo: number; ouro: number; used: number; capacity: number };
  skills: {
    levels: Array<{ skill: SkillName; level: number; nextCost: number | null; nextSeconds: number | null }>;
    upgrade: { skill: SkillName; toLevel: number; endsAt: string } | null;
    passives: {
      points: number;
      used: number;
      values: Record<PassiveName, number>;
      max: Record<PassiveName, number>;
    };
    academic: { province: Place; educationIndex: string; reductionBp: number } | null;
    /** Classe: nula antes da primeira escolha; lockedUntil só enquanto a troca está travada. */
    playerClass: {
      current: PlayerClassName | null;
      chosenAt: string | null;
      lockedUntil: string | null;
      available: PlayerClassName[];
    };
  };
  /** Partido e cargo do jogador; nulo se não for membro. */
  party: { id: string; role: "LIDER" | "VICE" | "PORTA_VOZ" | "SECRETARIO" | "MEMBRO" } | null;
  /** Partido a que o jogador pediu entrada e ainda espera resposta. */
  partyRequestId: string | null;
  joinedAt: string;
  /** Reputação: soma da pontuação dos artigos pessoais. */
  reputation: number;
  /** Insígnias, da mais antiga à mais nova, e guerras vencidas. */
  honors: { badges: Array<{ badge: BadgeName; category: BadgeCategory; earnedAt: string }>; warWins: number };
};

export type AccountView = { id: string; name: string; activeWorldId: string | null };

/** Payload de WORLD_STATE no WebSocket. */
export type WorldSnapshot = { world: WorldView; map: WorldMapView };

/** "dia 3" sem temporada; "dia 3/45" com temporada. */
export function dayLabel(world: Pick<WorldView, "day" | "seasonDays">): string {
  return world.seasonDays == null ? `dia ${world.day}` : `dia ${world.day}/${world.seasonDays}`;
}
