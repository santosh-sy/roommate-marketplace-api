import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import type { AuthResponse } from "@/lib/auth";

const authMocks = vi.hoisted(() => ({
  login: vi.fn(),
  restoreSession: vi.fn(),
}));

vi.mock("@/lib/auth", async () => ({
  ...(await vi.importActual<typeof import("@/lib/auth")>("@/lib/auth")),
  login: authMocks.login,
  restoreSession: authMocks.restoreSession,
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
  },
};

beforeEach(() => {
  window.history.replaceState({}, "", "/");
  authMocks.login.mockReset();
  authMocks.restoreSession.mockReset();
});

afterEach(cleanup);

describe("URL-driven workspace navigation", () => {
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

    fireEvent.click(screen.getByRole("button", { name: "Explore matches" }));
    expect(await screen.findByRole("heading", { name: "Find your next home." })).toBeInTheDocument();
    expect(window.location.search).toBe("?campaign=fall&view=homes");

    act(() => {
      window.history.replaceState({}, "", "/?campaign=fall&view=messages");
      window.dispatchEvent(new PopStateEvent("popstate"));
    });

    expect(await screen.findByRole("heading", { name: "Messages" })).toBeInTheDocument();
    expect(window.location.search).toBe("?campaign=fall&view=messages");
  });

  it("falls back to overview for invalid and manager-only URL views", async () => {
    window.history.replaceState({}, "", "/?view=properties");
    authMocks.restoreSession.mockResolvedValue({ status: "authenticated", auth: authenticated });
    render(<HomePage />);

    await waitFor(() => expect(screen.getByRole("heading", { name: "Good morning, Jordan." }))
      .toBeInTheDocument());
    expect(screen.queryByRole("heading", { name: "Manage your properties." })).not.toBeInTheDocument();
  });
});
