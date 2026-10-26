import { authenticatedRequest } from "./auth";

export type GroupRole = "OWNER" | "MEMBER";
export type GroupMember = { userId: number; displayName: string; profilePhotoUrl: string | null; role: GroupRole; joinedAt: string };
export type RoommateGroup = { id: number; name: string; description: string | null; ownerId: number; preferredCity: string | null; preferredUniversity: string | null; budgetMin: number | null; budgetMax: number | null; targetMoveInDate: string | null; preferredRoomType: string | null; members: GroupMember[]; createdAt: string; updatedAt: string };
export type GroupPayload = Pick<RoommateGroup, "name" | "description" | "preferredCity" | "preferredUniversity" | "budgetMin" | "budgetMax" | "targetMoveInDate" | "preferredRoomType">;
export type GroupInvitation = { id: number; groupId: number; groupName: string; inviterId: number; inviterDisplayName: string; inviteeId: number; inviteeDisplayName: string; status: "PENDING" | "ACCEPTED" | "DECLINED" | "CANCELLED"; createdAt: string; updatedAt: string };

export const getMyGroups = (signal?: AbortSignal) => authenticatedRequest<RoommateGroup[]>("/api/roommate-groups", { signal });
export const getGroup = (id: number, signal?: AbortSignal) => authenticatedRequest<RoommateGroup>(`/api/roommate-groups/${id}`, { signal });
export const createGroup = (payload: GroupPayload) => authenticatedRequest<RoommateGroup>("/api/roommate-groups", { method: "POST", body: JSON.stringify(payload) });
export const updateGroup = (id: number, payload: GroupPayload) => authenticatedRequest<RoommateGroup>(`/api/roommate-groups/${id}`, { method: "PUT", body: JSON.stringify(payload) });
export const leaveGroup = (id: number) => authenticatedRequest<void>(`/api/roommate-groups/${id}/members/me`, { method: "DELETE" });
export const transferGroupOwnership = (id: number, newOwnerUserId: number) => authenticatedRequest<RoommateGroup>(`/api/roommate-groups/${id}/transfer-ownership`, { method: "POST", body: JSON.stringify({ newOwnerUserId }) });
export const inviteToGroup = (id: number, inviteeUserId: number) => authenticatedRequest<GroupInvitation>(`/api/roommate-groups/${id}/invitations`, { method: "POST", body: JSON.stringify({ inviteeUserId }) });
export const getGroupInvitations = (id: number) => authenticatedRequest<GroupInvitation[]>(`/api/roommate-groups/${id}/invitations`);
export const getReceivedInvitations = (signal?: AbortSignal) => authenticatedRequest<GroupInvitation[]>("/api/roommate-groups/invitations/received", { signal });
export const acceptInvitation = (id: number) => authenticatedRequest<GroupInvitation>(`/api/roommate-groups/invitations/${id}/accept`, { method: "POST" });
export const declineInvitation = (id: number) => authenticatedRequest<GroupInvitation>(`/api/roommate-groups/invitations/${id}/decline`, { method: "POST" });
export const cancelInvitation = (id: number) => authenticatedRequest<GroupInvitation>(`/api/roommate-groups/invitations/${id}/cancel`, { method: "POST" });
