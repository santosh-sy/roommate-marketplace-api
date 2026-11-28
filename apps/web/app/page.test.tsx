import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import type { AuthResponse } from "@/lib/auth";

const authMocks = vi.hoisted(() => ({
  login: vi.fn(),
  restoreSession: vi.fn(),
}));
const profileMocks = vi.hoisted(() => ({
  getMyProfile: vi.fn(),
  updateMyProfile: vi.fn(),
}));

vi.mock("@/lib/auth", async () => ({
  ...(await vi.importActual<typeof import("@/lib/auth")>("@/lib/auth")),
  login: authMocks.login,
  restoreSession: authMocks.restoreSession,
}));
vi.mock("@/lib/profile", () => profileMocks);
vi.mock("@/components/roommate-profiles", () => ({
  RoommateProfiles: () => <><h1>Find people with compatible preferences.</h1><button disabled>Connections unavailable</button></>,
}));
vi.mock("@/components/roommate-groups", () => ({
  RoommateGroups: () => <h1>My roommate groups</h1>,
}));
vi.mock("@/components/messages", () => ({
  Messages: () => <h1>Messages</h1>,
}));

import HomePage from "./page";

const authenticated: AuthResponse = {
  accessToken: "test-access-token",
  refreshToken: "test-refresh-token",
  tokenType: "Bearer",
  accessTokenExpiresIn: 900,
  user: {
    id: 7,
    firstName: "Jordan",
    lastName: "Lee",
    email: "jordan@example.edu",
    userType: "STUDENT",
    verificationBadges: [],
  },
};

beforeEach(() => {
  window.history.replaceState({}, "", "/");
  authMocks.login.mockReset();
  authMocks.restoreSession.mockReset();
  profileMocks.getMyProfile.mockReset();
  profileMocks.updateMyProfile.mockReset();
  profileMocks.getMyProfile.mockResolvedValue(authenticated.user);
});

describe("persistent profile workflow", () => {
  function openProfile() {
    window.history.replaceState({}, "", "/?view=profile");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    return render(<HomePage />);
  }

  it("revalidates and renders the server profile without an identity-verification claim", async () => {
    profileMocks.getMyProfile.mockResolvedValue({ ...authenticated.user, phoneNumber: "+1 614 555 0100", bio: "Quiet graduate student" });
    openProfile();

    expect(await screen.findByText("+1 614 555 0100")).toBeInTheDocument();
    expect(screen.getByText("Quiet graduate student")).toBeInTheDocument();
    expect(screen.getByText("No identity verification badges")).toBeInTheDocument();
    expect(screen.queryByText("Authenticated account")).not.toBeInTheDocument();
  });

  it("submits controlled supported fields and displays only the server response", async () => {
    const updated = { ...authenticated.user, firstName: "Jordyn", universityName: "Ohio State", bio: "Server-confirmed bio", gender: "Nonbinary" };
    profileMocks.updateMyProfile.mockResolvedValue(updated);
    openProfile();
    await screen.findByText("No identity verification badges");

    fireEvent.click(screen.getByRole("button", { name: "Edit profile" }));
    fireEvent.change(screen.getByLabelText("First name *"), { target: { value: "Jordyn" } });
    fireEvent.change(screen.getByLabelText("University name (optional)"), { target: { value: "Ohio State" } });
    fireEvent.change(screen.getByLabelText("About you (optional)"), { target: { value: "Client draft" } });
    fireEvent.change(screen.getByLabelText("Gender (optional)"), { target: { value: "Nonbinary" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));

    await waitFor(() => expect(profileMocks.updateMyProfile).toHaveBeenCalledWith({
      firstName: "Jordyn",
      lastName: "Lee",
      phoneNumber: "",
      universityName: "Ohio State",
      bio: "Client draft",
      gender: "Nonbinary",
    }));
    expect(await screen.findByRole("heading", { name: "Jordyn Lee" })).toBeInTheDocument();
    expect(screen.getByText("Server-confirmed bio")).toBeInTheDocument();
    expect(window.location.search).toBe("?view=profile");
  });

  it("sends an explicit empty phone number so the server can clear it", async () => {
    profileMocks.getMyProfile.mockResolvedValue({ ...authenticated.user, phoneNumber: "+1 614 555 0100" });
    profileMocks.updateMyProfile.mockResolvedValue({ ...authenticated.user, phoneNumber: null });
    openProfile();
    await screen.findByText("+1 614 555 0100");
    fireEvent.click(screen.getByRole("button", { name: "Edit profile" }));
    fireEvent.change(screen.getByLabelText("Phone number (optional)"), { target: { value: "" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));
    await waitFor(() => expect(profileMocks.updateMyProfile).toHaveBeenCalledWith(expect.objectContaining({ phoneNumber: "" })));
  });

  it("preserves values and shows validation or backend failures without fake success", async () => {
    profileMocks.updateMyProfile.mockRejectedValue(new Error("firstName: size must be between 2 and 100"));
    openProfile();
    await screen.findByText("No identity verification badges");
    fireEvent.click(screen.getByRole("button", { name: "Edit profile" }));

    fireEvent.change(screen.getByLabelText("First name *"), { target: { value: "J" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));
    expect(await screen.findByText("First name must be between 2 and 100 characters.")).toBeInTheDocument();
    expect(profileMocks.updateMyProfile).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText("First name *"), { target: { value: "Jordyn" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("firstName: size must be between 2 and 100");
    expect(screen.getByLabelText("First name *")).toHaveValue("Jordyn");
    expect(screen.getByRole("button", { name: "Save changes" })).toBeInTheDocument();
  });

  it("prevents duplicate submissions while a save is pending", async () => {
    let resolveUpdate!: (value: typeof authenticated.user) => void;
    profileMocks.updateMyProfile.mockReturnValue(new Promise((resolve) => { resolveUpdate = resolve; }));
    openProfile();
    await screen.findByText("No identity verification badges");
    fireEvent.click(screen.getByRole("button", { name: "Edit profile" }));
    const save = screen.getByRole("button", { name: "Save changes" });
    fireEvent.click(save);
    fireEvent.click(save);

    expect(profileMocks.updateMyProfile).toHaveBeenCalledTimes(1);
    expect(await screen.findByRole("button", { name: "Saving…" })).toBeDisabled();
    resolveUpdate(authenticated.user);
    expect(await screen.findByRole("button", { name: "Edit profile" })).toBeInTheDocument();
  });

  it("shows a recoverable profile load error and retries without changing the URL", async () => {
    profileMocks.getMyProfile.mockRejectedValueOnce(new Error("Cribby cannot reach the API right now."));
    openProfile();
    expect(await screen.findByRole("alert")).toHaveTextContent("Cribby cannot reach the API right now.");
    expect(window.location.search).toBe("?view=profile");

    profileMocks.getMyProfile.mockResolvedValueOnce({ ...authenticated.user, bio: "Recovered profile" });
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("Recovered profile")).toBeInTheDocument();
    expect(window.location.search).toBe("?view=profile");
  });
});

afterEach(cleanup);

describe("URL-driven workspace navigation", () => {
  it("does not expose manager identity or fake roommate mutations", async () => {
    window.history.replaceState({}, "", "/?view=roommates");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);
    expect(await screen.findByRole("heading", { name: "Find people with compatible preferences." })).toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: "Connections unavailable" })[0]).toBeDisabled();
    expect(screen.queryByText(/verified manager/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/property manager workspace/i)).not.toBeInTheDocument();

    act(() => {
      window.history.pushState({}, "", "/?view=messages");
      window.dispatchEvent(new PopStateEvent("popstate"));
    });
    expect(await screen.findByRole("heading", { name: "Messages" })).toBeInTheDocument();
  });

  it("restores the requested view without resetting it during session restoration", async () => {
    window.history.replaceState({}, "", "/?campaign=fall&view=messages");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });

    render(<HomePage />);

    expect(window.location.search).toBe("?campaign=fall&view=messages");
    expect(await screen.findByRole("heading", { name: "Messages" })).toBeInTheDocument();
    expect(window.location.search).toBe("?campaign=fall&view=messages");
  });

  it("keeps the requested view during a recoverable authentication outage", async () => {
    window.history.replaceState({}, "", "/?source=manual&view=roommates");
    authMocks.restoreSession.mockResolvedValue({
      status: "recoverable-error",
      message: "Cribby cannot reach the API right now.",
    });

    render(<HomePage />);

    expect(await screen.findByRole("heading", { name: "We could not restore your session." }))
      .toBeInTheDocument();
    expect(window.location.search).toBe("?source=manual&view=roommates");
  });

  it("opens the originally requested valid view after login", async () => {
    window.history.replaceState({}, "", "/?view=messages");
    authMocks.restoreSession.mockResolvedValue({ status: "anonymous" });
    authMocks.login.mockResolvedValue(authenticated);
    render(<HomePage />);

    fireEvent.change(await screen.findByLabelText("Email address"), { target: { value: "jordan@example.edu" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "valid-password" } });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByRole("heading", { name: "Messages" })).toBeInTheDocument();
    expect(window.location.search).toBe("?view=messages");
  });

  it("updates the URL when navigating and responds to browser history", async () => {
    window.history.replaceState({}, "", "/?campaign=fall&view=overview");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);
    await screen.findByRole("heading", { name: "Good morning, Jordan." });

    fireEvent.click(screen.getByRole("button", { name: "Explore homes" }));
    expect(await screen.findByRole("heading", { name: "Find your next home." })).toBeInTheDocument();
    expect(window.location.search).toBe("?campaign=fall&view=homes");

    act(() => {
      window.history.replaceState({}, "", "/?campaign=fall&view=messages");
      window.dispatchEvent(new PopStateEvent("popstate"));
    });

    expect(await screen.findByRole("heading", { name: "Messages" })).toBeInTheDocument();
    expect(window.location.search).toBe("?campaign=fall&view=messages");
  });

  it("falls back to overview for unsupported manager-only URL views", async () => {
    window.history.replaceState({}, "", "/?view=inquiries");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);

    await waitFor(() => expect(screen.getByRole("heading", { name: "Good morning, Jordan." }))
      .toBeInTheDocument());
    expect(screen.queryByRole("heading", { name: "Qualified renter groups." })).not.toBeInTheDocument();
  });
});
