import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/auth";
import type { OwnerListing } from "@/lib/listings";

const mocks = vi.hoisted(() => ({
  getMyListings: vi.fn(), getMyListing: vi.fn(), createListing: vi.fn(), updateListing: vi.fn(),
  updateListingStatus: vi.fn(), deleteListing: vi.fn(), getMyListingImages: vi.fn(),
  addListingImage: vi.fn(), deleteListingImage: vi.fn(), reorderListingImages: vi.fn(),
}));
vi.mock("@/lib/listings", async () => ({ ...(await vi.importActual<typeof import("@/lib/listings")>("@/lib/listings")), ...mocks }));

import { OwnerListings } from "./owner-listings";

const ownerListing: OwnerListing = {
  id: 21, ownerId: 7, ownerDisplayName: "Jordan L.", title: "Owner studio",
  description: "Quiet studio", city: "Columbus, OH", neighborhood: "Campus",
  universityName: "Ohio State", monthlyRent: 1250, utilitiesIncluded: true,
  securityDeposit: 900, estimatedMonthlyUtilities: 75, additionalFees: 25,
  additionalFeesDescription: "Parking permit", propertyType: "APARTMENT",
  totalBedrooms: 2, bedroomsAvailable: 1, totalBathrooms: 1.5,
  propertySquareFeet: 980, furnishedStatus: "FURNISHED", bathroomType: "SHARED",
  roomSquareFeet: 140, minimumLeaseMonths: 6, maximumLeaseMonths: 12,
  leaseFlexibility: "FLEXIBLE_TERM", parkingType: "OFF_STREET", laundryType: "IN_UNIT",
  amenities: ["WIFI", "HEATING", "KITCHEN_ACCESS"], petPolicy: "CASE_BY_CASE",
  smokingPolicy: "NOT_ALLOWED", guestPolicy: "LIMITED",
  availableFrom: "2026-08-01", roomType: "STUDIO", genderPreference: "ANY",
  status: "AVAILABLE", exactAddress: "123 Private Street", createdAt: "2026-01-01T00:00:00",
  updatedAt: "2026-01-01T00:00:00", listedBy: { id: 7, displayName: "Jordan L.", profileImageUrl: null, memberSince: "2025-01-01T00:00:00" },
};

beforeEach(() => {
  for (const mock of Object.values(mocks)) mock.mockReset();
  mocks.getMyListings.mockResolvedValue([ownerListing]);
  mocks.getMyListing.mockResolvedValue(ownerListing);
  mocks.getMyListingImages.mockResolvedValue([]);
  mocks.updateListingStatus.mockImplementation(async (_id, status) => ({ ...ownerListing, status }));
  mocks.deleteListing.mockResolvedValue(undefined);
});
afterEach(cleanup);

describe("owner listings", () => {
  it("loads real owner listings, handles empty state, and retries failures", async () => {
    mocks.getMyListings.mockRejectedValueOnce(new Error("Owner API unavailable")).mockResolvedValueOnce([]);
    render(<OwnerListings />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Owner API unavailable");
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("You have no listings yet")).toBeInTheDocument();
  });

  it("validates creation, preserves failed values, and publishes only after success", async () => {
    mocks.createListing.mockRejectedValueOnce(new Error("Network stopped")).mockResolvedValueOnce(ownerListing);
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.click(screen.getByRole("button", { name: "Add listing" }));
    fireEvent.click(screen.getByRole("button", { name: "Publish listing" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Title is required");
    fireEvent.change(screen.getByLabelText("Title *"), { target: { value: "My saved draft input" } });
    fireEvent.change(screen.getByLabelText("State *"), { target: { value: "OH" } });
    fireEvent.change(screen.getByLabelText("City *"), { target: { value: "Columbus" } });
    fireEvent.change(screen.getByLabelText("Description *"), { target: { value: "Detailed home" } });
    fireEvent.change(screen.getByLabelText("Monthly rent *"), { target: { value: "1250" } });
    fireEvent.click(screen.getByRole("button", { name: "Publish listing" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Network stopped");
    expect(screen.getByLabelText("Title *")).toHaveValue("My saved draft input");
    fireEvent.click(screen.getByRole("button", { name: "Publish listing" }));
    await waitFor(() => expect(mocks.createListing).toHaveBeenCalledTimes(2));
    expect(mocks.createListing.mock.calls[1][0]).not.toHaveProperty("ownerId");
  });

  it("hydrates private owner detail and preserves exact address in a full PUT", async () => {
    mocks.updateListing.mockResolvedValue({ ...ownerListing, title: "Updated title" });
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.click(screen.getByRole("button", { name: "Edit details & photos" }));
    expect(await screen.findByDisplayValue("123 Private Street")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Title *"), { target: { value: "Updated title" } });
    fireEvent.click(screen.getByRole("button", { name: "Save changes" }));
    await waitFor(() => expect(mocks.updateListing).toHaveBeenCalledWith(21, expect.objectContaining({ exactAddress: "123 Private Street", title: "Updated title", securityDeposit: 900, totalBathrooms: 1.5, amenities: ["WIFI", "HEATING", "KITCHEN_ACCESS"], guestPolicy: "LIMITED", replaceEnhancedFields: true })));
  });

  it("submits enhanced create fields with explicit nullable values", async () => {
    mocks.createListing.mockResolvedValue(ownerListing);
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.click(screen.getByRole("button", { name: "Add listing" }));
    fireEvent.change(screen.getByLabelText("Title *"), { target: { value: "Enhanced home" } });
    fireEvent.change(screen.getByLabelText("State *"), { target: { value: "OH" } });
    fireEvent.change(screen.getByLabelText("City *"), { target: { value: "Columbus" } });
    fireEvent.change(screen.getByLabelText("Description *"), { target: { value: "A complete listing" } });
    fireEvent.change(screen.getByLabelText("Monthly rent *"), { target: { value: "1450" } });
    fireEvent.change(screen.getByLabelText("Security deposit"), { target: { value: "700" } });
    fireEvent.change(screen.getByLabelText("Property type"), { target: { value: "TOWNHOUSE" } });
    fireEvent.change(screen.getByLabelText("Total bedrooms"), { target: { value: "3" } });
    fireEvent.change(screen.getByLabelText("Bedrooms available"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("Total bathrooms"), { target: { value: "1.5" } });
    fireEvent.click(screen.getByText("Wifi"));
    fireEvent.change(screen.getByLabelText("Pet policy"), { target: { value: "CASE_BY_CASE" } });
    fireEvent.click(screen.getByRole("button", { name: "Publish listing" }));
    await waitFor(() => expect(mocks.createListing).toHaveBeenCalledWith(expect.objectContaining({ securityDeposit: 700, propertyType: "TOWNHOUSE", totalBedrooms: 3, bedroomsAvailable: 1, totalBathrooms: 1.5, amenities: ["WIFI"], petPolicy: "CASE_BY_CASE", replaceEnhancedFields: true })));
  });

  it("persists authoritative status changes and surfaces failures", async () => {
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.change(screen.getByLabelText("Status for Owner studio"), { target: { value: "OCCUPIED" } });
    await waitFor(() => expect(mocks.updateListingStatus).toHaveBeenCalledWith(21, "OCCUPIED"));
    expect(await screen.findByText("No longer available")).toBeInTheDocument();
    mocks.updateListingStatus.mockRejectedValueOnce(new ApiError("Forbidden", 403));
    fireEvent.change(screen.getByLabelText("Status for Owner studio"), { target: { value: "PENDING" } });
    expect(await screen.findByRole("alert")).toHaveTextContent("Forbidden");
  });

  it("removes only after deletion success and preserves a 409-blocked listing", async () => {
    mocks.deleteListing.mockRejectedValueOnce(new ApiError("Conflict", 409)).mockResolvedValueOnce(undefined);
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.click(screen.getByRole("button", { name: "Delete" }));
    fireEvent.click(screen.getByRole("button", { name: "Delete permanently" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("conversations or reports");
    expect(screen.getByText("Owner studio")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Delete permanently" }));
    await waitFor(() => expect(screen.queryByText("Owner studio")).not.toBeInTheDocument());
  });

  it("adds, removes, and reorders owner image URL metadata", async () => {
    const first = { id: 1, listingId: 21, imageUrl: "https://example.com/one.jpg", displayOrder: 0, createdAt: "2026-01-01T00:00:00" };
    const second = { id: 2, listingId: 21, imageUrl: "https://example.com/two.jpg", displayOrder: 1, createdAt: "2026-01-01T00:00:00" };
    mocks.getMyListingImages.mockResolvedValue([first, second]);
    mocks.addListingImage.mockResolvedValue({ ...second, id: 3, imageUrl: "https://example.com/three.jpg", displayOrder: 2 });
    mocks.reorderListingImages.mockResolvedValue([{ ...second, displayOrder: 0 }, { ...first, displayOrder: 1 }]);
    mocks.deleteListingImage.mockResolvedValue(undefined);
    render(<OwnerListings />);
    await screen.findByText("Owner studio");
    fireEvent.click(screen.getByRole("button", { name: "Edit details & photos" }));
    await screen.findByDisplayValue("123 Private Street");
    fireEvent.change(screen.getByLabelText("New image URL"), { target: { value: "https://example.com/three.jpg" } });
    fireEvent.click(screen.getByRole("button", { name: "Add URL" }));
    await waitFor(() => expect(mocks.addListingImage).toHaveBeenCalledWith(21, { imageUrl: "https://example.com/three.jpg", displayOrder: 2 }));
    fireEvent.click(screen.getByRole("button", { name: "Move image 2 up" }));
    await waitFor(() => expect(mocks.reorderListingImages).toHaveBeenCalledWith(21, { images: [{ imageId: 2, displayOrder: 0 }, { imageId: 1, displayOrder: 1 }, { imageId: 3, displayOrder: 2 }] }));
    fireEvent.click(screen.getByRole("button", { name: "Remove image 1" }));
    await waitFor(() => expect(mocks.deleteListingImage).toHaveBeenCalled());
  });
});
