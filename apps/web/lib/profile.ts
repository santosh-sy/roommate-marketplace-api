import {
  ApiError,
  authenticatedRequest,
  synchronizeSessionUser,
  type CribbyUser,
} from "./auth";

export type UpdateProfilePayload = {
  firstName: string;
  lastName: string;
  phoneNumber?: string | null;
  universityName?: string;
  bio?: string;
  gender?: string;
};

async function requestAndSynchronize(
  path: string,
  options?: RequestInit,
): Promise<CribbyUser> {
  const user = await authenticatedRequest<CribbyUser>(path, options);
  if (!synchronizeSessionUser(user)) {
    throw new ApiError("Your session has ended. Please sign in again.", 401);
  }
  return user;
}

export function getMyProfile() {
  return requestAndSynchronize("/api/users/me");
}

export function updateMyProfile(payload: UpdateProfilePayload) {
  return requestAndSynchronize("/api/users/me/profile", {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}
