"use client";

import { useEffect, useState, type FormEvent } from "react";
import { Building2, LoaderCircle, Plus, RefreshCw, Settings2 } from "lucide-react";
import { toast } from "sonner";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  createProperty, createUnit, getMyProperties, getPropertyUnits, setPropertyStatus, setUnitStatus,
  updateProperty, updateUnit, type ManagedProperty, type ManagedUnit, type PropertyPayload,
  type PropertyType, type UnitPayload,
} from "@/lib/properties";

const propertyTypes: PropertyType[] = ["APARTMENT", "HOUSE", "TOWNHOUSE", "CONDO", "OTHER"];
const emptyProperty: PropertyPayload = { name: "", addressLine1: "", city: "", state: "", postalCode: "", propertyType: "APARTMENT", description: "" };

export function PropertyManagement() {
  const [properties, setProperties] = useState<ManagedProperty[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [editing, setEditing] = useState<ManagedProperty | "create" | null>(null);
  const [statusTarget, setStatusTarget] = useState<ManagedProperty | null>(null);
  const [statusBusy, setStatusBusy] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    void getMyProperties(controller.signal).then((items) => {
      if (controller.signal.aborted) return;
      setProperties(items);
      setSelectedId((current) => current && items.some((item) => item.id === current) ? current : items[0]?.id ?? null);
      setError("");
    }).catch((caught) => {
      if (!controller.signal.aborted) setError(caught instanceof Error ? caught.message : "Unable to load properties.");
    }).finally(() => {
      if (!controller.signal.aborted) setLoading(false);
    });
    return () => controller.abort();
  }, [reloadKey]);

  const selected = properties.find((item) => item.id === selectedId) ?? null;

  function acceptProperty(saved: ManagedProperty) {
    setProperties((current) => [saved, ...current.filter((item) => item.id !== saved.id)]);
    setSelectedId(saved.id);
    setEditing(null);
  }

  async function confirmStatus() {
    if (!statusTarget || statusBusy) return;
    setStatusBusy(true);
    try {
      const saved = await setPropertyStatus(statusTarget.id, statusTarget.status === "ACTIVE" ? "INACTIVE" : "ACTIVE");
      setProperties((current) => current.map((item) => item.id === saved.id ? saved : item));
      setStatusTarget(null);
      toast.success(saved.status === "ACTIVE" ? "Property reactivated" : "Property deactivated");
    } catch (caught) {
      toast.error(caught instanceof Error ? caught.message : "Unable to change property status.");
    } finally {
      setStatusBusy(false);
    }
  }

  return <>
    <div className="flex flex-wrap items-end justify-between gap-4"><div><p className="text-sm font-medium text-primary">Property management</p><h1 className="mt-1 text-3xl font-semibold tracking-[-.04em]">Properties & units</h1><p className="mt-2 text-sm text-muted-foreground">Manage your buildings and the rentable spaces inside them. These records are private to your landlord account.</p></div><Button className="rounded-full" onClick={() => setEditing("create")}><Plus />Add property</Button></div>
    {loading && <p className="mt-8 flex items-center gap-2 text-sm text-muted-foreground" role="status"><LoaderCircle className="size-4 animate-spin" />Loading your properties…</p>}
    {!loading && error && <Card className="mt-8 items-start p-6" role="alert"><p className="text-sm text-destructive">{error}</p><Button variant="outline" onClick={() => { setLoading(true); setReloadKey((value) => value + 1); }}><RefreshCw />Try again</Button></Card>}
    {!loading && !error && properties.length === 0 && <Card className="mt-8 items-start gap-4 p-7"><Building2 className="size-7 text-primary" /><h2 className="text-lg font-semibold">Add your first property</h2><p className="text-sm text-muted-foreground">Create a private property record, then add its units. Publishing a public listing is a separate step.</p><Button onClick={() => setEditing("create")}>Add property</Button></Card>}
    {!loading && !error && properties.length > 0 && <div className="mt-8 grid gap-5 xl:grid-cols-[minmax(260px,.7fr)_minmax(0,1.3fr)]"><div className="space-y-3" aria-label="My properties">{properties.map((property) => <button type="button" key={property.id} onClick={() => setSelectedId(property.id)} className={`block w-full rounded-2xl border p-4 text-left transition hover:bg-secondary/70 ${selectedId === property.id ? "border-primary bg-primary/5" : "border-border bg-card"}`} aria-pressed={selectedId === property.id}><span className="flex items-start justify-between gap-3"><span className="font-semibold">{property.name}</span><Badge variant={property.status === "ACTIVE" ? "default" : "secondary"}>{property.status.toLowerCase()}</Badge></span><span className="mt-2 block text-sm text-muted-foreground">{property.city}, {property.state} · {property.addressLine1}</span></button>)}</div>{selected && <Card className="gap-6 p-6"><div className="flex flex-wrap items-start justify-between gap-4"><div><p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Selected property</p><h2 className="mt-1 text-2xl font-semibold">{selected.name}</h2><p className="mt-1 text-sm text-muted-foreground">{selected.addressLine1}, {selected.city}, {selected.state} {selected.postalCode}</p></div><div className="flex flex-wrap gap-2"><Button variant="outline" onClick={() => setEditing(selected)}><Settings2 />Edit</Button><Button variant="outline" onClick={() => setStatusTarget(selected)}>{selected.status === "ACTIVE" ? "Deactivate" : "Reactivate"}</Button></div></div>{selected.description && <p className="text-sm leading-6 text-muted-foreground">{selected.description}</p>}<UnitList key={selected.id} property={selected} /></Card>}</div>}
    <PropertyForm key={editing === "create" ? "create" : editing?.id ?? "closed"} property={editing === "create" ? null : editing} open={editing !== null} onClose={() => setEditing(null)} onSaved={acceptProperty} />
    <Dialog open={statusTarget !== null} onOpenChange={(open) => { if (!open && !statusBusy) setStatusTarget(null); }}><DialogContent><DialogHeader><DialogTitle>{statusTarget?.status === "ACTIVE" ? "Deactivate property?" : "Reactivate property?"}</DialogTitle><DialogDescription>{statusTarget?.status === "ACTIVE" ? "The property remains in your records. Existing units and history are kept." : "You can add units to this property again after reactivation."}</DialogDescription></DialogHeader><DialogFooter><Button variant="outline" disabled={statusBusy} onClick={() => setStatusTarget(null)}>Cancel</Button><Button disabled={statusBusy} onClick={() => void confirmStatus()}>{statusBusy ? "Saving…" : "Confirm"}</Button></DialogFooter></DialogContent></Dialog>
  </>;
}

function PropertyForm({ property, open, onClose, onSaved }: { property: ManagedProperty | null; open: boolean; onClose: () => void; onSaved: (saved: ManagedProperty) => void }) {
  const [draft, setDraft] = useState<PropertyPayload>(property ? { name: property.name, addressLine1: property.addressLine1, city: property.city, state: property.state, postalCode: property.postalCode, propertyType: property.propertyType, description: property.description ?? "" } : emptyProperty);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const field = (key: "name" | "addressLine1" | "city" | "state" | "postalCode", label: string, maxLength: number) => <div><Label htmlFor={`property-${key}`}>{label}</Label><Input id={`property-${key}`} value={draft[key]} onChange={(event) => setDraft((current) => ({ ...current, [key]: event.target.value }))} required maxLength={maxLength} className="mt-2 h-11" /></div>;

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true); setError("");
    try {
      const saved = property ? await updateProperty(property.id, draft) : await createProperty(draft);
      onSaved(saved);
      toast.success(property ? "Property updated" : "Property added");
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to save property.");
    } finally { setBusy(false); }
  }

  return <Dialog open={open} onOpenChange={(next) => { if (!next && !busy) onClose(); }}><DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-xl"><form onSubmit={submit}><DialogHeader><DialogTitle>{property ? "Edit property" : "Add property"}</DialogTitle><DialogDescription>Property records are private until you create a separate public listing.</DialogDescription></DialogHeader><div className="grid gap-4 py-5 sm:grid-cols-2">{field("name", "Property name", 120)}{field("addressLine1", "Street address", 200)}{field("city", "City", 120)}{field("state", "State or region", 60)}{field("postalCode", "Postal code", 20)}<div><Label htmlFor="property-type">Property type</Label><select id="property-type" value={draft.propertyType} onChange={(event) => setDraft((current) => ({ ...current, propertyType: event.target.value as PropertyType }))} className="mt-2 h-11 w-full rounded-md border bg-background px-3 text-sm">{propertyTypes.map((type) => <option value={type} key={type}>{type.toLowerCase()}</option>)}</select></div><div className="sm:col-span-2"><Label htmlFor="property-description">Description (optional)</Label><Textarea id="property-description" value={draft.description ?? ""} onChange={(event) => setDraft((current) => ({ ...current, description: event.target.value }))} maxLength={3000} className="mt-2 min-h-28" /></div>{error && <p className="sm:col-span-2 text-sm text-destructive" role="alert">{error}</p>}</div><DialogFooter><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancel</Button><Button type="submit" disabled={busy}>{busy ? "Saving…" : property ? "Save property" : "Add property"}</Button></DialogFooter></form></DialogContent></Dialog>;
}

function UnitList({ property }: { property: ManagedProperty }) {
  const [units, setUnits] = useState<ManagedUnit[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [editing, setEditing] = useState<ManagedUnit | "create" | null>(null);
  const [statusTarget, setStatusTarget] = useState<ManagedUnit | null>(null);
  const [statusBusy, setStatusBusy] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    void getPropertyUnits(property.id, controller.signal).then((items) => { if (!controller.signal.aborted) { setUnits(items); setError(""); } })
      .catch((caught) => { if (!controller.signal.aborted) setError(caught instanceof Error ? caught.message : "Unable to load units."); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [property.id, reloadKey]);

  function acceptUnit(saved: ManagedUnit) {
    setUnits((current) => [...current.filter((unit) => unit.id !== saved.id), saved].sort((a, b) => a.id - b.id));
    setEditing(null);
  }

  async function confirmStatus() {
    if (!statusTarget || statusBusy) return;
    setStatusBusy(true);
    try {
      const saved = await setUnitStatus(property.id, statusTarget.id, statusTarget.status === "INACTIVE" ? "VACANT" : "INACTIVE");
      setUnits((current) => current.map((unit) => unit.id === saved.id ? saved : unit));
      setStatusTarget(null);
      toast.success(saved.status === "INACTIVE" ? "Unit deactivated" : "Unit marked vacant");
    } catch (caught) { toast.error(caught instanceof Error ? caught.message : "Unable to update unit status."); }
    finally { setStatusBusy(false); }
  }

  return <section className="border-t pt-5"><div className="flex flex-wrap items-center justify-between gap-3"><div><h3 className="text-lg font-semibold">Units</h3><p className="text-sm text-muted-foreground">{units.length} rentable {units.length === 1 ? "space" : "spaces"}</p></div><Button variant="outline" disabled={property.status === "INACTIVE"} onClick={() => setEditing("create")}><Plus />Add unit</Button></div>{loading && <p role="status" className="mt-5 flex items-center gap-2 text-sm text-muted-foreground"><LoaderCircle className="size-4 animate-spin" />Loading units…</p>}{!loading && error && <div className="mt-5" role="alert"><p className="text-sm text-destructive">{error}</p><Button variant="outline" className="mt-2" onClick={() => { setLoading(true); setReloadKey((value) => value + 1); }}>Try again</Button></div>}{!loading && !error && units.length === 0 && <p className="mt-5 rounded-xl bg-secondary/60 p-4 text-sm text-muted-foreground">No units yet. Add one to track its space and availability.</p>}{!loading && !error && units.length > 0 && <div className="mt-5 space-y-3">{units.map((unit) => <div key={unit.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-4"><div><div className="flex items-center gap-2"><h4 className="font-semibold">{unit.label}</h4><Badge variant={unit.status === "VACANT" ? "default" : "secondary"}>{unit.status.toLowerCase()}</Badge></div><p className="mt-1 text-sm text-muted-foreground">{unit.bedrooms ?? "—"} bedrooms · {unit.bathrooms ?? "—"} bathrooms · {unit.monthlyRent == null ? "Rent not set" : `$${Number(unit.monthlyRent).toLocaleString()}/month`}</p></div><div className="flex gap-2"><Button size="sm" variant="outline" onClick={() => setEditing(unit)}>Edit</Button><Button size="sm" variant="outline" disabled={unit.status === "OCCUPIED"} onClick={() => setStatusTarget(unit)}>{unit.status === "INACTIVE" ? "Mark vacant" : "Deactivate"}</Button></div></div>)}</div>}<UnitForm key={editing === "create" ? "create" : editing?.id ?? "closed"} propertyId={property.id} unit={editing === "create" ? null : editing} open={editing !== null} onClose={() => setEditing(null)} onSaved={acceptUnit} /><Dialog open={statusTarget !== null} onOpenChange={(open) => { if (!open && !statusBusy) setStatusTarget(null); }}><DialogContent><DialogHeader><DialogTitle>{statusTarget?.status === "INACTIVE" ? "Mark unit vacant?" : "Deactivate unit?"}</DialogTitle><DialogDescription>The unit remains in property history. Occupancy can only be set through a confirmed household association.</DialogDescription></DialogHeader><DialogFooter><Button variant="outline" disabled={statusBusy} onClick={() => setStatusTarget(null)}>Cancel</Button><Button disabled={statusBusy} onClick={() => void confirmStatus()}>{statusBusy ? "Saving…" : "Confirm"}</Button></DialogFooter></DialogContent></Dialog></section>;
}

function UnitForm({ propertyId, unit, open, onClose, onSaved }: { propertyId: number; unit: ManagedUnit | null; open: boolean; onClose: () => void; onSaved: (saved: ManagedUnit) => void }) {
  const [label, setLabel] = useState(unit?.label ?? "");
  const [bedrooms, setBedrooms] = useState(unit?.bedrooms?.toString() ?? "");
  const [bathrooms, setBathrooms] = useState(unit?.bathrooms?.toString() ?? "");
  const [monthlyRent, setMonthlyRent] = useState(unit?.monthlyRent?.toString() ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const payload: UnitPayload = { label: label.trim(), bedrooms: bedrooms ? Number(bedrooms) : null, bathrooms: bathrooms ? Number(bathrooms) : null, monthlyRent: monthlyRent ? Number(monthlyRent) : null };
    setBusy(true); setError("");
    try {
      const saved = unit ? await updateUnit(propertyId, unit.id, payload) : await createUnit(propertyId, payload);
      onSaved(saved); toast.success(unit ? "Unit updated" : "Unit added");
    } catch (caught) { setError(caught instanceof Error ? caught.message : "Unable to save unit."); }
    finally { setBusy(false); }
  }

  return <Dialog open={open} onOpenChange={(next) => { if (!next && !busy) onClose(); }}><DialogContent><form onSubmit={submit}><DialogHeader><DialogTitle>{unit ? "Edit unit" : "Add unit"}</DialogTitle><DialogDescription>Unit labels must be unique within this property. Occupancy requires tenant confirmation later.</DialogDescription></DialogHeader><div className="grid gap-4 py-5 sm:grid-cols-2"><div className="sm:col-span-2"><Label htmlFor="unit-label">Unit label</Label><Input id="unit-label" value={label} onChange={(event) => setLabel(event.target.value)} required maxLength={80} placeholder="Apartment 1 or Room A" className="mt-2 h-11" /></div><div><Label htmlFor="unit-bedrooms">Bedrooms (optional)</Label><Input id="unit-bedrooms" type="number" min={0} step={1} value={bedrooms} onChange={(event) => setBedrooms(event.target.value)} className="mt-2 h-11" /></div><div><Label htmlFor="unit-bathrooms">Bathrooms (optional)</Label><Input id="unit-bathrooms" type="number" min={0} step={0.5} value={bathrooms} onChange={(event) => setBathrooms(event.target.value)} className="mt-2 h-11" /></div><div className="sm:col-span-2"><Label htmlFor="unit-rent">Monthly rent (optional)</Label><Input id="unit-rent" type="number" min={0} step={0.01} value={monthlyRent} onChange={(event) => setMonthlyRent(event.target.value)} className="mt-2 h-11" /></div>{error && <p className="sm:col-span-2 text-sm text-destructive" role="alert">{error}</p>}</div><DialogFooter><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancel</Button><Button type="submit" disabled={busy}>{busy ? "Saving…" : unit ? "Save unit" : "Add unit"}</Button></DialogFooter></form></DialogContent></Dialog>;
}
