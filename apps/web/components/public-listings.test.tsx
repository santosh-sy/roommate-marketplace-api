import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/auth";
import type { PagedResponse, PublicListing } from "@/lib/listings";

const listingMocks = vi.hoisted(() => ({
  getPublicListings: vi.fn(),
  getPublicListing: vi.fn(),
  getPublicListingImages: vi.fn(),
}));
const conversationMocks = vi.hoisted(() => ({ startConversation: vi.fn(), sendConversationMessage: vi.fn(), onOpen: vi.fn() }));
vi.mock("@/lib/conversations", () => conversationMocks);
vi.mock("@/lib/listings", async () => ({
  ...(await vi.importActual<typeof import("@/lib/listings")>("@/lib/listings")),
  ...listingMocks,
}));

import { parseListingBrowseState, PublicListings } from "./public-listings";

const listing: PublicListing = {
  id: 12,
  ownerId: 3,
  ownerDisplayName: "Alex M.",
  title: "Campus studio",
  description: "A quiet studio close to campus.",
  city: "Columbus",
  neighborhood: "University District",
  universityName: "Ohio State",
  monthlyRent: 1200,
  utilitiesIncluded: true,
  securityDeposit: 800, estimatedMonthlyUtilities: 0, additionalFees: null,
  additionalFeesDescription: null, propertyType: "APARTMENT", totalBedrooms: 1,
  bedroomsAvailable: 1, totalBathrooms: 1, propertySquareFeet: 650,
  furnishedStatus: "FURNISHED", bathroomType: "PRIVATE", roomSquareFeet: 350,
  minimumLeaseMonths: 6, maximumLeaseMonths: 12, leaseFlexibility: "FLEXIBLE_TERM",
  parkingType: "STREET", laundryType: "ON_SITE", amenities: ["WIFI", "HEATING"],
  petPolicy: "CASE_BY_CASE", smokingPolicy: "NOT_ALLOWED", guestPolicy: "LIMITED",
  availableFrom: "2026-08-01",
  roomType: "STUDIO",
  genderPreference: "ANY",
  status: "AVAILABLE",
  listedBy: { id: 3, displayName: "Alex M.", profileImageUrl: null, memberSince: "2025-01-01T00:00:00" },
  createdAt: "2026-01-01T00:00:00",
  updatedAt: "2026-01-01T00:00:00",
};

function page(content: PublicListing[], overrides: Partial<PagedResponse<PublicListing>> = {}): PagedResponse<PublicListing> {
  return { content, page: 0, size: 10, totalElements: content.length, totalPages: content.length ? 1 : 0, last: true, ...overrides };
}

function Harness() {
  const [search, setSearch] = React.useState("");
  return <PublicListings search={search} setSearch={setSearch} userId={7} onOpenConversation={conversationMocks.onOpen} />;
}

import React from "react";

beforeEach(() => {
  window.history.replaceState({}, "", "/?view=homes&campaign=fall");
  listingMocks.getPublicListings.mockReset().mockResolvedValue(page([listing]));
  listingMocks.getPublicListing.mockReset().mockResolvedValue(listing);
  listingMocks.getPublicListingImages.mockReset().mockResolvedValue([]);
  conversationMocks.startConversation.mockReset().mockResolvedValue({ conversationId: 42 });
  conversationMocks.sendConversationMessage.mockReset().mockResolvedValue({ id: 9 });
  conversationMocks.onOpen.mockReset();
});

afterEach(cleanup);

describe("public listing UI", () => {
  it("parses supported URL browse state and safely ignores invalid values", () => {
    expect(parseListingBrowseState("?keyword=campus&city=Columbus&minRent=900&roomType=STUDIO&sort=monthlyRent%2Casc&page=2"))
      .toEqual(expect.objectContaining({ search: "campus", page: 2, filters: expect.objectContaining({ city: "Columbus", minRent: 900, roomType: "STUDIO", sort: "monthlyRent,asc" }) }));
    expect(parseListingBrowseState("?minRent=-1&roomType=INVALID&availableFrom=nope&sort=secret%2Cdesc&page=1.5"))
      .toEqual({ search: "", page: 0, filters: { city: undefined, universityName: undefined, minRent: undefined, maxRent: undefined, roomType: undefined, genderPreference: undefined, availableFrom: undefined, sort: "createdAt,desc" } });
  });

  it("restores browse state from the URL and preserves unrelated parameters", async () => {
    window.history.replaceState({}, "", "/?view=homes&campaign=fall&keyword=campus&city=Columbus&page=2");
    listingMocks.getPublicListings.mockResolvedValue(page([listing], { page: 2, totalPages: 3, last: true }));
    render(<Harness />);
    expect(screen.getByLabelText("Search listings")).toHaveValue("campus");
    await waitFor(() => expect(listingMocks.getPublicListings).toHaveBeenCalledWith(expect.objectContaining({ keyword: "campus", city: "Columbus", page: 2 }), expect.any(AbortSignal)));
    fireEvent.change(screen.getByLabelText("Search listings"), { target: { value: "quiet" } });
    expect(window.location.search).toContain("campaign=fall");
    expect(window.location.search).toContain("keyword=quiet");
    expect(window.location.search).not.toContain("page=2");
  });

  it("restores browse state on browser history and ignores invalid listing IDs", async () => {
    window.history.replaceState({}, "", "/?view=homes&listing=not-a-number&keyword=first");
    render(<Harness />);
    await waitFor(() => expect(listingMocks.getPublicListings).toHaveBeenLastCalledWith(expect.objectContaining({ keyword: "first" }), expect.any(AbortSignal)));
    expect(listingMocks.getPublicListing).not.toHaveBeenCalled();

    window.history.pushState({}, "", "/?view=homes&keyword=second&city=Boston");
    window.dispatchEvent(new PopStateEvent("popstate"));
    await waitFor(() => expect(listingMocks.getPublicListings).toHaveBeenLastCalledWith(expect.objectContaining({ keyword: "second", city: "Boston" }), expect.any(AbortSignal)));
  });

  it("loads backend listings, searches, paginates, and ignores stale responses", async () => {
    let resolveOld!: (value: PagedResponse<PublicListing>) => void;
    listingMocks.getPublicListings
      .mockImplementationOnce(() => new Promise((resolve) => { resolveOld = resolve; }))
      .mockResolvedValueOnce(page([{ ...listing, id: 13, title: "New response" }], { page: 0, totalPages: 2, last: false }))
      .mockResolvedValueOnce(page([{ ...listing, id: 14, title: "Second page" }], { page: 1, totalPages: 2 }));
    render(<Harness />);
    await waitFor(() => expect(listingMocks.getPublicListings).toHaveBeenCalledTimes(1));
    fireEvent.change(screen.getByLabelText("Search listings"), { target: { value: "new" } });
    expect(await screen.findByText("New response")).toBeInTheDocument();
    resolveOld(page([{ ...listing, title: "Stale response" }]));
    await waitFor(() => expect(screen.queryByText("Stale response")).not.toBeInTheDocument());
    expect(listingMocks.getPublicListings).toHaveBeenLastCalledWith(expect.objectContaining({ keyword: "new", page: 0, size: 10 }), expect.any(AbortSignal));
    fireEvent.click(screen.getByRole("button", { name: /next/i }));
    expect(await screen.findByText("Second page")).toBeInTheDocument();
    expect(listingMocks.getPublicListings).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 }), expect.any(AbortSignal));
  });

  it("shows empty results", async () => {
    listingMocks.getPublicListings.mockResolvedValue(page([]));
    render(<Harness />);
    expect(await screen.findByText("No homes match these filters")).toBeInTheDocument();
  });

  it("shows an API failure and retries", async () => {
    listingMocks.getPublicListings.mockRejectedValueOnce(new Error("Backend unavailable")).mockResolvedValueOnce(page([listing]));
    render(<Harness />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Backend unavailable");
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("Campus studio")).toBeInTheDocument();
    expect(listingMocks.getPublicListings).toHaveBeenCalledTimes(2);
  });

  it("applies supported filters and resets pagination", async () => {
    render(<Harness />);
    await screen.findByText("Campus studio");
    fireEvent.click(screen.getByRole("button", { name: "Filters" }));
    fireEvent.change(await screen.findByLabelText("City"), { target: { value: "Columbus" } });
    fireEvent.change(screen.getByLabelText("Minimum rent"), { target: { value: "900" } });
    fireEvent.change(screen.getByLabelText("Maximum rent"), { target: { value: "1500" } });
    fireEvent.change(screen.getByLabelText("Room type"), { target: { value: "STUDIO" } });
    fireEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() => expect(listingMocks.getPublicListings).toHaveBeenLastCalledWith(
      expect.objectContaining({ city: "Columbus", minRent: 900, maxRent: 1500, roomType: "STUDIO", page: 0 }),
      expect.any(AbortSignal),
    ));
    expect(screen.getByLabelText("Applied filters")).toHaveTextContent("Columbus");
  });

  it("loads public details and images without rendering a private address", async () => {
    listingMocks.getPublicListingImages.mockResolvedValue([
      { id: 8, listingId: 12, imageUrl: "https://example.com/home.jpg", displayOrder: 0, createdAt: "2026-01-01T00:00:00" },
    ]);
    render(<Harness />);
    fireEvent.click(await screen.findByRole("button", { name: /Campus studio/ }));
    expect(await screen.findByRole("heading", { name: "Campus studio" })).toBeInTheDocument();
    expect(listingMocks.getPublicListing).toHaveBeenCalledWith(12, expect.any(AbortSignal));
    expect(listingMocks.getPublicListingImages).toHaveBeenCalledWith(12, expect.any(AbortSignal));
    expect(window.location.search).toContain("campaign=fall");
    expect(window.location.search).toContain("listing=12");
    expect(screen.queryByText(/exact address/i)).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /contact owner/i })).toBeEnabled();
    expect(screen.getByRole("heading", { name: "Pricing breakdown" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "About this home" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Lease and availability" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Amenities" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Policies" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Listed by" })).toBeInTheDocument();
    expect(screen.getByText("Alex M.")).toBeInTheDocument();
    fireEvent.error(screen.getByRole("img", { name: /image 1/i }));
    expect(await screen.findByText("Image unavailable")).toBeInTheDocument();
  });

  it("sends a listing inquiry and opens its conversation", async () => {
    render(<Harness />);
    fireEvent.click(await screen.findByRole("button", { name: /Campus studio/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Contact owner" }));
    fireEvent.change(screen.getByLabelText("Your message"), { target: { value: "Is the studio still available?" } });
    fireEvent.click(screen.getByRole("button", { name: "Send inquiry" }));
    await waitFor(() => expect(conversationMocks.startConversation).toHaveBeenCalledWith(12));
    await waitFor(() => expect(conversationMocks.sendConversationMessage).toHaveBeenCalledWith(42, "Is the studio still available?"));
    await waitFor(() => expect(conversationMocks.onOpen).toHaveBeenCalledWith(42));
  });

  it("opens the image gallery and supports next/previous controls", async () => {
    listingMocks.getPublicListingImages.mockResolvedValue([
      { id: 8, listingId: 12, imageUrl: "https://example.com/one.jpg", displayOrder: 0, createdAt: "2026-01-01T00:00:00" },
      { id: 9, listingId: 12, imageUrl: "https://example.com/two.jpg", displayOrder: 1, createdAt: "2026-01-01T00:00:00" },
    ]);
    render(<Harness />);
    fireEvent.click(await screen.findByRole("button", { name: /Campus studio/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Open full-screen gallery" }));
    expect(screen.getAllByRole("button", { name: "Close gallery" })).toHaveLength(1);
    for (const image of screen.getAllByRole("img")) {
      expect(image).toHaveAttribute("referrerpolicy", "no-referrer");
    }
    expect(screen.getByText("1 / 2")).toBeInTheDocument();
    fireEvent.keyDown(screen.getByRole("button", { name: "Close gallery" }), { key: "ArrowRight" });
    expect(screen.getByText("2 / 2")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Previous image" }));
    expect(screen.getByText("1 / 2")).toBeInTheDocument();
    fireEvent.keyDown(document, { key: "Escape" });
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(screen.getByRole("button", { name: "Open full-screen gallery" })).toHaveFocus();
  });

  it("renders a truthful not-found state for unavailable details", async () => {
    listingMocks.getPublicListing.mockRejectedValue(new ApiError("Not found", 404));
    listingMocks.getPublicListingImages.mockRejectedValue(new ApiError("Not found", 404));
    window.history.replaceState({}, "", "/?view=homes&listing=99");
    render(<Harness />);
    expect(await screen.findByText("This listing is no longer available")).toBeInTheDocument();
  });
});
