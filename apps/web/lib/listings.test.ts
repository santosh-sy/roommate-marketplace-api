import { beforeEach, describe, expect, it, vi } from "vitest";

const authMocks = vi.hoisted(() => ({ publicRequest: vi.fn(), authenticatedRequest: vi.fn() }));
vi.mock("./auth", () => authMocks);

import {
  addListingImage, createListing, deleteListing, deleteListingImage, getMyListing,
  getMyListingImages, getMyListings, getPublicListing, getPublicListingImages,
  getPublicListings, reorderListingImages, serializeListingQuery, updateListing,
  updateListingStatus,
} from "./listings";

beforeEach(() => { authMocks.publicRequest.mockReset(); authMocks.authenticatedRequest.mockReset().mockResolvedValue({}); });

describe("public listing API", () => {
  it("serializes only supplied backend query parameters", () => {
    expect(serializeListingQuery({ city: "Columbus", minRent: 700, maxRent: 1400, roomType: "PRIVATE_ROOM", genderPreference: "ANY", availableFrom: "2026-08-01", keyword: "campus", page: 2, size: 10, sort: "monthlyRent,asc" }))
      .toBe("?city=Columbus&minRent=700&maxRent=1400&roomType=PRIVATE_ROOM&genderPreference=ANY&availableFrom=2026-08-01&keyword=campus&page=2&size=10&sort=monthlyRent%2Casc");
    expect(serializeListingQuery({ city: "", page: 0 })).toBe("?page=0");
  });

  it("uses the public browse and detail paths and forwards cancellation", async () => {
    const controller = new AbortController();
    authMocks.publicRequest.mockResolvedValue({ content: [] });
    await getPublicListings({ page: 0, size: 10 }, controller.signal);
    expect(authMocks.publicRequest).toHaveBeenCalledWith("/api/listings?page=0&size=10", { signal: controller.signal });
    await getPublicListing(42, controller.signal);
    expect(authMocks.publicRequest).toHaveBeenLastCalledWith("/api/listings/42", { signal: controller.signal });
  });

  it("loads public images and orders them by display order", async () => {
    authMocks.publicRequest.mockResolvedValue([
      { id: 2, listingId: 4, imageUrl: "https://example.com/b.jpg", displayOrder: 2, createdAt: "2026-01-01T00:00:00" },
      { id: 1, listingId: 4, imageUrl: "https://example.com/a.jpg", displayOrder: 0, createdAt: "2026-01-01T00:00:00" },
    ]);
    const images = await getPublicListingImages(4);
    expect(authMocks.publicRequest).toHaveBeenCalledWith("/api/listings/4/images", { signal: undefined });
    expect(images.map((image) => image.id)).toEqual([1, 2]);
  });
});

describe("owner listing API", () => {
  it("uses authenticated owner read and mutation contracts without owner IDs", async () => {
    const payload = { title: "Home", description: "Description", city: "Columbus", monthlyRent: 1200, utilitiesIncluded: false, roomType: "STUDIO" as const, genderPreference: "ANY" as const, exactAddress: "123 Private St" };
    await getMyListings();
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/me", { signal: undefined });
    await getMyListing(7);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/me/7", { signal: undefined });
    await createListing(payload);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings", expect.objectContaining({ method: "POST", body: JSON.stringify(payload) }));
    expect(JSON.parse(authMocks.authenticatedRequest.mock.calls.at(-1)?.[1].body)).not.toHaveProperty("ownerId");
    await updateListing(7, payload);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7", expect.objectContaining({ method: "PUT" }));
    await updateListingStatus(7, "OCCUPIED");
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7/status", expect.objectContaining({ method: "PATCH", body: '{"status":"OCCUPIED"}' }));
    await deleteListing(7);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7", expect.objectContaining({ method: "DELETE" }));
  });

  it("uses owner image URL endpoints and payloads", async () => {
    authMocks.authenticatedRequest.mockResolvedValue([]);
    await getMyListingImages(7);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7/images/me", { signal: undefined });
    await addListingImage(7, { imageUrl: "https://example.com/a.jpg", displayOrder: 0 });
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7/images", expect.objectContaining({ method: "POST" }));
    await deleteListingImage(7, 4);
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7/images/4", expect.objectContaining({ method: "DELETE" }));
    await reorderListingImages(7, { images: [{ imageId: 4, displayOrder: 0 }] });
    expect(authMocks.authenticatedRequest).toHaveBeenLastCalledWith("/api/listings/7/images/reorder", expect.objectContaining({ method: "PATCH" }));
  });
});
