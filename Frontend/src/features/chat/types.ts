import type { CommandStatus } from "../economy/types";
import type { Person } from "../politics/types";

/** Mensagem do chat do país; {@code reports} só vem para o governo. */
export type ChatMessage = {
  id: string;
  author: Person;
  body: string;
  postedAt: string;
  reports: number | null;
  reportedByMe: boolean;
};

export type ChatView = {
  countryId: string;
  announcement: { text: string; author: Person; at: string } | null;
  /** O jogador é do governo: apaga mensagens e escreve o anúncio. */
  moderator: boolean;
  /** Quando o jogador pode escrever de novo; nulo se já pode. */
  nextPostAt: string | null;
  messages: ChatMessage[];
};

export type ChatResult = { commandId: string; status: CommandStatus; chat: ChatView };
