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
};

export type FoundPlayer = { accountId: string; name: string; level: number; citizenship: ProfilePlace };
