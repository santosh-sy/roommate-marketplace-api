import { beforeEach, describe, expect, it, vi } from "vitest";
import { discoverRoommates, setRoommateProfileVisibility, updateMyRoommateProfile } from "./roommates";

describe("roommate profile client", () => {
  beforeEach(() => { sessionStorage.setItem("cribby.auth", JSON.stringify({ accessToken: "access", refreshToken: "refresh", user: { id: 1 } })); vi.stubGlobal("fetch", vi.fn()); });
  it("persists a complete preference payload", async () => {
    vi.mocked(fetch).mockResolvedValue(new Response(JSON.stringify({ userId: 1 }), { status: 200, headers: { "Content-Type": "application/json" } }));
    const payload = { displayName: "Taylor", profilePhotoUrl: null, bio: null, preferredCity: "Columbus", preferredUniversity: null, budgetMin: 700, budgetMax: 1000, preferredMoveInDate: null, preferredRoomType: null, cleanlinessPreference: null, sleepSchedule: null, socialPreference: null, guestPreference: null, smokingPreference: null, petPreference: null };
    await updateMyRoommateProfile(payload);
    expect(fetch).toHaveBeenCalledWith(expect.stringContaining("/api/roommate-profiles/me"), expect.objectContaining({ method: "PUT", body: JSON.stringify(payload) }));
  });
  it("updates visibility through the owner endpoint", async () => {
    vi.mocked(fetch).mockResolvedValue(new Response(JSON.stringify({ visible: true }), { status: 200, headers: { "Content-Type": "application/json" } }));
    await setRoommateProfileVisibility(true);
    expect(fetch).toHaveBeenCalledWith(expect.stringContaining("/api/roommate-profiles/me/visibility"), expect.objectContaining({ method: "PATCH", body: JSON.stringify({ visible: true }) }));
  });
  it("serializes discovery filters and pagination", async () => {
    vi.mocked(fetch).mockResolvedValue(new Response(JSON.stringify({ content: [] }), { status: 200, headers: { "Content-Type": "application/json" } }));
    await discoverRoommates({ city: "Columbus", budgetMin: 700, page: 2, size: 12 });
    expect(fetch).toHaveBeenCalledWith(expect.stringMatching(/roommate-profiles\?(.+&)*city=Columbus/), expect.anything());
    expect(fetch).toHaveBeenCalledWith(expect.stringContaining("page=2"), expect.anything());
  });
});
