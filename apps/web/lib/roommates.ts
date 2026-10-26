import { authenticatedRequest, publicRequest } from "./auth";

export type RoommateProfile = {
  userId: number; displayName: string; profilePhotoUrl: string | null; bio: string | null;
  preferredCity: string | null; preferredUniversity: string | null;
  budgetMin: number | null; budgetMax: number | null; preferredMoveInDate: string | null;
  preferredRoomType: string | null; cleanlinessPreference: string | null;
  sleepSchedule: string | null; socialPreference: string | null; guestPreference: string | null;
  smokingPreference: string | null; petPreference: string | null; visible: boolean; updatedAt: string;
};
export type RoommateProfilePayload = Omit<RoommateProfile, "userId" | "visible" | "updatedAt">;
export type RoommatePage = { content: RoommateProfile[]; page: number; size: number; totalElements: number; totalPages: number; last: boolean };

export const getMyRoommateProfile = () => authenticatedRequest<RoommateProfile>("/api/roommate-profiles/me");
export const updateMyRoommateProfile = (payload: RoommateProfilePayload) => authenticatedRequest<RoommateProfile>("/api/roommate-profiles/me", { method: "PUT", body: JSON.stringify(payload) });
export const setRoommateProfileVisibility = (visible: boolean) => authenticatedRequest<RoommateProfile>("/api/roommate-profiles/me/visibility", { method: "PATCH", body: JSON.stringify({ visible }) });
export function discoverRoommates(query: { city?: string; university?: string; budgetMin?: number; budgetMax?: number; moveInBy?: string; page?: number; size?: number }, signal?: AbortSignal) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) if (value !== undefined && value !== "") params.set(key, String(value));
  return publicRequest<RoommatePage>(`/api/roommate-profiles?${params}`, { signal });
}
export const getPublicRoommateProfile = (userId: number, signal?: AbortSignal) => publicRequest<RoommateProfile>(`/api/roommate-profiles/${userId}`, { signal });
