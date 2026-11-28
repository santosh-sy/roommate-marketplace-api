"use client";

import { FormEvent, useState } from "react";
import { Building2, Plus } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { writeViewToHistory } from "@/lib/navigation";
import { Empty, ErrorNotice, Field, Loading, SectionTabs, Stat, StatusBadge, selectClass, useLoad } from "@/components/housing-ui";
import {
  approveOccupancy, createProperty, createRent, createUnit, declineOccupancy, endOccupancy, errorMessage,
  getDashboard, getLandlordMaintenance, getLandlordOccupancies, getLandlordRent, getProperties, getUnits,
  label, maintenanceStatuses, money, propertyTypes, publishUnitListing, unpublishUnitListing, getUnitListings, EDIT_LISTING_KEY, regenerateJoinCode, setPropertyStatus, setUnitStatus,
  updateMaintenance, updateRent,
  type MaintenanceRequest, type MaintenanceStatus, type Occupancy, type Property, type PropertyType, type RentRecord,
  type RentStatus, type Unit,
} from "@/lib/housing";

type Section = "dashboard" | "properties" | "occupancy" | "rent" | "maintenance";
const sections = [
  { value: "dashboard", label: "Dashboard" },
  { value: "properties", label: "Properties & units" },
  { value: "occupancy", label: "Occupancy" },
  { value: "rent", label: "Rent ledger" },
  { value: "maintenance", label: "Maintenance" },
] as const;

export function LandlordWorkspace() {
  const [section, setSection] = useState<Section>("dashboard");
  return (
    <section aria-labelledby="landlord-title">
      <p className="text-sm font-medium text-primary">Landlord workspace</p>
      <h1 id="landlord-title" className="mt-1 text-3xl font-semibold tracking-[-0.04em]">Manage your properties</h1>
      <p className="mb-6 mt-2 max-w-2xl text-muted-foreground">Properties, occupants, manually recorded rent and maintenance requests in one place.</p>
      <SectionTabs value={section} options={sections} onChange={setSection} ariaLabel="Landlord sections" />
      {section === "dashboard" && <DashboardSection />}
      {section === "properties" && <PropertiesSection />}
      {section === "occupancy" && <OccupancySection />}
      {section === "rent" && <RentSection />}
      {section === "maintenance" && <MaintenanceSection />}
    </section>
  );
}

function DashboardSection() {
  const { data, error, loading, reload } = useLoad((signal) => getDashboard(signal));
  if (loading && !data) return <Loading text="Loading dashboard…" />;
  if (!data) return <ErrorNotice message={error} onRetry={reload} />;
  return (
    <>
      <ErrorNotice message={error} onRetry={reload} />
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Stat title="Properties" value={data.propertyCount} hint={`${data.unitCount} units`} />
        <Stat title="Occupied units" value={data.occupiedUnits} hint={`${data.vacantUnits} vacant`} />
        <Stat title="Active households" value={data.activeHouseholds} hint={`${data.activeOccupants} occupants`} />
        <Stat title="Pending requests" value={data.pendingOccupancyRequests} hint="Awaiting a decision" />
        <Stat title="Outstanding rent" value={money(data.outstandingBalance)} hint="Landlord-entered, not bank-verified" />
        <Stat title="Overdue" value={data.rentOverdue} hint={`${data.rentPending} pending · ${data.rentPartiallyPaid} partial · ${data.rentPaid} paid`} />
        <Stat title="Open maintenance" value={data.openMaintenance} />
        <Stat title="Emergencies" value={data.emergencyMaintenance} hint="Open emergency requests" />
      </div>
    </>
  );
}

function PropertiesSection() {
  const { data, error, loading, reload } = useLoad((signal) => getProperties(signal));
  const [adding, setAdding] = useState(false);
  const [selected, setSelected] = useState<Property | null>(null);
  const [formError, setFormError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setFormError("");
    try {
      await createProperty({
        name: String(form.get("name")), addressLine1: String(form.get("addressLine1")),
        addressLine2: String(form.get("addressLine2") ?? "") || null, city: String(form.get("city")),
        state: String(form.get("state")), postalCode: String(form.get("postalCode")),
        propertyType: String(form.get("propertyType")) as PropertyType, description: String(form.get("description") ?? "") || null,
      });
      setAdding(false);
      toast.success("Property added");
      reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  if (selected) return <UnitsPanel property={selected} onBack={() => { setSelected(null); reload(); }} />;
  return (
    <>
      <div className="flex justify-end"><Button onClick={() => setAdding((v) => !v)}><Plus />{adding ? "Cancel" : "Add property"}</Button></div>
      {adding && (
        <Card className="mt-4 p-6">
          <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
            <Field id="p-name" title="Property name"><Input id="p-name" name="name" required maxLength={160} /></Field>
            <Field id="p-type" title="Type"><select id="p-type" name="propertyType" className={selectClass} defaultValue="HOUSE">{propertyTypes.map((t) => <option key={t} value={t}>{label(t)}</option>)}</select></Field>
            <Field id="p-a1" title="Address line 1"><Input id="p-a1" name="addressLine1" required /></Field>
            <Field id="p-a2" title="Address line 2"><Input id="p-a2" name="addressLine2" /></Field>
            <Field id="p-city" title="City"><Input id="p-city" name="city" required /></Field>
            <Field id="p-state" title="State"><Input id="p-state" name="state" required /></Field>
            <Field id="p-zip" title="Postal code"><Input id="p-zip" name="postalCode" required /></Field>
            <div className="sm:col-span-2"><Field id="p-desc" title="Description"><Textarea id="p-desc" name="description" maxLength={2000} /></Field></div>
            {formError && <p role="alert" className="text-sm text-destructive sm:col-span-2">{formError}</p>}
            <Button className="sm:col-span-2">Save property</Button>
          </form>
        </Card>
      )}
      <ErrorNotice message={error} onRetry={reload} />
      {loading && !data ? <Loading /> : data && data.length === 0 ? <Empty title="No properties yet" copy="Add your first property, then add its units." /> : (
        <div className="mt-5 grid gap-4 md:grid-cols-2">
          {data?.map((p) => (
            <Card key={p.id} className="gap-2 p-5">
              <div className="flex items-start justify-between gap-2"><h2 className="text-lg font-semibold">{p.name}</h2><StatusBadge value={p.status} /></div>
              <p className="text-sm text-muted-foreground">{p.addressLine1}, {p.city}, {p.state} {p.postalCode}</p>
              <p className="text-sm">{label(p.propertyType)} · {p.unitCount} unit{p.unitCount === 1 ? "" : "s"}</p>
              <div className="mt-2 flex gap-2">
                <Button variant="outline" onClick={() => setSelected(p)}><Building2 />Units</Button>
                <Button variant="ghost" onClick={() => void setPropertyStatus(p.id, p.status === "ACTIVE" ? "INACTIVE" : "ACTIVE").then(reload).catch((e) => toast.error(errorMessage(e)))}>
                  {p.status === "ACTIVE" ? "Deactivate" : "Reactivate"}
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function UnitsPanel({ property, onBack }: { property: Property; onBack: () => void }) {
  const { data, error, loading, reload } = useLoad((signal) => getUnits(property.id, signal));
  const [formError, setFormError] = useState("");
  const listingsLoad = useLoad((signal) => getUnitListings(signal));
  const listingByUnit = new Map((listingsLoad.data ?? []).map((entry) => [entry.unitId, entry]));

  function editListing(listingId: number) {
    try { sessionStorage.setItem(EDIT_LISTING_KEY, String(listingId)); } catch { /* storage unavailable */ }
    writeViewToHistory("properties");
    window.dispatchEvent(new PopStateEvent("popstate"));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    const number = (key: string) => (String(values.get(key) ?? "") === "" ? null : Number(values.get(key)));
    setFormError("");
    try {
      await createUnit(property.id, { unitLabel: String(values.get("unitLabel")), bedrooms: number("bedrooms"), bathrooms: number("bathrooms"), monthlyRent: number("monthlyRent") });
      form.reset();
      toast.success("Unit added");
      reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  const act = (action: Promise<unknown>) => void action.then(reload).catch((e) => toast.error(errorMessage(e)));

  return (
    <>
      <Button variant="ghost" onClick={onBack}>← Back to properties</Button>
      <h2 className="mt-3 text-2xl font-semibold">{property.name}: units</h2>
      <Card className="mt-4 p-5">
        <form onSubmit={submit} className="grid gap-3 sm:grid-cols-5 sm:items-end">
          <Field id="u-label" title="Unit label"><Input id="u-label" name="unitLabel" required maxLength={60} /></Field>
          <Field id="u-bed" title="Bedrooms"><Input id="u-bed" name="bedrooms" type="number" min={0} max={50} /></Field>
          <Field id="u-bath" title="Bathrooms"><Input id="u-bath" name="bathrooms" type="number" min={0} step={0.5} /></Field>
          <Field id="u-rent" title="Monthly rent"><Input id="u-rent" name="monthlyRent" type="number" min={0} step="0.01" /></Field>
          <Button>Add unit</Button>
        </form>
        {formError && <p role="alert" className="mt-3 text-sm text-destructive">{formError}</p>}
      </Card>
      <ErrorNotice message={error} onRetry={reload} />
      {loading && !data ? <Loading /> : data && data.length === 0 ? <Empty title="No units yet" /> : (
        <div className="mt-5 space-y-3">
          {data?.map((unit: Unit) => (
            <Card key={unit.id} className="flex-row flex-wrap items-center justify-between gap-3 p-4">
              <div>
                <p className="font-medium">{unit.unitLabel} <StatusBadge value={unit.status} />{listingByUnit.get(unit.id)?.status === "AVAILABLE" && <span className="ml-2 rounded-full bg-emerald-500/15 px-2 py-0.5 text-xs font-medium text-emerald-700">Published</span>}{listingByUnit.has(unit.id) && listingByUnit.get(unit.id)?.status !== "AVAILABLE" && <span className="ml-2 rounded-full bg-amber-500/15 px-2 py-0.5 text-xs font-medium text-amber-700">Unpublished (listing {listingByUnit.get(unit.id)?.status === "PENDING" ? "pending" : "closed"})</span>}</p>
                <p className="text-sm text-muted-foreground">{unit.bedrooms ?? "–"} bd · {unit.bathrooms ?? "–"} ba · {money(unit.monthlyRent)}</p>
                <p className="mt-1 text-sm">Join code: <code className="rounded bg-secondary px-1.5 py-0.5 font-semibold">{unit.joinCode ?? "—"}</code></p>
              </div>
              <div className="flex flex-wrap gap-2">
                {(() => {
                  const entry = listingByUnit.get(unit.id);
                  const published = entry?.status === "AVAILABLE";
                  if (published) {
                    return <>
                      <Button size="sm" variant="outline" onClick={() => editListing(entry.listingId)}>Edit listing details</Button>
                      <Button size="sm" variant="destructive" onClick={() => void unpublishUnitListing(unit.id).then(() => { toast.success("Unpublished. It is no longer visible in Homes."); listingsLoad.reload(); }).catch((e) => toast.error(errorMessage(e)))}>Unpublish</Button>
                    </>;
                  }
                  if (unit.status !== "VACANT") return null;
                  return <Button size="sm" onClick={() => void publishUnitListing(unit.id).then((created) => { toast.success("Published to Homes. Add the full details next."); listingsLoad.reload(); editListing(created.id); }).catch((e) => toast.error(errorMessage(e)))}>{entry ? "Republish to Homes" : "Publish to Homes"}</Button>;
                })()}
                <Button size="sm" variant="outline" onClick={() => act(regenerateJoinCode(unit.id))}>New join code</Button>
                {unit.status !== "OCCUPIED" && (
                  <Button size="sm" variant="ghost" onClick={() => act(setUnitStatus(unit.id, unit.status === "INACTIVE" ? "VACANT" : "INACTIVE"))}>
                    {unit.status === "INACTIVE" ? "Mark vacant" : "Deactivate"}
                  </Button>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function OccupancySection() {
  const { data, error, loading, reload } = useLoad((signal) => getLandlordOccupancies(undefined, signal));
  const act = (action: Promise<unknown>, done: string) => void action.then(() => { toast.success(done); reload(); }).catch((e) => toast.error(errorMessage(e)));
  if (loading && !data) return <Loading />;
  return (
    <>
      <ErrorNotice message={error} onRetry={reload} />
      {data && data.length === 0 && <Empty title="No occupancy activity" copy="Households can request a unit using its join code from the Housing tab." />}
      <div className="space-y-3">
        {data?.map((o: Occupancy) => (
          <Card key={o.id} className="gap-2 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="font-medium">{o.householdName} → {o.propertyName}, {o.unitLabel}</p>
              <StatusBadge value={o.status} />
            </div>
            <p className="text-sm text-muted-foreground">
              {o.initiatedBy === "HOUSEHOLD" ? "Requested by the household" : "Invited by you"} · {o.members.map((m) => m.name).join(", ") || "No members"}
              {o.moveInDate ? ` · move-in ${o.moveInDate}` : ""}
            </p>
            <div className="flex gap-2">
              {o.status === "PENDING" && o.initiatedBy === "HOUSEHOLD" && (<>
                <Button size="sm" onClick={() => act(approveOccupancy(o.id), "Household approved")}>Approve</Button>
                <Button size="sm" variant="outline" onClick={() => act(declineOccupancy(o.id), "Request declined")}>Decline</Button>
              </>)}
              {o.status === "PENDING" && o.initiatedBy === "LANDLORD" && <Button size="sm" variant="outline" onClick={() => act(declineOccupancy(o.id), "Invitation cancelled")}>Cancel invitation</Button>}
              {o.status === "ACTIVE" && <Button size="sm" variant="outline" onClick={() => act(endOccupancy(o.id), "Occupancy ended")}>End occupancy</Button>}
            </div>
          </Card>
        ))}
      </div>
    </>
  );
}

function RentSection() {
  const [filter, setFilter] = useState<RentStatus | "">("");
  const records = useLoad((signal) => getLandlordRent(filter || undefined, signal));
  const active = useLoad((signal) => getLandlordOccupancies("ACTIVE", signal));
  const [formError, setFormError] = useState("");
  const [paying, setPaying] = useState<number | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    setFormError("");
    try {
      await createRent({
        unitId: Number(values.get("unitId")), amountDue: Number(values.get("amountDue")),
        amountPaid: String(values.get("amountPaid")) === "" ? null : Number(values.get("amountPaid")),
        dueDate: String(values.get("dueDate")), paymentMethod: String(values.get("paymentMethod") ?? "") || null,
        notes: String(values.get("notes") ?? "") || null,
      });
      form.reset();
      toast.success("Rent record saved");
      records.reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  async function recordPayment(event: FormEvent<HTMLFormElement>, record: RentRecord) {
    event.preventDefault();
    const values = new FormData(event.currentTarget);
    try {
      await updateRent(record.id, { amountPaid: Number(values.get("amountPaid")), paymentMethod: String(values.get("paymentMethod") ?? "") || null });
      setPaying(null);
      records.reload();
    } catch (caught) {
      toast.error(errorMessage(caught));
    }
  }

  return (
    <>
      <Card className="gap-1 p-4 text-sm text-muted-foreground">Rent records are entered manually by you. Cribby does not process payments or verify them with a bank.</Card>
      <Card className="mt-4 p-5">
        <h2 className="font-semibold">Add a rent record</h2>
        {active.data && active.data.length === 0 ? <p className="mt-2 text-sm text-muted-foreground">You need a unit with an active household before recording rent.</p> : (
          <form onSubmit={submit} className="mt-3 grid gap-3 sm:grid-cols-3">
            <Field id="r-unit" title="Unit / household"><select id="r-unit" name="unitId" required className={selectClass}>{active.data?.map((o) => <option key={o.id} value={o.unitId}>{o.propertyName} · {o.unitLabel} ({o.householdName})</option>)}</select></Field>
            <Field id="r-due" title="Amount due"><Input id="r-due" name="amountDue" type="number" min="0.01" step="0.01" required /></Field>
            <Field id="r-paid" title="Amount paid"><Input id="r-paid" name="amountPaid" type="number" min="0" step="0.01" /></Field>
            <Field id="r-date" title="Due date"><Input id="r-date" name="dueDate" type="date" required /></Field>
            <Field id="r-method" title="Payment method"><Input id="r-method" name="paymentMethod" maxLength={60} placeholder="Check, Zelle…" /></Field>
            <Field id="r-notes" title="Notes"><Input id="r-notes" name="notes" maxLength={500} /></Field>
            {formError && <p role="alert" className="text-sm text-destructive sm:col-span-3">{formError}</p>}
            <Button className="sm:col-span-3">Save record</Button>
          </form>
        )}
      </Card>
      <div className="mt-6 flex items-center gap-2">
        <label htmlFor="r-filter" className="text-sm font-medium">Status</label>
        <select id="r-filter" className={`${selectClass} max-w-48`} value={filter} onChange={(e) => setFilter(e.target.value as RentStatus | "")}>
          <option value="">All</option>
          {(["PENDING", "PARTIALLY_PAID", "PAID", "OVERDUE"] as const).map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
        <Button variant="ghost" size="sm" onClick={records.reload}>Apply</Button>
      </div>
      <ErrorNotice message={records.error} onRetry={records.reload} />
      {records.loading && !records.data ? <Loading /> : records.data && records.data.length === 0 ? <Empty title="No rent records" /> : (
        <div className="mt-4 space-y-3">
          {records.data?.map((r) => (
            <Card key={r.id} className="gap-2 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">{r.propertyName} · {r.unitLabel} <span className="text-muted-foreground">({r.householdName})</span></p>
                <StatusBadge value={r.status} />
              </div>
              <p className="text-sm text-muted-foreground">Due {r.dueDate}: {money(r.amountDue)} · paid {money(r.amountPaid)} · balance {money(r.balance)}{r.paymentMethod ? ` · ${r.paymentMethod}` : ""}</p>
              {r.status !== "PAID" && (paying === r.id ? (
                <form onSubmit={(e) => void recordPayment(e, r)} className="flex flex-wrap items-end gap-2">
                  <Field id={`pay-${r.id}`} title="Total paid"><Input id={`pay-${r.id}`} name="amountPaid" type="number" min="0" step="0.01" defaultValue={r.amountPaid} required /></Field>
                  <Field id={`pm-${r.id}`} title="Method"><Input id={`pm-${r.id}`} name="paymentMethod" defaultValue={r.paymentMethod ?? ""} /></Field>
                  <Button size="sm">Save</Button><Button size="sm" type="button" variant="ghost" onClick={() => setPaying(null)}>Cancel</Button>
                </form>
              ) : <div><Button size="sm" variant="outline" onClick={() => setPaying(r.id)}>Record payment</Button></div>)}
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function MaintenanceSection() {
  const [filter, setFilter] = useState<MaintenanceStatus | "">("");
  const { data, error, loading, reload } = useLoad((signal) => getLandlordMaintenance(filter || undefined, signal));
  const [openId, setOpenId] = useState<number | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>, request: MaintenanceRequest) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    const status = String(values.get("status") ?? "") as MaintenanceStatus | "";
    const comment = String(values.get("comment") ?? "").trim();
    if (!status && !comment) { toast.error("Choose a status or add a comment."); return; }
    try {
      await updateMaintenance(request.id, { status: status || undefined, comment: comment || undefined });
      toast.success("Request updated");
      form.reset();
      reload();
    } catch (caught) {
      toast.error(errorMessage(caught));
    }
  }

  return (
    <>
      <div className="flex items-center gap-2">
        <label htmlFor="m-filter" className="text-sm font-medium">Status</label>
        <select id="m-filter" className={`${selectClass} max-w-48`} value={filter} onChange={(e) => setFilter(e.target.value as MaintenanceStatus | "")}>
          <option value="">All</option>
          {(["SUBMITTED", ...maintenanceStatuses] as const).map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
        <Button variant="ghost" size="sm" onClick={reload}>Apply</Button>
      </div>
      <ErrorNotice message={error} onRetry={reload} />
      {loading && !data ? <Loading /> : data && data.length === 0 ? <Empty title="No maintenance requests" /> : (
        <div className="mt-4 space-y-3">
          {data?.map((m) => (
            <Card key={m.id} className="gap-2 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">{m.title}</p>
                <div className="flex gap-2"><StatusBadge value={m.urgency} /><StatusBadge value={m.status} /></div>
              </div>
              <p className="text-sm text-muted-foreground">{m.propertyName} · {m.unitLabel} · {label(m.category)} · from {m.submittedByName}</p>
              <p className="text-sm">{m.description}</p>
              <div><Button size="sm" variant="outline" onClick={() => setOpenId(openId === m.id ? null : m.id)}>{openId === m.id ? "Close" : "Update"}</Button></div>
              {openId === m.id && (
                <form onSubmit={(e) => void submit(e, m)} className="grid gap-3 sm:grid-cols-[180px_1fr_auto] sm:items-end">
                  <Field id={`ms-${m.id}`} title="New status"><select id={`ms-${m.id}`} name="status" className={selectClass} defaultValue=""><option value="">Keep {label(m.status)}</option>{maintenanceStatuses.map((s) => <option key={s} value={s}>{label(s)}</option>)}</select></Field>
                  <Field id={`mc-${m.id}`} title="Comment for the tenant"><Input id={`mc-${m.id}`} name="comment" maxLength={1000} /></Field>
                  <Button>Post update</Button>
                </form>
              )}
            </Card>
          ))}
        </div>
      )}
    </>
  );
}
