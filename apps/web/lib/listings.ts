import { authenticatedRequest, publicRequest } from "./auth";

export type RoomType = "PRIVATE_ROOM" | "SHARED_ROOM" | "STUDIO" | "OTHER";
export type GenderPreference = "MALE" | "FEMALE" | "ANY";
export type ListingStatus = "AVAILABLE" | "PENDING" | "OCCUPIED";
export type PropertyType = "APARTMENT" | "HOUSE" | "TOWNHOUSE" | "CONDO" | "OTHER";
export type FurnishedStatus = "FURNISHED" | "PARTIALLY_FURNISHED" | "UNFURNISHED";
export type BathroomType = "PRIVATE" | "SHARED";
export type LeaseFlexibility = "FIXED_TERM" | "FLEXIBLE_TERM" | "MONTH_TO_MONTH";
export type ParkingType = "NONE" | "STREET" | "OFF_STREET" | "GARAGE";
export type LaundryType = "NONE" | "ON_SITE" | "IN_UNIT";
export type Amenity = "WIFI" | "AIR_CONDITIONING" | "HEATING" | "KITCHEN_ACCESS" | "DISHWASHER" | "GYM" | "POOL" | "OUTDOOR_SPACE";
export type PetPolicy = "NOT_ALLOWED" | "CATS_ALLOWED" | "DOGS_ALLOWED" | "CATS_AND_DOGS_ALLOWED" | "CASE_BY_CASE";
export type SmokingPolicy = "NOT_ALLOWED" | "OUTDOOR_ONLY" | "ALLOWED";
export type GuestPolicy = "NO_OVERNIGHT_GUESTS" | "LIMITED" | "ALLOWED" | "CASE_BY_CASE";
export type ListingSortField = "createdAt" | "updatedAt" | "monthlyRent" | "availableFrom" | "title" | "city";
export type SortDirection = "asc" | "desc";

export type PublicListing = {
  id: number;
  ownerId: number;
  ownerDisplayName: string | null;
  title: string;
  description: string;
  city: string;
  neighborhood: string | null;
  universityName: string | null;
  monthlyRent: number;
  utilitiesIncluded: boolean;
  securityDeposit: number | null;
  estimatedMonthlyUtilities: number | null;
  additionalFees: number | null;
  additionalFeesDescription: string | null;
  propertyType: PropertyType | null;
  totalBedrooms: number | null;
  bedroomsAvailable: number | null;
  totalBathrooms: number | null;
  propertySquareFeet: number | null;
  furnishedStatus: FurnishedStatus | null;
  bathroomType: BathroomType | null;
  roomSquareFeet: number | null;
  availableFrom: string | null;
  minimumLeaseMonths: number | null;
  maximumLeaseMonths: number | null;
  leaseFlexibility: LeaseFlexibility | null;
  parkingType: ParkingType | null;
  laundryType: LaundryType | null;
  amenities: Amenity[];
  petPolicy: PetPolicy | null;
  smokingPolicy: SmokingPolicy | null;
  guestPolicy: GuestPolicy | null;
  roomType: RoomType;
  genderPreference: GenderPreference;
  status: ListingStatus;
  listingType?: ListingType;
  landlordApproval?: LandlordApproval;
  approvalNotes?: string | null;
  legalNotice?: string | null;
  listedBy: ListingOwnerSummary | null;
  createdAt: string;
  updatedAt: string;
};

export type ListingOwnerSummary = {
  id: number;
  displayName: string | null;
  profileImageUrl: string | null;
  memberSince: string | null;
};

export type ListingImage = {
  id: number;
  listingId: number;
  imageUrl: string;
  displayOrder: number;
  createdAt: string;
};

export type ListingType = "ROOM_AVAILABLE" | "SUBLEASE";
export type LandlordApproval = "NOT_DISCLOSED" | "NOT_REQUIRED" | "REQUIRED_PENDING" | "REQUIRED_OBTAINED";

export type DisclosureRequest = { listingType: ListingType; landlordApproval: LandlordApproval; approvalNotes?: string | null };

export function updateListingDisclosure(id: number, payload: DisclosureRequest, signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing>(`/api/listings/${id}/disclosure`, { method: "PUT", body: JSON.stringify(payload), signal });
}

export const listingTypeLabels: Record<ListingType, string> = { ROOM_AVAILABLE: "Room available", SUBLEASE: "Sublease" };
export const approvalLabels: Record<LandlordApproval, string> = {
  NOT_DISCLOSED: "Not disclosed",
  NOT_REQUIRED: "Landlord approval not required",
  REQUIRED_PENDING: "Landlord approval required — pending",
  REQUIRED_OBTAINED: "Landlord approval obtained",
};

export type OwnerListing = PublicListing & { exactAddress: string | null };

export type ListingRequest = {
  title: string;
  description: string;
  city: string;
  neighborhood?: string;
  universityName?: string;
  monthlyRent: number;
  utilitiesIncluded: boolean;
  securityDeposit?: number | null;
  estimatedMonthlyUtilities?: number | null;
  additionalFees?: number | null;
  additionalFeesDescription?: string | null;
  propertyType?: PropertyType | null;
  totalBedrooms?: number | null;
  bedroomsAvailable?: number | null;
  totalBathrooms?: number | null;
  propertySquareFeet?: number | null;
  furnishedStatus?: FurnishedStatus | null;
  bathroomType?: BathroomType | null;
  roomSquareFeet?: number | null;
  availableFrom?: string;
  minimumLeaseMonths?: number | null;
  maximumLeaseMonths?: number | null;
  leaseFlexibility?: LeaseFlexibility | null;
  parkingType?: ParkingType | null;
  laundryType?: LaundryType | null;
  amenities?: Amenity[];
  petPolicy?: PetPolicy | null;
  smokingPolicy?: SmokingPolicy | null;
  guestPolicy?: GuestPolicy | null;
  roomType: RoomType;
  genderPreference: GenderPreference;
  exactAddress?: string;
  replaceEnhancedFields?: boolean;
};

export type ListingImageRequest = { imageUrl: string; displayOrder?: number };
export type ListingImageReorderRequest = { images: Array<{ imageId: number; displayOrder: number }> };

export type PagedResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
};

export type ListingQuery = {
  city?: string;
  universityName?: string;
  minRent?: number;
  maxRent?: number;
  roomType?: RoomType;
  genderPreference?: GenderPreference;
  availableFrom?: string;
  keyword?: string;
  page?: number;
  size?: number;
  sort?: `${ListingSortField},${SortDirection}`;
};

export function serializeListingQuery(query: ListingQuery): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === "") continue;
    params.set(key, String(value));
  }
  const serialized = params.toString();
  return serialized ? `?${serialized}` : "";
}

export function getPublicListings(query: ListingQuery, signal?: AbortSignal) {
  return publicRequest<PagedResponse<PublicListing>>(
    `/api/listings${serializeListingQuery(query)}`,
    { signal },
  );
}

export function getPublicListing(id: number, signal?: AbortSignal) {
  return publicRequest<PublicListing>(`/api/listings/${id}`, { signal });
}

export async function getPublicListingImages(id: number, signal?: AbortSignal) {
  const images = await publicRequest<ListingImage[]>(`/api/listings/${id}/images`, { signal });
  return [...images].sort((left, right) => left.displayOrder - right.displayOrder);
}

export function getMyListings(signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing[]>("/api/listings/me", { signal });
}

export function getMyListing(id: number, signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing>(`/api/listings/me/${id}`, { signal });
}

export function createListing(payload: ListingRequest, signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing>("/api/listings", { method: "POST", body: JSON.stringify(payload), signal });
}

export function updateListing(id: number, payload: ListingRequest, signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing>(`/api/listings/${id}`, { method: "PUT", body: JSON.stringify(payload), signal });
}

export function updateListingStatus(id: number, status: ListingStatus, signal?: AbortSignal) {
  return authenticatedRequest<OwnerListing>(`/api/listings/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }), signal });
}

export function deleteListing(id: number, signal?: AbortSignal) {
  return authenticatedRequest<void>(`/api/listings/${id}`, { method: "DELETE", signal });
}

export async function getMyListingImages(id: number, signal?: AbortSignal) {
  const images = await authenticatedRequest<ListingImage[]>(`/api/listings/${id}/images/me`, { signal });
  return [...images].sort((left, right) => left.displayOrder - right.displayOrder);
}

export function uploadListingImage(id: number, file: Blob, filename: string, signal?: AbortSignal) {
  const body = new FormData();
  body.append("file", file, filename);
  return authenticatedRequest<ListingImage>(`/api/listings/${id}/images/upload`, { method: "POST", body, signal });
}

/** Downscales large photos in the browser (max 1600px, JPEG) so uploads stay small and fast. */
export async function prepareImageForUpload(file: File): Promise<{ blob: Blob; name: string }> {
  if (!file.type.startsWith("image/")) throw new Error("Choose an image file.");
  try {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
    if (scale === 1 && file.size <= 2 * 1024 * 1024) { bitmap.close(); return { blob: file, name: file.name }; }
    const canvas = document.createElement("canvas");
    canvas.width = Math.round(bitmap.width * scale);
    canvas.height = Math.round(bitmap.height * scale);
    canvas.getContext("2d")?.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/jpeg", 0.85));
    if (blob) return { blob, name: file.name.replace(/\.[^.]+$/, "") + ".jpg" };
  } catch { /* fall through to the original file */ }
  if (file.size > 3 * 1024 * 1024) throw new Error("Images must be 3 MB or smaller.");
  return { blob: file, name: file.name };
}

export function addListingImage(id: number, payload: ListingImageRequest, signal?: AbortSignal) {
  return authenticatedRequest<ListingImage>(`/api/listings/${id}/images`, { method: "POST", body: JSON.stringify(payload), signal });
}

export function deleteListingImage(listingId: number, imageId: number, signal?: AbortSignal) {
  return authenticatedRequest<void>(`/api/listings/${listingId}/images/${imageId}`, { method: "DELETE", signal });
}

export function reorderListingImages(id: number, payload: ListingImageReorderRequest, signal?: AbortSignal) {
  return authenticatedRequest<ListingImage[]>(`/api/listings/${id}/images/reorder`, { method: "PATCH", body: JSON.stringify(payload), signal });
}
