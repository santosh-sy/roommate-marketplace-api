import { act, cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import type { AuthResponse } from "@/lib/auth";

const authMocks = vi.hoisted(() => ({
  login: vi.fn(),
  register: vi.fn(),
  restoreSession: vi.fn(),
}));
const profileMocks = vi.hoisted(() => ({
  getMyProfile: vi.fn(),
  updateMyProfile: vi.fn(),
}));

vi.mock("@/lib/auth", async () => ({
  ...(await vi.importActual<typeof import("@/lib/auth")>("@/lib/auth")),
  login: authMocks.login,
  register: authMocks.register,
  restoreSession: authMocks.restoreSession,
}));
vi.mock("@/lib/profile", () => profileMocks);
vi.mock("@/components/roommate-profiles", () => ({
  RoommateProfiles: () => <><h1>Find people with compatible preferences.</h1><button disabled>Connections unavailable</button></>,
}));
vi.mock("@/components/roommate-groups", () => ({
  RoommateGroups: () => <h1>My roommate groups</h1>,
}));
vi.mock("@/components/landlord-overview", () => ({
  LandlordOverview: ({ onNavigate }: { onNavigate: (view: string) => void }) => <>
    <h1>Landlord overview</h1>
    <button onClick={() => onNavigate("listings")}>Manage listings</button>
  </>,
}));
vi.mock("@/components/owner-listings", () => ({
  OwnerListings: () => <h1>My listings</h1>,
}));
vi.mock("@/components/property-management", () => ({
  PropertyManagement: () => <h1>Properties & units</h1>,
}));
vi.mock("@/components/conversations", () => ({
  ConversationsView: () => <h1>Messages</h1>,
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

const landlord: AuthResponse = {
  ...authenticated,
  user: { ...authenticated.user, id: 8, firstName: "Morgan", email: "morgan@example.com", userType: "LANDLORD" },
};

beforeEach(() => {
  window.history.replaceState({}, "", "/");
  authMocks.login.mockReset();
  authMocks.register.mockReset();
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
  it("creates a landlord account from signup and opens the landlord workspace", async () => {
    authMocks.restoreSession.mockResolvedValue({ status: "anonymous" });
    authMocks.register.mockResolvedValue(landlord);
    render(<HomePage />);
    fireEvent.click(await screen.findByRole("tab", { name: "Create account" }));
    fireEvent.change(screen.getByLabelText("I am a"), { target: { value: "LANDLORD" } });
    expect(screen.queryByLabelText("University")).not.toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("First name"), { target: { value: "Morgan" } });
    fireEvent.change(screen.getByLabelText("Last name"), { target: { value: "Lee" } });
    fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "morgan@example.com" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "LongPassword123!" } });
    fireEvent.change(screen.getByLabelText("Confirm password"), { target: { value: "LongPassword123!" } });
    fireEvent.submit(screen.getByRole("button", { name: "Create account" }).closest("form")!);

    await waitFor(() => expect(authMocks.register).toHaveBeenCalledWith({
      firstName: "Morgan", lastName: "Lee", email: "morgan@example.com", password: "LongPassword123!",
      universityName: undefined, userType: "LANDLORD",
    }));
    expect(await screen.findByRole("heading", { name: "Landlord overview" })).toBeInTheDocument();
  });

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

  it("keeps students out of the landlord properties view even with a direct URL", async () => {
    window.history.replaceState({}, "", "/?view=properties");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);

    expect(await screen.findByRole("heading", { name: "Good morning, Jordan." })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "My listings" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Properties" })).not.toBeInTheDocument();
    await waitFor(() => expect(window.location.search).toBe("?view=overview"));
  });

  it("opens landlord overview and follows its listing action to the listings screen", async () => {
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: landlord });
    render(<HomePage />);

    expect(await screen.findByRole("heading", { name: "Landlord overview" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Roommates" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Manage listings" }));
    expect(await screen.findByRole("heading", { name: "My listings" })).toBeInTheDocument();
    expect(window.location.search).toBe("?view=listings");
    fireEvent.click(screen.getByRole("button", { name: "Cribby overview" }));
    expect(await screen.findByRole("heading", { name: "Landlord overview" })).toBeInTheDocument();
    expect(window.location.search).toBe("?view=overview");
  });

  it("redirects a landlord away from the student home search URL", async () => {
    window.history.replaceState({}, "", "/?view=homes");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: landlord });
    render(<HomePage />);

    expect(await screen.findByRole("heading", { name: "Landlord overview" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Find your next home." })).not.toBeInTheDocument();
    await waitFor(() => expect(window.location.search).toBe("?view=overview"));
  });

  it("switches landlord pages through navigation and browser history", async () => {
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: landlord });
    render(<HomePage />);
    await screen.findByRole("heading", { name: "Landlord overview" });

    fireEvent.click(screen.getByRole("button", { name: "Manage listings" }));
    expect(await screen.findByRole("heading", { name: "My listings" })).toBeInTheDocument();
    fireEvent.click(within(screen.getByRole("navigation", { name: "Workspace navigation" })).getByRole("button", { name: "Overview" }));
    expect(await screen.findByRole("heading", { name: "Landlord overview" })).toBeInTheDocument();

    act(() => {
      window.history.replaceState({}, "", "/?view=listings");
      window.dispatchEvent(new PopStateEvent("popstate"));
    });
    expect(await screen.findByRole("heading", { name: "My listings" })).toBeInTheDocument();
  });

  it("opens student roommate sections and keeps landlord controls absent", async () => {
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);
    await screen.findByRole("heading", { name: "Good morning, Jordan." });

    fireEvent.click(screen.getByRole("button", { name: "Open roommates" }));
    expect(await screen.findByRole("heading", { name: "Find people with compatible preferences." })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Groups & invitations" }));
    expect(await screen.findByRole("heading", { name: "My roommate groups" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "My listings" })).not.toBeInTheDocument();
  });

  it("opens landlord profile and settings, then applies and saves a theme choice", async () => {
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: landlord });
    render(<HomePage />);
    await screen.findByRole("heading", { name: "Landlord overview" });
    const navigation = screen.getByRole("navigation", { name: "Workspace navigation" });

    fireEvent.click(within(navigation).getByRole("button", { name: "Profile" }));
    expect(await screen.findByRole("heading", { name: "Your profile." })).toBeInTheDocument();
    fireEvent.click(within(navigation).getByRole("button", { name: "Settings" }));
    expect(await screen.findByRole("heading", { name: "Make Cribby yours." })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Dark/ }));
    await waitFor(() => expect(localStorage.getItem("cribby.theme")).toBe("dark"));
    expect(document.documentElement).toHaveClass("dark");
  });
});
