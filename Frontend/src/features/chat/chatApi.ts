import type { ApiClient } from "../../lib/apiClient";
import { newId } from "../../lib/realtimeClient";
import type { ChatResult, ChatView, InboxResult, InboxView } from "./types";

const country = (w: string, c: string) => `/api/v1/worlds/${encodeURIComponent(w)}/countries/${encodeURIComponent(c)}`;
const command = (body: Record<string, unknown> = {}) => ({ commandId: newId(), ...body });

export const getChat = (api: ApiClient, w: string, c: string) => api.get<ChatView>(`${country(w, c)}/chat`);
export const postChat = (api: ApiClient, w: string, c: string, body: string) =>
  api.post<ChatResult>(`${country(w, c)}/chat`, command({ body }));
export const reportChat = (api: ApiClient, w: string, c: string, messageId: string) =>
  api.post<ChatResult>(`${country(w, c)}/chat/${encodeURIComponent(messageId)}/report`, command());
export const removeChat = (api: ApiClient, w: string, c: string, messageId: string) =>
  api.post<ChatResult>(`${country(w, c)}/chat/${encodeURIComponent(messageId)}/remove`, command());
export const announce = (api: ApiClient, w: string, c: string, text: string) =>
  api.post<ChatResult>(`${country(w, c)}/announcement`, command({ text }));

const world = (w: string) => `/api/v1/worlds/${encodeURIComponent(w)}`;
export const getInbox = (api: ApiClient, w: string) => api.get<InboxView>(`${world(w)}/messages`);
export const sendMessage = (api: ApiClient, w: string, toAccountId: string, body: string) =>
  api.post<InboxResult>(`${world(w)}/messages`, command({ toAccountId, body }));
export const readMessages = (api: ApiClient, w: string) =>
  api.post<InboxResult>(`${world(w)}/messages/read`, command());
export const sendStateMessage = (api: ApiClient, w: string, c: string, body: string) =>
  api.post<InboxResult>(`${country(w, c)}/state-message`, command({ body }));
