import { authenticatedRequest } from "@/lib/auth";

export type Conversation = {
  conversationId: number;
  listing: { id: number; title: string; city: string; universityName: string | null };
  otherParticipant: { id: number; displayName: string | null; profilePhotoUrl: string | null };
  lastMessagePreview: string | null;
  lastUpdatedAt: string | null;
};

export type ConversationMessage = {
  id: number;
  conversationId: number;
  senderId: number;
  content: string;
  read: boolean;
  createdAt: string;
};

export const getMyConversations = (signal?: AbortSignal) =>
  authenticatedRequest<Conversation[]>("/api/conversations/me", { signal });

export const startConversation = (listingId: number) =>
  authenticatedRequest<Conversation>("/api/conversations", {
    method: "POST",
    body: JSON.stringify({ listingId }),
  });

export const getConversationMessages = (conversationId: number, signal?: AbortSignal) =>
  authenticatedRequest<ConversationMessage[]>(`/api/conversations/${conversationId}/messages`, { signal });

export const sendConversationMessage = (conversationId: number, content: string) =>
  authenticatedRequest<ConversationMessage>(`/api/conversations/${conversationId}/messages`, {
    method: "POST",
    body: JSON.stringify({ content }),
  });
