import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({ getMyListings: vi.fn() }));
vi.mock("@/lib/listings", async () => ({ ...(await vi.importActual<typeof import("@/lib/listings")>("@/lib/listings")), ...mocks }));

import { LandlordOverview } from "./landlord-overview";

beforeEach(() => mocks.getMyListings.mockReset());
afterEach(cleanup);

describe("landlord overview", () => {
  it("shows only the signed-in owner's live listing counts and navigates to management", async () => {
    mocks.getMyListings.mockResolvedValue([
      { id: 1, title: "Campus studio", city: "Columbus", monthlyRent: 1200, status: "AVAILABLE", updatedAt: "2026-11-22T12:00:00Z" },
      { id: 2, title: "North house", city: "Columbus", monthlyRent: 800, status: "PENDING", updatedAt: "2026-11-21T12:00:00Z" },
    ]);
    const onNavigate = vi.fn();
    render(<LandlordOverview firstName="Avery" onNavigate={onNavigate} />);
    expect(await screen.findByText("Campus studio")).toBeInTheDocument();
    expect(screen.getByText("2 listings")).toBeInTheDocument();
    expect(screen.getByText("North house")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /open my listings/i }));
    expect(onNavigate).toHaveBeenCalledWith("properties");
    fireEvent.click(screen.getByRole("button", { name: "Open profile" }));
    expect(onNavigate).toHaveBeenCalledWith("profile");
  });

  it("shows a real empty state and retries a failed request", async () => {
    mocks.getMyListings.mockRejectedValueOnce(new Error("Service unavailable")).mockResolvedValueOnce([]);
    const onNavigate = vi.fn();
    render(<LandlordOverview firstName="Avery" onNavigate={onNavigate} />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Service unavailable");
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("Start with your first property")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /create a listing/i }));
    await waitFor(() => expect(onNavigate).toHaveBeenCalledWith("properties"));
  });
});
