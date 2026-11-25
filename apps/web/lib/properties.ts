import { authenticatedRequest } from "@/lib/auth";

export type PropertyType = "APARTMENT" | "HOUSE" | "TOWNHOUSE" | "CONDO" | "OTHER";
export type PropertyStatus = "ACTIVE" | "INACTIVE";
export type UnitStatus = "VACANT" | "OCCUPIED" | "INACTIVE";

export type ManagedProperty = {
  id: number;
  name: string;
  addressLine1: string;
  city: string;
  state: string;
  postalCode: string;
  propertyType: PropertyType;
  description: string | null;
  status: PropertyStatus;
  createdAt: string;
  updatedAt: string;
};

export type PropertyPayload = Pick<ManagedProperty, "name" | "addressLine1" | "city" | "state" | "postalCode" | "propertyType" | "description">;

export type ManagedUnit = {
  id: number;
  propertyId: number;
  label: string;
  status: UnitStatus;
  bedrooms: number | null;
  bathrooms: number | null;
  monthlyRent: number | null;
  createdAt: string;
  updatedAt: string;
};

export type UnitPayload = Pick<ManagedUnit, "label" | "bedrooms" | "bathrooms" | "monthlyRent">;

const json = (body: unknown) => ({ headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) });

export const getMyProperties = (signal?: AbortSignal) =>
  authenticatedRequest<ManagedProperty[]>("/api/properties", { signal });
export const createProperty = (payload: PropertyPayload) =>
  authenticatedRequest<ManagedProperty>("/api/properties", { method: "POST", ...json(payload) });
export const updateProperty = (id: number, payload: PropertyPayload) =>
  authenticatedRequest<ManagedProperty>(`/api/properties/${id}`, { method: "PUT", ...json(payload) });
export const setPropertyStatus = (id: number, status: PropertyStatus) =>
  authenticatedRequest<ManagedProperty>(`/api/properties/${id}/status`, { method: "PATCH", ...json({ status }) });
export const getPropertyUnits = (propertyId: number, signal?: AbortSignal) =>
  authenticatedRequest<ManagedUnit[]>(`/api/properties/${propertyId}/units`, { signal });
export const createUnit = (propertyId: number, payload: UnitPayload) =>
  authenticatedRequest<ManagedUnit>(`/api/properties/${propertyId}/units`, { method: "POST", ...json(payload) });
export const updateUnit = (propertyId: number, unitId: number, payload: UnitPayload) =>
  authenticatedRequest<ManagedUnit>(`/api/properties/${propertyId}/units/${unitId}`, { method: "PUT", ...json(payload) });
export const setUnitStatus = (propertyId: number, unitId: number, status: Exclude<UnitStatus, "OCCUPIED">) =>
  authenticatedRequest<ManagedUnit>(`/api/properties/${propertyId}/units/${unitId}/status`, { method: "PATCH", ...json({ status }) });
