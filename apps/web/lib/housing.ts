import { authenticatedRequest, publicRequest } from "./auth";

export type PropertyType = "APARTMENT" | "HOUSE" | "TOWNHOUSE" | "CONDO" | "OTHER";
export type UnitStatus = "VACANT" | "OCCUPIED" | "INACTIVE";
export type OccupancyStatus = "PENDING" | "ACTIVE" | "DECLINED" | "ENDED";
export type RentStatus = "PENDING" | "PARTIALLY_PAID" | "PAID" | "OVERDUE";
export type MaintenanceCategory = "PLUMBING" | "ELECTRICAL" | "HEATING_COOLING" | "APPLIANCE" | "PEST" | "OTHER";
export type MaintenanceUrgency = "LOW" | "MEDIUM" | "HIGH" | "EMERGENCY";
export type MaintenanceStatus = "SUBMITTED" | "ACKNOWLEDGED" | "IN_PROGRESS" | "RESOLVED" | "CLOSED";

export const propertyTypes: PropertyType[] = ["APARTMENT", "HOUSE", "TOWNHOUSE", "CONDO", "OTHER"];
export const maintenanceCategories: MaintenanceCategory[] = ["PLUMBING", "ELECTRICAL", "HEATING_COOLING", "APPLIANCE", "PEST", "OTHER"];
export const maintenanceUrgencies: MaintenanceUrgency[] = ["LOW", "MEDIUM", "HIGH", "EMERGENCY"];
export const maintenanceStatuses: MaintenanceStatus[] = ["ACKNOWLEDGED", "IN_PROGRESS", "RESOLVED", "CLOSED"];

export type Property = {
  id: number; name: string; addressLine1: string; addressLine2: string | null; city: string; state: string;
  postalCode: string; propertyType: PropertyType; description: string | null; status: "ACTIVE" | "INACTIVE";
  unitCount: number; createdAt: string;
};
export type PropertyPayload = {
  name: string; addressLine1: string; addressLine2?: string | null; city: string; state: string;
  postalCode: string; propertyType: PropertyType; description?: string | null;
};
export type Unit = {
  id: number; propertyId: number; unitLabel: string; bedrooms: number | null; bathrooms: number | null;
  monthlyRent: number | null; description: string | null; status: UnitStatus; joinCode: string | null;
};
export type UnitPayload = { unitLabel: string; bedrooms?: number | null; bathrooms?: number | null; monthlyRent?: number | null; description?: string | null };
export type Occupant = { userId: number; name: string; role: string };
export type Occupancy = {
  id: number; status: OccupancyStatus; initiatedBy: "LANDLORD" | "HOUSEHOLD"; unitId: number; unitLabel: string;
  propertyId: number; propertyName: string; propertyAddress: string; householdId: number; householdName: string;
  moveInDate: string | null; moveOutDate: string | null; createdAt: string; decidedAt: string | null; members: Occupant[];
};
export type RentRecord = {
  id: number; unitId: number; unitLabel: string; propertyId: number; propertyName: string; householdId: number;
  householdName: string; amountDue: number; amountPaid: number; balance: number; dueDate: string;
  paymentDate: string | null; paymentMethod: string | null; notes: string | null; status: RentStatus;
  dataSource: string; createdAt: string; updatedAt: string;
};
export type RentPayload = {
  unitId: number; amountDue: number; amountPaid?: number | null; dueDate: string;
  paymentDate?: string | null; paymentMethod?: string | null; notes?: string | null;
};
export type RentUpdatePayload = Partial<Omit<RentPayload, "unitId">>;
export type MaintenanceUpdate = { id: number; status: MaintenanceStatus; comment: string | null; actorName: string; createdAt: string };
export type MaintenanceRequest = {
  id: number; status: MaintenanceStatus; category: MaintenanceCategory; urgency: MaintenanceUrgency; title: string;
  description: string; unitId: number; unitLabel: string; propertyId: number; propertyName: string;
  householdId: number; householdName: string; submittedByName: string; createdAt: string; updatedAt: string;
  attachmentUrls: string[]; updates: MaintenanceUpdate[];
};
export type MaintenancePayload = {
  householdId: number; category: MaintenanceCategory; urgency: MaintenanceUrgency; title: string;
  description: string; attachmentUrls: string[];
};
export type LandlordDashboard = {
  propertyCount: number; unitCount: number; occupiedUnits: number; vacantUnits: number; activeHouseholds: number;
  activeOccupants: number; pendingOccupancyRequests: number; rentPending: number; rentPartiallyPaid: number;
  rentPaid: number; rentOverdue: number; outstandingBalance: number; openMaintenance: number; emergencyMaintenance: number;
};

const json = (method: string, body?: unknown): RequestInit => ({ method, body: body === undefined ? undefined : JSON.stringify(body) });

// ---- landlord
export const getDashboard = (signal?: AbortSignal) => authenticatedRequest<LandlordDashboard>("/api/landlord/dashboard", { signal });
export const getProperties = (signal?: AbortSignal) => authenticatedRequest<Property[]>("/api/landlord/properties", { signal });
export const createProperty = (payload: PropertyPayload) => authenticatedRequest<Property>("/api/landlord/properties", json("POST", payload));
export const setPropertyStatus = (id: number, status: "ACTIVE" | "INACTIVE") => authenticatedRequest<Property>(`/api/landlord/properties/${id}/status`, json("PATCH", { status }));
export const getUnits = (propertyId: number, signal?: AbortSignal) => authenticatedRequest<Unit[]>(`/api/landlord/properties/${propertyId}/units`, { signal });
export const createUnit = (propertyId: number, payload: UnitPayload) => authenticatedRequest<Unit>(`/api/landlord/properties/${propertyId}/units`, json("POST", payload));
export const setUnitStatus = (id: number, status: UnitStatus) => authenticatedRequest<Unit>(`/api/landlord/units/${id}/status`, json("PATCH", { status }));
export const publishUnitListing = (unitId: number) => authenticatedRequest<{ id: number }>(`/api/landlord/units/${unitId}/listing`, json("POST"));
export type UnitListingSummary = { unitId: number; listingId: number; status: "AVAILABLE" | "PENDING" | "OCCUPIED" };
export const getUnitListings = (signal?: AbortSignal) => authenticatedRequest<UnitListingSummary[]>("/api/landlord/units/listings", { signal });
export const unpublishUnitListing = (unitId: number) => authenticatedRequest<{ id: number }>(`/api/landlord/units/${unitId}/listing`, json("DELETE"));
export const EDIT_LISTING_KEY = "cribby.editListing";
export const regenerateJoinCode = (id: number) => authenticatedRequest<Unit>(`/api/landlord/units/${id}/join-code`, json("POST"));
export const getLandlordOccupancies = (status?: OccupancyStatus, signal?: AbortSignal) =>
  authenticatedRequest<Occupancy[]>(`/api/landlord/occupancies${status ? `?status=${status}` : ""}`, { signal });
export const inviteHousehold = (unitId: number, householdId: number) => authenticatedRequest<Occupancy>(`/api/landlord/units/${unitId}/occupancies`, json("POST", { householdId }));
export const approveOccupancy = (id: number) => authenticatedRequest<Occupancy>(`/api/landlord/occupancies/${id}/approve`, json("POST"));
export const declineOccupancy = (id: number) => authenticatedRequest<Occupancy>(`/api/landlord/occupancies/${id}/decline`, json("POST"));
export const endOccupancy = (id: number) => authenticatedRequest<Occupancy>(`/api/landlord/occupancies/${id}/end`, json("POST"));
export const getLandlordRent = (status?: RentStatus, signal?: AbortSignal) =>
  authenticatedRequest<RentRecord[]>(`/api/landlord/rent-records${status ? `?status=${status}` : ""}`, { signal });
export const createRent = (payload: RentPayload) => authenticatedRequest<RentRecord>("/api/landlord/rent-records", json("POST", payload));
export const updateRent = (id: number, payload: RentUpdatePayload) => authenticatedRequest<RentRecord>(`/api/landlord/rent-records/${id}`, json("PUT", payload));
export const getLandlordMaintenance = (status?: MaintenanceStatus, signal?: AbortSignal) =>
  authenticatedRequest<MaintenanceRequest[]>(`/api/landlord/maintenance-requests${status ? `?status=${status}` : ""}`, { signal });
export const getLandlordMaintenanceDetail = (id: number) => authenticatedRequest<MaintenanceRequest>(`/api/landlord/maintenance-requests/${id}`);
export const updateMaintenance = (id: number, payload: { status?: MaintenanceStatus; comment?: string }) =>
  authenticatedRequest<MaintenanceRequest>(`/api/landlord/maintenance-requests/${id}/updates`, json("POST", payload));

// ---- tenant
export const getTenantOccupancies = (signal?: AbortSignal) => authenticatedRequest<Occupancy[]>("/api/tenant/occupancies", { signal });
export const requestUnitByCode = (householdId: number, unitCode: string) => authenticatedRequest<Occupancy>("/api/tenant/occupancy-requests", json("POST", { householdId, unitCode }));
export const acceptOccupancy = (id: number) => authenticatedRequest<Occupancy>(`/api/tenant/occupancies/${id}/accept`, json("POST"));
export const declineTenantOccupancy = (id: number) => authenticatedRequest<Occupancy>(`/api/tenant/occupancies/${id}/decline`, json("POST"));
export const getTenantRent = (signal?: AbortSignal) => authenticatedRequest<RentRecord[]>("/api/tenant/rent-records", { signal });
export const getTenantMaintenance = (signal?: AbortSignal) => authenticatedRequest<MaintenanceRequest[]>("/api/tenant/maintenance-requests", { signal });
export const getTenantMaintenanceDetail = (id: number) => authenticatedRequest<MaintenanceRequest>(`/api/tenant/maintenance-requests/${id}`);
export const submitMaintenance = (payload: MaintenancePayload) => authenticatedRequest<MaintenanceRequest>("/api/tenant/maintenance-requests", json("POST", payload));

// ---- password reset (public)
export const requestPasswordReset = (email: string) => publicRequest<{ message: string }>("/api/auth/forgot-password", json("POST", { email }));
export const resetPassword = (token: string, newPassword: string) => publicRequest<{ message: string }>("/api/auth/reset-password", json("POST", { token, newPassword }));

// ---- helpers
export const money = (value: number | null | undefined) =>
  value == null ? "—" : new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" }).format(value);
export const label = (value: string) => value.toLowerCase().replace(/_/g, " ").replace(/^\w/, (c) => c.toUpperCase());
export const errorMessage = (e: unknown) => (e instanceof Error ? e.message : "The request could not be completed.");
