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

export type InboxMessage = {
  id: string;
  from: Person;
  to: Person;
  /** Nome do país da mensagem de Estado; nulo na mensagem privada. */
  stateCountry: string | null;
  body: string;
  sentAt: string;
  unread: boolean;
};

export type InboxView = {
  unread: number;
  nextSendAt: string | null;
  /** Só para o Ministro do Interior. */
  stateMessage: { countryId: string; countryName: string; nextAt: string | null } | null;
  contacts: Array<{ accountId: string; name: string; countryName: string | null }>;
  messages: InboxMessage[];
};

export type InboxResult = { commandId: string; status: CommandStatus; inbox: InboxView };
