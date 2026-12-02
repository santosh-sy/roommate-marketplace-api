import { authenticatedRequest } from "./auth";

export type Conversation = {
  conversationId: number;
  listing: { id: number; title: string; city: string | null; universityName: string | null } | null;
  otherParticipant: { id: number; displayName: string | null; profilePhotoUrl: string | null } | null;
  lastMessagePreview: string | null;
  lastUpdatedAt: string | null;
};
export type Message = { id: number; conversationId: number; senderId: number; content: string; read: boolean; createdAt: string };

export type ReportType = "USER" | "LISTING" | "MESSAGE";
export type ReportStatus = "OPEN" | "REVIEWED" | "RESOLVED" | "DISMISSED";
export type MyReport = {
  id: number; reportType: ReportType; status: ReportStatus; reportedUserId: number | null;
  reportedListingId: number | null; reason: string; createdAt: string; updatedAt: string;
};
export type AdminReport = {
  id: number; reportType: ReportType; status: ReportStatus; reason: string;
  reporter: { id: number; displayName: string | null; email: string } | null;
  reportedUser: { id: number; displayName: string | null; email: string } | null;
  reportedListing: { id: number; title: string; city: string | null; universityName: string | null } | null;
  createdAt: string; updatedAt: string;
};
export type UniversityDomain = { id: number; domain: string; universityName: string; active: boolean };

export const DEMO_CONVERSATION_KEY = "cribby.demoConversation";
export const OPEN_CONVERSATION_KEY = "cribby.openConversation";

const body = (value: unknown): RequestInit => ({ method: "POST", body: JSON.stringify(value) });

export const getConversations = (signal?: AbortSignal) => authenticatedRequest<Conversation[]>("/api/conversations/me", { signal });
export const startConversation = (listingId: number) => authenticatedRequest<Conversation>("/api/conversations", body({ listingId }));
export const startRoommateConversation = (userId: number) => authenticatedRequest<Conversation>("/api/conversations/roommate", body({ userId }));
export const getMessages = (conversationId: number, signal?: AbortSignal) => authenticatedRequest<Message[]>(`/api/conversations/${conversationId}/messages`, { signal });
export const sendMessage = (conversationId: number, content: string) => authenticatedRequest<Message>(`/api/conversations/${conversationId}/messages`, body({ content }));

export const createReport = (payload: { reportType: ReportType; reportedUserId?: number; reportedListingId?: number; reason: string }) =>
  authenticatedRequest<MyReport>("/api/reports", body(payload));
export const getMyReports = (signal?: AbortSignal) => authenticatedRequest<MyReport[]>("/api/reports/me", { signal });

export const getAdminReports = (status?: ReportStatus, signal?: AbortSignal) =>
  authenticatedRequest<AdminReport[]>(`/api/admin/reports${status ? `?status=${status}` : ""}`, { signal });
export const updateReportStatus = (id: number, status: ReportStatus) =>
  authenticatedRequest<AdminReport>(`/api/admin/reports/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }) });
export const getUniversityDomains = (signal?: AbortSignal) => authenticatedRequest<UniversityDomain[]>("/api/admin/university-domains", { signal });
export const createUniversityDomain = (domain: string, universityName: string) =>
  authenticatedRequest<UniversityDomain>("/api/admin/university-domains", body({ domain, universityName }));
export const setUniversityDomainActive = (id: number, active: boolean) =>
  authenticatedRequest<UniversityDomain>(`/api/admin/university-domains/${id}/active`, { method: "PATCH", body: JSON.stringify({ active }) });
