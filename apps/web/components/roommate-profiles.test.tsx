import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
const mocks = vi.hoisted(() => ({ getMyRoommateProfile: vi.fn(), discoverRoommates: vi.fn(), updateMyRoommateProfile: vi.fn(), setRoommateProfileVisibility: vi.fn(), getPublicRoommateProfile: vi.fn() }));
const messaging = vi.hoisted(() => ({ startRoommateConversation: vi.fn() }));
vi.mock("@/lib/social", async () => ({ ...(await vi.importActual<typeof import("@/lib/social")>("@/lib/social")), ...messaging }));
vi.mock("@/lib/roommates", async () => ({ ...(await vi.importActual<typeof import("@/lib/roommates")>("@/lib/roommates")), ...mocks }));
import { RoommateProfiles } from "./roommate-profiles";

const profile = { userId: 1, displayName: "Taylor Student", profilePhotoUrl: null, bio: "Quiet graduate student", preferredCity: "Columbus", preferredUniversity: "OSU", budgetMin: 700, budgetMax: 1000, preferredMoveInDate: "2027-08-01", preferredRoomType: "PRIVATE_ROOM", cleanlinessPreference: "VERY_TIDY", sleepSchedule: "EARLY_BIRD", socialPreference: "BALANCED", guestPreference: "OCCASIONAL", smokingPreference: "NON_SMOKING", petPreference: "PET_FRIENDLY", visible: false, updatedAt: "2026-10-25T00:00:00Z" };

describe("roommate profiles", () => {
  beforeEach(() => { sessionStorage.clear(); window.history.replaceState({}, "", "/?view=roommates"); mocks.getMyRoommateProfile.mockResolvedValue(profile); mocks.discoverRoommates.mockResolvedValue({ content: [], page: 0, size: 12, totalElements: 0, totalPages: 0, last: true }); mocks.updateMyRoommateProfile.mockResolvedValue({ ...profile, displayName: "Taylor Updated" }); });
  afterEach(() => { cleanup(); vi.clearAllMocks(); });
  it("loads the private owner profile and truthful empty discovery", async () => { render(<RoommateProfiles/>); expect(await screen.findByText("Taylor Student")).toBeInTheDocument(); expect(screen.getByText(/Private — only you/)).toBeInTheDocument(); expect(screen.getByText("No visible roommate profiles found")).toBeInTheDocument(); });
  it("edits and persists preferences", async () => { render(<RoommateProfiles/>); fireEvent.click(await screen.findByRole("button", { name: "Edit my profile" })); fireEvent.change(screen.getByLabelText("Public display name"), { target: { value: "Taylor Updated" } }); fireEvent.click(screen.getByRole("button", { name: "Save preferences" })); await waitFor(() => expect(mocks.updateMyRoommateProfile).toHaveBeenCalledWith(expect.objectContaining({ displayName: "Taylor Updated", budgetMin: 700, cleanlinessPreference: "VERY_TIDY" }))); expect(await screen.findByText("Taylor Updated")).toBeInTheDocument(); });
  it("opens a roommate conversation from discovery", async () => {
    mocks.discoverRoommates.mockResolvedValue({ content: [{ ...profile, userId: 2, displayName: "Jordan", visible: true }], page: 0, size: 12, totalElements: 1, totalPages: 1, last: true });
    messaging.startRoommateConversation.mockResolvedValue({ conversationId: 42 });
    render(<RoommateProfiles />);
    fireEvent.click(await screen.findByRole("button", { name: "Message roommate" }));
    await waitFor(() => expect(messaging.startRoommateConversation).toHaveBeenCalledWith(2));
    await waitFor(() => expect(sessionStorage.getItem("cribby.openConversation")).toBe("42"));
    expect(window.location.search).toContain("view=messages");
  });
  it("opens a demo if the roommate conversation API fails", async () => {
    const other = { ...profile, userId: 2, displayName: "Jordan", visible: true };
    mocks.discoverRoommates.mockResolvedValue({ content: [other], page: 0, size: 12, totalElements: 1, totalPages: 1, last: true });
    messaging.startRoommateConversation.mockRejectedValue(new Error("API unavailable"));
    render(<RoommateProfiles />);
    fireEvent.click(await screen.findByRole("button", { name: "Message roommate" }));
    await waitFor(() => expect(JSON.parse(sessionStorage.getItem("cribby.demoConversation") || "null")).toEqual({ userId: 2, name: "Jordan", ownerId: 1 }));
    expect(window.location.search).toContain("view=messages");
  });
  it("returns to discovery from a roommate profile", async () => {
    const other = { ...profile, userId: 2, displayName: "Jordan", visible: true };
    mocks.discoverRoommates.mockResolvedValue({ content: [other], page: 0, size: 12, totalElements: 1, totalPages: 1, last: true });
    mocks.getPublicRoommateProfile.mockResolvedValue(other);
    render(<RoommateProfiles />);
    fireEvent.click(await screen.findByRole("button", { name: "View profile" }));
    fireEvent.click(await screen.findByRole("button", { name: "Back to discovery" }));
    expect(await screen.findByRole("button", { name: "View profile" })).toBeInTheDocument();
  });
  it("opens a demo from the full profile", async () => {
    const other = { ...profile, userId: 2, displayName: "Jordan", visible: true };
    mocks.discoverRoommates.mockResolvedValue({ content: [other], page: 0, size: 12, totalElements: 1, totalPages: 1, last: true });
    mocks.getPublicRoommateProfile.mockResolvedValue(other);
    messaging.startRoommateConversation.mockRejectedValue(new Error("API unavailable"));
    render(<RoommateProfiles />);
    fireEvent.click(await screen.findByRole("button", { name: "View profile" }));
    fireEvent.click(await screen.findByRole("button", { name: "Message roommate" }));
    await waitFor(() => expect(JSON.parse(sessionStorage.getItem("cribby.demoConversation") || "null")).toMatchObject({ userId: 2, ownerId: 1 }));
  });
  it("shows API failures without false success", async () => { mocks.getMyRoommateProfile.mockRejectedValue(new Error("Service unavailable")); render(<RoommateProfiles/>); expect(await screen.findByRole("alert")).toHaveTextContent("Service unavailable"); expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument(); });
});
