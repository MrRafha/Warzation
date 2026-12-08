import type { BadgeCategory, BadgeName, PassiveName, PlayerClassName, SkillName } from "../world/types";

export type ProfilePlace = { id: string; name: string };

export type ProfileOffice = {
  kind: "CHEFE_DE_ESTADO" | "PRIMEIRO_MINISTRO" | "MINISTRO" | "GOVERNADOR" | "DEPUTADO";
  role: string | null;
  country: ProfilePlace | null;
  province: ProfilePlace | null;
};

/** GET /worlds/{id}/players/{accountId}: perfil público, sem saldo nem diamantes. */
export type PlayerProfileView = {
  accountId: string;
  name: string;
  self: boolean;
  playerClass: PlayerClassName | null;
  citizenship: ProfilePlace;
  location: ProfilePlace;
  rank: number;
  level: number;
  xp: number;
  xpToNextLevel: number;
  totalXp: number;
  offices: ProfileOffice[];
  party: { id: string; name: string; acronym: string; leader: boolean } | null;
  skills: Record<SkillName, number>;
  passives: Record<PassiveName, number>;
  academic: { province: ProfilePlace } | null;
  factories: number;
  reputation: number;
  joinedAt: string;
  war: { wins: number; losses: number; wars: number };
  badges: Array<{ badge: BadgeName; category: BadgeCategory; earnedAt: string }>;
  bio: string | null;
  /** Nome no Telegram, sem o @. */
  telegram: string | null;
  /** Sigla do partido antes do nome, se o jogador ligou a opção. */
  partyPrefix: string | null;
  showPartyPrefix: boolean;
  /** Coroa: monarca de um país em monarquia; days nulo se a coroação é antiga. */
  king: { country: ProfilePlace; days: number | null } | null;
  blockedByMe: boolean;
  articles: number;
  donated: number;
  recentDamage: number;
};

export type ProfileResult = { commandId: string; status: string; profile: PlayerProfileView };

export type HistoryKind = "XP" | "PARTIDOS" | "DOACOES" | "GUERRAS" | "ARTIGOS" | "FABRICAS";

export type XpLine = { source: string; amount: number; at: string };
export type PartyLine = { action: "FUNDOU" | "ENTROU" | "SAIU" | "EXPULSO"; party: ProfilePlace; at: string };
export type DonationLine = { province: ProfilePlace | null; money: number; resources: Record<string, number>; at: string };
export type WarLine = {
  warId: string;
  kind: string;
  attacker: ProfilePlace | null;
  defender: ProfilePlace | null;
  target: ProfilePlace | null;
  side: "ATAQUE" | "DEFESA";
  damage: number;
  hits: number;
  result: string | null;
  lastHitAt: string | null;
  closedAt: string | null;
};
export type ArticleLine = { id: string; title: string; score: number; createdAt: string };
export type FactoryLine = { id: string; type: string; level: number; province: ProfilePlace; createdAt: string };

export type HistoryView = {
  kind: HistoryKind;
  lines: Array<XpLine | PartyLine | DonationLine | WarLine | ArticleLine | FactoryLine>;
  total: number | null;
};

export type FoundPlayer = { accountId: string; name: string; level: number; citizenship: ProfilePlace };
