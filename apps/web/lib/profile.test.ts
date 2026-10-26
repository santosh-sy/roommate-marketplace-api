import { beforeEach, describe, expect, it, vi } from "vitest";

import { authTestSupport, logout, type AuthResponse, type CribbyUser } from "./auth";
import { getMyProfile, updateMyProfile } from "./profile";

const user: CribbyUser = {
  id: 7,
  firstName: "Jordan",
  lastName: "Lee",
  email: "jordan@example.edu",
  phoneNumber: null,
  universityName: "OSU",
  userType: "STUDENT",
  profilePhotoUrl: null,
  bio: null,
  gender: null,
  verificationBadges: [],
};

function auth(): AuthResponse {
  return { accessToken: "access-1", refreshToken: "refresh-1", tokenType: "Bearer", accessTokenExpiresIn: 900, user };
}

function jsonResponse(body: unknown, status = 200) {
  return new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

beforeEach(() => {
  authTestSupport.reset();
  sessionStorage.setItem("cribby.auth", JSON.stringify(auth()));
  vi.stubGlobal("fetch", vi.fn());
});

describe("profile API", () => {
  it("hydrates the current profile and synchronizes the session snapshot", async () => {
    const hydrated = { ...user, bio: "Quiet graduate student" };
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(hydrated));

    await expect(getMyProfile()).resolves.toEqual(hydrated);
    expect(fetch).toHaveBeenCalledWith("http://localhost:8080/api/users/me", expect.objectContaining({
      headers: expect.objectContaining({ Authorization: "Bearer access-1" }),
    }));
    expect(authTestSupport.getSession()?.user).toEqual(hydrated);
  });

  it("sends the exact supported update payload and trusts the server response", async () => {
    const payload = { firstName: "Jordan", lastName: "Lee", phoneNumber: "+1 614 555 0100", universityName: "Ohio State", bio: "Updated", gender: "Nonbinary" };
    const updated = { ...user, ...payload };
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(updated));

    await expect(updateMyProfile(payload)).resolves.toEqual(updated);
    expect(fetch).toHaveBeenCalledWith("http://localhost:8080/api/users/me/profile", expect.objectContaining({
      method: "PUT",
      body: JSON.stringify(payload),
      headers: expect.objectContaining({ Authorization: "Bearer access-1" }),
    }));
    expect(authTestSupport.getSession()?.user).toEqual(updated);
  });

  it("sends an empty phone value explicitly so it can be removed", async () => {
    const payload = { firstName: "Jordan", lastName: "Lee", phoneNumber: "" };
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse({ ...user, phoneNumber: null }));
    await updateMyProfile(payload);
    expect(fetch).toHaveBeenCalledWith("http://localhost:8080/api/users/me/profile", expect.objectContaining({ body: JSON.stringify(payload) }));
  });

  it("retains refresh and retry behavior for profile requests", async () => {
    const rotated = { ...auth(), accessToken: "access-2", refreshToken: "refresh-2" };
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ message: "expired" }, 401))
      .mockResolvedValueOnce(jsonResponse(rotated))
      .mockResolvedValueOnce(jsonResponse(user));

    await expect(getMyProfile()).resolves.toEqual(user);
    expect(vi.mocked(fetch)).toHaveBeenCalledTimes(3);
    expect(authTestSupport.getSession()?.accessToken).toBe("access-2");
  });

  it("does not synchronize a response that completes after logout", async () => {
    let resolveBody!: (value: CribbyUser) => void;
    const body = new Promise<CribbyUser>((resolve) => { resolveBody = resolve; });
    vi.mocked(fetch)
      .mockResolvedValueOnce({ ok: true, status: 200, json: () => body } as Response)
      .mockResolvedValueOnce(jsonResponse(null, 204));

    const loading = getMyProfile();
    await vi.waitFor(() => expect(fetch).toHaveBeenCalledTimes(1));
    const signingOut = logout();
    resolveBody({ ...user, firstName: "Stale" });

    await expect(loading).rejects.toMatchObject({ status: 401 });
    await signingOut;
    expect(authTestSupport.getSession()).toBeNull();
  });
});
