"use client";
/* eslint-disable @next/next/no-img-element -- owner image metadata contains arbitrary validated backend URLs */

import { DisclosureButton } from "@/components/listing-disclosure";
import { LocationSelect } from "@/components/location-select";
import { parseLocation } from "@/lib/locations";
import { FormEvent, useEffect, useRef, useState, type ReactNode } from "react";
import { ArrowDown, ArrowUp, Building2, LoaderCircle, Plus, Trash2 } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/auth";
import {
  addListingImage, prepareImageForUpload, uploadListingImage, createListing, deleteListing, deleteListingImage,
  getMyListing, getMyListingImages, getMyListings, reorderListingImages,
  updateListing, updateListingStatus,
  type GenderPreference, type ListingImage, type ListingRequest,
  type ListingStatus, type OwnerListing, type RoomType, type Amenity,
} from "@/lib/listings";

const emptyRequest: ListingRequest = {
  title: "", description: "", city: "", neighborhood: "", universityName: "",
  monthlyRent: 0, utilitiesIncluded: false, availableFrom: "",
  roomType: "PRIVATE_ROOM", genderPreference: "ANY", exactAddress: "",
  securityDeposit: null, estimatedMonthlyUtilities: null, additionalFees: null,
  additionalFeesDescription: null, propertyType: null, totalBedrooms: null,
  bedroomsAvailable: null, totalBathrooms: null, propertySquareFeet: null,
  furnishedStatus: null, bathroomType: null, roomSquareFeet: null,
  minimumLeaseMonths: null, maximumLeaseMonths: null, leaseFlexibility: null,
  parkingType: null, laundryType: null, amenities: [], petPolicy: null,
  smokingPolicy: null, guestPolicy: null,
};

const statusCopy: Record<ListingStatus, string> = {
  AVAILABLE: "Publicly visible and accepting interest",
  PENDING: "Temporarily unavailable",
  OCCUPIED: "No longer available",
};

export function cleanListingPayload(value: ListingRequest): ListingRequest {
  const optional = (text?: string) => text?.trim() || undefined;
  return {
    ...value,
    title: value.title.trim(), description: value.description.trim(), city: value.city.trim(),
    neighborhood: optional(value.neighborhood), universityName: optional(value.universityName),
    availableFrom: optional(value.availableFrom), exactAddress: optional(value.exactAddress),
    additionalFeesDescription: value.additionalFeesDescription?.trim() || null,
    amenities: value.amenities ?? [],
    replaceEnhancedFields: true,
  };
}

export function validateListingRequest(value: ListingRequest) {
  if (!value.title.trim()) return "Title is required.";
  if (!value.description.trim()) return "Description is required.";
  if (!parseLocation(value.city).state) return "State is required.";
  if (!parseLocation(value.city).city) return "City is required.";
  if (!Number.isFinite(value.monthlyRent) || value.monthlyRent <= 0) return "Monthly rent must be greater than zero.";
  if (value.title.length > 160 || value.description.length > 3000 || value.city.length > 120) return "One or more fields exceed the backend length limit.";
  for (const [label, amount] of [["Security deposit", value.securityDeposit], ["Estimated utilities", value.estimatedMonthlyUtilities], ["Additional fees", value.additionalFees]] as const) if (amount != null && (!Number.isFinite(amount) || amount < 0)) return `${label} cannot be negative.`;
  if (value.totalBedrooms != null && (value.totalBedrooms < 0 || value.totalBedrooms > 100)) return "Total bedrooms must be between 0 and 100.";
  if (value.bedroomsAvailable != null && (value.bedroomsAvailable < 0 || value.bedroomsAvailable > 100)) return "Bedrooms available must be between 0 and 100.";
  if (value.totalBedrooms != null && value.bedroomsAvailable != null && value.bedroomsAvailable > value.totalBedrooms) return "Bedrooms available cannot exceed total bedrooms.";
  if (value.totalBathrooms != null && (value.totalBathrooms < 0.5 || value.totalBathrooms > 100 || value.totalBathrooms * 2 % 1 !== 0)) return "Bathrooms must be between 0.5 and 100 in half-bath increments.";
  for (const [label, area] of [["Property size", value.propertySquareFeet], ["Room size", value.roomSquareFeet]] as const) if (area != null && (area < 1 || area > 100000)) return `${label} must be between 1 and 100,000 square feet.`;
  for (const [label, months] of [["Minimum lease", value.minimumLeaseMonths], ["Maximum lease", value.maximumLeaseMonths]] as const) if (months != null && (months < 1 || months > 120)) return `${label} must be between 1 and 120 months.`;
  if (value.minimumLeaseMonths != null && value.maximumLeaseMonths != null && value.maximumLeaseMonths < value.minimumLeaseMonths) return "Maximum lease must be at least the minimum lease.";
  if ((value.additionalFeesDescription?.length ?? 0) > 1000) return "Additional fee details cannot exceed 1,000 characters.";
  return "";
}

export function OwnerListings() {
  const [listings, setListings] = useState<OwnerListing[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [editingId, setEditingId] = useState<number | null | "create">(() => {
    if (typeof window === "undefined") return null;
    try {
      const stored = window.sessionStorage.getItem("cribby.editListing");
      if (stored) { window.sessionStorage.removeItem("cribby.editListing"); return Number(stored) || null; }
    } catch { /* storage unavailable */ }
    return null;
  });
  const [deleting, setDeleting] = useState<OwnerListing | null>(null);
  const [deleteError, setDeleteError] = useState("");
  const [busyId, setBusyId] = useState<number | null>(null);
  const requestCounter = useRef(0);

  useEffect(() => {
    const controller = new AbortController();
    const request = ++requestCounter.current;
    void getMyListings(controller.signal)
      .then((value) => { if (!controller.signal.aborted && request === requestCounter.current) setListings(value); })
      .catch((caught) => { if (!controller.signal.aborted) setError(caught instanceof Error ? caught.message : "Unable to load your listings."); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [reloadKey]);

  async function changeStatus(listing: OwnerListing, status: ListingStatus) {
    setBusyId(listing.id); setError("");
    try {
      const updated = await updateListingStatus(listing.id, status);
      setListings((current) => current.map((item) => item.id === updated.id ? updated : item));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to update listing status.");
    } finally { setBusyId(null); }
  }

  async function confirmDelete() {
    if (!deleting) return;
    setBusyId(deleting.id); setDeleteError("");
    try {
      await deleteListing(deleting.id);
      setListings((current) => current.filter((item) => item.id !== deleting.id));
      setDeleting(null);
    } catch (caught) {
      setDeleteError(caught instanceof ApiError && caught.status === 409
        ? "This listing has conversations or reports and cannot be permanently deleted. Set it to OCCUPIED instead."
        : caught instanceof Error ? caught.message : "Unable to delete this listing.");
    } finally { setBusyId(null); }
  }

  const accept = (listing: OwnerListing) => {
    setListings((current) => {
      const found = current.some((item) => item.id === listing.id);
      return found ? current.map((item) => item.id === listing.id ? listing : item) : [listing, ...current];
    });
    setEditingId(null);
  };

  return <>
    <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between"><div><p className="text-sm font-medium text-primary">Authenticated owner workspace</p><h1 className="mt-1 text-3xl font-semibold">My listings</h1><p className="mt-2 text-muted-foreground">Any signed-in member may publish and manage only listings owned by their account.</p></div><Button onClick={() => setEditingId("create")}><Plus />Add listing</Button></div>
    {error && <Card className="mt-6 p-5" role="alert"><p>{error}</p><Button variant="outline" onClick={() => { setLoading(true); setError(""); setReloadKey((value) => value + 1); }}>Try again</Button></Card>}
    {loading && <Card className="mt-6 items-center p-10"><LoaderCircle className="animate-spin" />Loading your listings…</Card>}
    {!loading && !error && listings.length === 0 && <Card className="mt-6 items-center p-10 text-center"><Building2 className="text-primary" /><h2 className="font-semibold">You have no listings yet</h2><p className="text-sm text-muted-foreground">Publish a listing to make it immediately available in Homes.</p><Button onClick={() => setEditingId("create")}>Publish your first listing</Button></Card>}
    {!loading && listings.length > 0 && <div className="mt-6 space-y-4">{listings.map((listing) => <Card key={listing.id} className="p-5"><div className="flex flex-col gap-4 lg:flex-row lg:items-center"><div className="min-w-0 flex-1"><div className="flex flex-wrap items-center gap-2"><h2 className="font-semibold">{listing.title}</h2><Badge variant={listing.status === "AVAILABLE" ? "default" : "secondary"}>{listing.status}</Badge></div><p className="mt-1 text-sm text-muted-foreground">{listing.city} · ${Number(listing.monthlyRent).toLocaleString()}/month</p><p className="mt-1 text-xs text-muted-foreground">{statusCopy[listing.status]}</p></div><Label className="sr-only" htmlFor={`status-${listing.id}`}>Status for {listing.title}</Label><select id={`status-${listing.id}`} value={listing.status} disabled={busyId === listing.id} onChange={(event) => void changeStatus(listing, event.target.value as ListingStatus)} className="h-10 rounded-md border bg-background px-3 text-sm"><option value="AVAILABLE">Available</option><option value="PENDING">Pending</option><option value="OCCUPIED">Occupied</option></select><DisclosureButton key={`${listing.id}-${listing.updatedAt}`} listing={listing} onSaved={accept} /><Button variant="outline" onClick={() => setEditingId(listing.id)}>Edit details &amp; photos</Button><Button variant="outline" className="text-destructive" onClick={() => { setDeleteError(""); setDeleting(listing); }}><Trash2 />Delete</Button></div></Card>)}</div>}
    <ListingEditor key={String(editingId)} mode={editingId} onClose={() => setEditingId(null)} onSaved={accept} />
    <Dialog open={Boolean(deleting)} onOpenChange={(open) => { if (!open && busyId === null) setDeleting(null); }}><DialogContent><DialogHeader><DialogTitle>Delete this listing permanently?</DialogTitle><DialogDescription>Deletion cannot be undone. Listings with conversations or reports cannot be hard-deleted; set those listings to OCCUPIED instead.</DialogDescription></DialogHeader>{deleteError && <p role="alert" className="text-sm text-destructive">{deleteError}</p>}<DialogFooter><Button variant="outline" disabled={busyId !== null} onClick={() => setDeleting(null)}>Cancel</Button><Button variant="destructive" disabled={busyId !== null} onClick={() => void confirmDelete()}>{busyId !== null ? "Deleting…" : "Delete permanently"}</Button></DialogFooter></DialogContent></Dialog>
  </>;
}

function ListingEditor({ mode, onClose, onSaved }: { mode: number | "create" | null; onClose: () => void; onSaved: (listing: OwnerListing) => void }) {
  const [value, setValue] = useState<ListingRequest>(emptyRequest);
  const [loading, setLoading] = useState(typeof mode === "number");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [images, setImages] = useState<ListingImage[]>([]);
  const [imageUrl, setImageUrl] = useState("");
  const [imageBusy, setImageBusy] = useState(false);

  useEffect(() => {
    if (typeof mode !== "number") return;
    const controller = new AbortController();
    void Promise.all([getMyListing(mode, controller.signal), getMyListingImages(mode, controller.signal)])
      .then(([listing, loadedImages]) => {
        if (controller.signal.aborted) return;
        setValue({
          title: listing.title, description: listing.description, city: listing.city,
          neighborhood: listing.neighborhood ?? "", universityName: listing.universityName ?? "",
          monthlyRent: Number(listing.monthlyRent), utilitiesIncluded: listing.utilitiesIncluded,
          securityDeposit: listing.securityDeposit ?? null,
          estimatedMonthlyUtilities: listing.estimatedMonthlyUtilities ?? null,
          additionalFees: listing.additionalFees ?? null,
          additionalFeesDescription: listing.additionalFeesDescription ?? null,
          propertyType: listing.propertyType ?? null, totalBedrooms: listing.totalBedrooms ?? null,
          bedroomsAvailable: listing.bedroomsAvailable ?? null, totalBathrooms: listing.totalBathrooms ?? null,
          propertySquareFeet: listing.propertySquareFeet ?? null, furnishedStatus: listing.furnishedStatus ?? null,
          bathroomType: listing.bathroomType ?? null, roomSquareFeet: listing.roomSquareFeet ?? null,
          availableFrom: listing.availableFrom ?? "", minimumLeaseMonths: listing.minimumLeaseMonths ?? null,
          maximumLeaseMonths: listing.maximumLeaseMonths ?? null, leaseFlexibility: listing.leaseFlexibility ?? null,
          parkingType: listing.parkingType ?? null, laundryType: listing.laundryType ?? null,
          amenities: listing.amenities ?? [], petPolicy: listing.petPolicy ?? null,
          smokingPolicy: listing.smokingPolicy ?? null, guestPolicy: listing.guestPolicy ?? null,
          roomType: listing.roomType, genderPreference: listing.genderPreference,
          exactAddress: listing.exactAddress ?? "",
        });
        setImages(loadedImages); setLoading(false);
      })
      .catch((caught) => { if (!controller.signal.aborted) { setError(caught instanceof Error ? caught.message : "Unable to load owner listing details."); setLoading(false); } });
    return () => controller.abort();
  }, [mode]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const problem = validateListingRequest(value);
    if (problem) { setError(problem); return; }
    setSubmitting(true); setError("");
    try {
      const saved = mode === "create" ? await createListing(cleanListingPayload(value)) : await updateListing(mode as number, cleanListingPayload(value));
      onSaved(saved);
    } catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to save this listing."); }
    finally { setSubmitting(false); }
  }

  async function addImage() {
    if (typeof mode !== "number") return;
    try { new URL(imageUrl); } catch { setError("Enter a valid HTTP(S) image URL."); return; }
    if (!/^https?:\/\//i.test(imageUrl)) { setError("Image URL must start with http:// or https://."); return; }
    if (images.length >= 10) { setError("A listing can have at most 10 images."); return; }
    setImageBusy(true); setError("");
    try { const added = await addListingImage(mode, { imageUrl, displayOrder: images.length }); setImages((current) => [...current, added].sort((a, b) => a.displayOrder - b.displayOrder)); setImageUrl(""); }
    catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to add image."); }
    finally { setImageBusy(false); }
  }

  async function uploadImage(file: File) {
    if (typeof mode !== "number") return;
    if (images.length >= 10) { setError("A listing can have at most 10 images."); return; }
    setImageBusy(true); setError("");
    try {
      const prepared = await prepareImageForUpload(file);
      const added = await uploadListingImage(mode, prepared.blob, prepared.name);
      setImages((current) => [...current, added].sort((a, b) => a.displayOrder - b.displayOrder));
    } catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to upload image."); }
    finally { setImageBusy(false); }
  }

  async function removeImage(image: ListingImage) {
    if (typeof mode !== "number") return;
    setImageBusy(true); setError("");
    try { await deleteListingImage(mode, image.id); setImages((current) => current.filter((item) => item.id !== image.id)); }
    catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to remove image."); }
    finally { setImageBusy(false); }
  }

  async function moveImage(index: number, offset: number) {
    if (typeof mode !== "number") return;
    const next = [...images]; const target = index + offset;
    if (target < 0 || target >= next.length) return;
    [next[index], next[target]] = [next[target], next[index]];
    const payload = next.map((image, displayOrder) => ({ imageId: image.id, displayOrder }));
    setImageBusy(true); setError("");
    try { setImages((await reorderListingImages(mode, { images: payload })).sort((a, b) => a.displayOrder - b.displayOrder)); }
    catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to reorder images."); }
    finally { setImageBusy(false); }
  }

  const field = (key: keyof ListingRequest, next: ListingRequest[keyof ListingRequest]) => setValue((current) => ({ ...current, [key]: next }));
  const numberField = (key: keyof ListingRequest, next: string) => field(key, next === "" ? null : Number(next));
  const toggleAmenity = (amenity: Amenity) => field("amenities", value.amenities?.includes(amenity) ? value.amenities.filter((item) => item !== amenity) : [...(value.amenities ?? []), amenity]);
  return <Dialog open={mode !== null} onOpenChange={(open) => { if (!open && !submitting) onClose(); }}><DialogContent className="max-h-[92vh] overflow-y-auto sm:max-w-3xl"><DialogHeader><DialogTitle>{mode === "create" ? "Publish a listing" : "Edit listing"}</DialogTitle><DialogDescription>{mode === "create" ? "New listings publish immediately as AVAILABLE. There is no draft state." : "All owner fields are loaded and preserved when this complete listing is saved."}</DialogDescription></DialogHeader>{loading ? <div className="flex items-center gap-2 py-8"><LoaderCircle className="animate-spin" />Loading owner details…</div> : <form onSubmit={submit} className="space-y-7">
    <FormSection title="Basic information"><Field label="Title *" value={value.title} onChange={(next) => field("title", next)} /><LocationSelect key={loading ? "loading" : "ready"} idPrefix="listing" required value={value.city} onChange={(next) => field("city", next)} /><div className="sm:col-span-2"><Label htmlFor="listing-description">Description *</Label><Textarea id="listing-description" value={value.description} onChange={(event) => field("description", event.target.value)} /></div><Field label="Neighborhood" value={value.neighborhood ?? ""} onChange={(next) => field("neighborhood", next)} /><Field label="University" value={value.universityName ?? ""} onChange={(next) => field("universityName", next)} /><Field label="Exact address" value={value.exactAddress ?? ""} onChange={(next) => field("exactAddress", next)} /><EnumField label="Gender preference *" value={value.genderPreference} onChange={(next) => field("genderPreference", next as GenderPreference)} options={[["ANY","Any"],["MALE","Male"],["FEMALE","Female"]]} /></FormSection>
    <FormSection title="Pricing"><Field label="Monthly rent *" type="number" value={String(value.monthlyRent || "")} onChange={(next) => field("monthlyRent", Number(next))} /><NumberField label="Security deposit" value={value.securityDeposit} onChange={(next) => numberField("securityDeposit", next)} /><div className="flex items-center justify-between rounded-lg border px-3"><Label htmlFor="utilities">Utilities included</Label><Switch id="utilities" checked={value.utilitiesIncluded} onCheckedChange={(next) => field("utilitiesIncluded", next)} /></div><NumberField label="Estimated monthly utilities" value={value.estimatedMonthlyUtilities} onChange={(next) => numberField("estimatedMonthlyUtilities", next)} /><NumberField label="Additional fees" value={value.additionalFees} onChange={(next) => numberField("additionalFees", next)} /><Field label="Additional fee details" value={value.additionalFeesDescription ?? ""} onChange={(next) => field("additionalFeesDescription", next || null)} /></FormSection>
    <FormSection title="Property and room"><EnumField label="Property type" value={value.propertyType ?? ""} onChange={(next) => field("propertyType", next || null)} options={enumOptions(["APARTMENT","HOUSE","TOWNHOUSE","CONDO","OTHER"])} /><EnumField label="Room type *" value={value.roomType} onChange={(next) => field("roomType", next as RoomType)} options={enumOptions(["PRIVATE_ROOM","SHARED_ROOM","STUDIO","OTHER"], false)} /><NumberField label="Total bedrooms" value={value.totalBedrooms} onChange={(next) => numberField("totalBedrooms", next)} /><NumberField label="Bedrooms available" value={value.bedroomsAvailable} onChange={(next) => numberField("bedroomsAvailable", next)} /><NumberField label="Total bathrooms" step="0.5" value={value.totalBathrooms} onChange={(next) => numberField("totalBathrooms", next)} /><NumberField label="Property square footage" value={value.propertySquareFeet} onChange={(next) => numberField("propertySquareFeet", next)} /><NumberField label="Room square footage" value={value.roomSquareFeet} onChange={(next) => numberField("roomSquareFeet", next)} /><EnumField label="Furnished status" value={value.furnishedStatus ?? ""} onChange={(next) => field("furnishedStatus", next || null)} options={enumOptions(["FURNISHED","PARTIALLY_FURNISHED","UNFURNISHED"])} /><EnumField label="Bathroom type" value={value.bathroomType ?? ""} onChange={(next) => field("bathroomType", next || null)} options={enumOptions(["PRIVATE","SHARED"])} /></FormSection>
    <FormSection title="Availability and lease"><Field label="Available from" type="date" value={value.availableFrom ?? ""} onChange={(next) => field("availableFrom", next)} /><NumberField label="Minimum lease months" value={value.minimumLeaseMonths} onChange={(next) => numberField("minimumLeaseMonths", next)} /><NumberField label="Maximum lease months" value={value.maximumLeaseMonths} onChange={(next) => numberField("maximumLeaseMonths", next)} /><EnumField label="Lease flexibility" value={value.leaseFlexibility ?? ""} onChange={(next) => field("leaseFlexibility", next || null)} options={enumOptions(["FIXED_TERM","FLEXIBLE_TERM","MONTH_TO_MONTH"])} /></FormSection>
    <FormSection title="Amenities"><EnumField label="Parking" value={value.parkingType ?? ""} onChange={(next) => field("parkingType", next || null)} options={enumOptions(["NONE","STREET","OFF_STREET","GARAGE"])} /><EnumField label="Laundry" value={value.laundryType ?? ""} onChange={(next) => field("laundryType", next || null)} options={enumOptions(["NONE","ON_SITE","IN_UNIT"])} /><div className="sm:col-span-2 grid gap-2 sm:grid-cols-2">{(["WIFI","AIR_CONDITIONING","HEATING","KITCHEN_ACCESS","DISHWASHER","GYM","POOL","OUTDOOR_SPACE"] as Amenity[]).map((amenity) => <label key={amenity} className="flex items-center gap-2 rounded-lg border p-3 text-sm"><input type="checkbox" checked={value.amenities?.includes(amenity) ?? false} onChange={() => toggleAmenity(amenity)} />{friendly(amenity)}</label>)}</div></FormSection>
    <FormSection title="Policies"><EnumField label="Pet policy" value={value.petPolicy ?? ""} onChange={(next) => field("petPolicy", next || null)} options={enumOptions(["NOT_ALLOWED","CATS_ALLOWED","DOGS_ALLOWED","CATS_AND_DOGS_ALLOWED","CASE_BY_CASE"])} /><EnumField label="Smoking policy" value={value.smokingPolicy ?? ""} onChange={(next) => field("smokingPolicy", next || null)} options={enumOptions(["NOT_ALLOWED","OUTDOOR_ONLY","ALLOWED"])} /><EnumField label="Guest policy" value={value.guestPolicy ?? ""} onChange={(next) => field("guestPolicy", next || null)} options={enumOptions(["NO_OVERNIGHT_GUESTS","LIMITED","ALLOWED","CASE_BY_CASE"])} /></FormSection>
    <section><h3 className="mb-3 text-lg font-semibold">Photos</h3>{typeof mode === "number" ? <ImageManager onUpload={uploadImage} images={images} imageUrl={imageUrl} setImageUrl={setImageUrl} busy={imageBusy} onAdd={addImage} onRemove={removeImage} onMove={moveImage} /> : <p className="rounded-lg border p-4 text-sm text-muted-foreground">Publish the listing first, then edit it to add up to 10 image URLs.</p>}</section>
    {error && <p role="alert" className="text-sm text-destructive">{error}</p>}<DialogFooter><Button type="button" variant="outline" disabled={submitting} onClick={onClose}>Cancel</Button><Button type="submit" disabled={submitting}>{submitting ? "Saving…" : mode === "create" ? "Publish listing" : "Save changes"}</Button></DialogFooter></form>}</DialogContent></Dialog>;
}

function friendly(value: string) { return value.toLowerCase().split("_").map((part) => part[0].toUpperCase() + part.slice(1)).join(" "); }
function enumOptions(values: string[], optional = true): Array<[string, string]> { return [...(optional ? [["", "Not provided"]] as Array<[string,string]> : []), ...values.map((item) => [item, friendly(item)] as [string,string])]; }
function FormSection({ title, children }: { title: string; children: ReactNode }) { return <section className="space-y-4 border-t pt-5 first:border-0 first:pt-0"><h3 className="text-lg font-semibold">{title}</h3><div className="grid gap-4 sm:grid-cols-2">{children}</div></section>; }
function EnumField({ label, value, onChange, options }: { label: string; value: string; onChange: (value: string) => void; options: Array<[string,string]> }) { const id = `owner-${label.toLowerCase().replace(/[^a-z]+/g,"-")}`; return <div><Label htmlFor={id}>{label}</Label><select id={id} value={value} onChange={(event) => onChange(event.target.value)} className="h-10 w-full rounded-md border bg-background px-3">{options.map(([option, copy]) => <option key={option} value={option}>{copy}</option>)}</select></div>; }
function NumberField({ label, value, onChange, step = "1" }: { label: string; value: number | null | undefined; onChange: (value: string) => void; step?: string }) { return <Field label={label} type="number" value={value == null ? "" : String(value)} onChange={onChange} step={step} />; }

function Field({ label, value, onChange, type = "text", step }: { label: string; value: string; onChange: (value: string) => void; type?: string; step?: string }) {
  const id = `owner-${label.toLowerCase().replace(/[^a-z]+/g, "-")}`;
  return <div><Label htmlFor={id}>{label}</Label><Input id={id} type={type} min={type === "number" ? 0 : undefined} step={step} value={value} onChange={(event) => onChange(event.target.value)} /></div>;
}

function ImageManager({ images, imageUrl, setImageUrl, busy, onAdd, onUpload, onRemove, onMove }: { onUpload: (file: File) => Promise<void>; images: ListingImage[]; imageUrl: string; setImageUrl: (value: string) => void; busy: boolean; onAdd: () => void; onRemove: (image: ListingImage) => void; onMove: (index: number, offset: number) => void }) {
  return <section className="space-y-3 border-t pt-4"><div><h3 className="font-semibold">Photos ({images.length}/10)</h3><p className="text-xs text-muted-foreground">Upload JPEG, PNG or WebP photos (large ones are resized automatically), or paste an HTTPS image link.</p></div><div><Label htmlFor="listing-photo-upload">Upload a photo</Label><Input id="listing-photo-upload" type="file" accept="image/jpeg,image/png,image/webp" disabled={busy || images.length >= 10} onChange={(event) => { const input = event.currentTarget; const file = input.files?.[0]; if (file) void onUpload(file).finally(() => { input.value = ""; }); }} /></div><div className="flex gap-2"><Input aria-label="New image URL" value={imageUrl} onChange={(event) => setImageUrl(event.target.value)} placeholder="https://example.com/home.jpg" /><Button type="button" variant="outline" disabled={busy || images.length >= 10} onClick={onAdd}>Add URL</Button></div><div className="space-y-2">{images.map((image, index) => <div key={image.id} className="flex items-center gap-2 rounded-lg border p-2"><img referrerPolicy="no-referrer" src={image.imageUrl} alt="" className="size-14 rounded object-cover" onError={(event) => { event.currentTarget.style.visibility = "hidden"; }} /><span className="min-w-0 flex-1 truncate text-xs">{image.imageUrl}</span><Button type="button" size="icon" variant="ghost" aria-label={`Move image ${index + 1} up`} disabled={busy || index === 0} onClick={() => onMove(index, -1)}><ArrowUp /></Button><Button type="button" size="icon" variant="ghost" aria-label={`Move image ${index + 1} down`} disabled={busy || index === images.length - 1} onClick={() => onMove(index, 1)}><ArrowDown /></Button><Button type="button" size="icon" variant="ghost" aria-label={`Remove image ${index + 1}`} disabled={busy} onClick={() => onRemove(image)}><Trash2 /></Button></div>)}</div></section>;
}
