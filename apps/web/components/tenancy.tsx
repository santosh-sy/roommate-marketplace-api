"use client";

import { FormEvent, useState } from "react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { Empty, ErrorNotice, Field, Loading, SectionTabs, StatusBadge, selectClass, useLoad } from "@/components/housing-ui";
import { getMyGroups } from "@/lib/groups";
import {
  acceptOccupancy, declineTenantOccupancy, errorMessage, getTenantMaintenance, getTenantMaintenanceDetail,
  getTenantOccupancies, getTenantRent, label, maintenanceCategories, maintenanceUrgencies, money,
  requestUnitByCode, submitMaintenance,
  type MaintenanceCategory, type MaintenanceRequest, type MaintenanceUrgency,
} from "@/lib/housing";

type Section = "housing" | "rent" | "maintenance";
const sections = [
  { value: "housing", label: "My housing" },
  { value: "rent", label: "Rent" },
  { value: "maintenance", label: "Maintenance" },
] as const;

export function Tenancy() {
  const [section, setSection] = useState<Section>("housing");
  return (
    <section aria-labelledby="tenancy-title">
      <p className="text-sm font-medium text-primary">Tenant workspace</p>
      <h1 id="tenancy-title" className="mt-1 text-3xl font-semibold tracking-[-0.04em]">Your home</h1>
      <p className="mb-6 mt-2 max-w-2xl text-muted-foreground">Connect your household to a unit, see rent your landlord has recorded, and send maintenance requests.</p>
      <SectionTabs value={section} options={sections} onChange={setSection} ariaLabel="Tenant sections" />
      {section === "housing" && <HousingSection />}
      {section === "rent" && <RentSection />}
      {section === "maintenance" && <MaintenanceSection />}
    </section>
  );
}

function HousingSection() {
  const occupancies = useLoad((signal) => getTenantOccupancies(signal));
  const groups = useLoad((signal) => getMyGroups(signal));
  const [formError, setFormError] = useState("");

  async function request(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    setFormError("");
    try {
      await requestUnitByCode(Number(values.get("householdId")), String(values.get("unitCode")).trim().toUpperCase());
      form.reset();
      toast.success("Request sent to the landlord");
      occupancies.reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  const decide = (action: Promise<unknown>, done: string) => void action.then(() => { toast.success(done); occupancies.reload(); }).catch((e) => toast.error(errorMessage(e)));
  const ownedGroups = groups.data ?? [];

  return (
    <>
      <Card className="p-5">
        <h2 className="font-semibold">Request a unit</h2>
        <p className="mt-1 text-sm text-muted-foreground">Ask your landlord for the unit join code, then request it for one of your households. The landlord must approve before it becomes active.</p>
        {groups.loading && !groups.data ? <p className="mt-3 text-sm text-muted-foreground">Loading households…</p> : ownedGroups.length === 0 ? (
          <p className="mt-3 text-sm text-muted-foreground">Create a roommate group in the Roommates tab first. Your household is your roommate group.</p>
        ) : (
          <form onSubmit={request} className="mt-3 grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
            <Field id="t-household" title="Household"><select id="t-household" name="householdId" required className={selectClass}>{ownedGroups.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}</select></Field>
            <Field id="t-code" title="Unit join code"><Input id="t-code" name="unitCode" required maxLength={20} placeholder="8 characters" /></Field>
            <Button>Send request</Button>
          </form>
        )}
        {formError && <p role="alert" className="mt-3 text-sm text-destructive">{formError}</p>}
      </Card>
      <ErrorNotice message={occupancies.error} onRetry={occupancies.reload} />
      {occupancies.loading && !occupancies.data ? <Loading /> : occupancies.data && occupancies.data.length === 0 ? <Empty title="No housing connections yet" /> : (
        <div className="mt-5 space-y-3">
          {occupancies.data?.map((o) => (
            <Card key={o.id} className="gap-2 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">{o.propertyName}, {o.unitLabel}</p>
                <StatusBadge value={o.status} />
              </div>
              <p className="text-sm text-muted-foreground">{o.propertyAddress} · household {o.householdName}</p>
              {o.status === "PENDING" && o.initiatedBy === "LANDLORD" && (
                <div className="flex gap-2">
                  <Button size="sm" onClick={() => decide(acceptOccupancy(o.id), "You are now connected to this unit")}>Accept invitation</Button>
                  <Button size="sm" variant="outline" onClick={() => decide(declineTenantOccupancy(o.id), "Invitation declined")}>Decline</Button>
                </div>
              )}
              {o.status === "PENDING" && o.initiatedBy === "HOUSEHOLD" && <p className="text-sm text-muted-foreground">Waiting for the landlord to approve.</p>}
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function RentSection() {
  const { data, error, loading, reload } = useLoad((signal) => getTenantRent(signal));
  if (loading && !data) return <Loading />;
  return (
    <>
      <Card className="p-4 text-sm text-muted-foreground">These records are entered by your landlord. They are not verified by Cribby or a bank, and you cannot pay rent through Cribby.</Card>
      <ErrorNotice message={error} onRetry={reload} />
      {data && data.length === 0 ? <Empty title="No rent records yet" /> : (
        <div className="mt-4 space-y-3">
          {data?.map((r) => (
            <Card key={r.id} className="gap-1 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">Due {r.dueDate} · {money(r.amountDue)}</p>
                <StatusBadge value={r.status} />
              </div>
              <p className="text-sm text-muted-foreground">{r.propertyName}, {r.unitLabel} · paid {money(r.amountPaid)} · balance {money(r.balance)}{r.paymentDate ? ` · paid on ${r.paymentDate}` : ""}</p>
              {r.notes && <p className="text-sm">{r.notes}</p>}
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function MaintenanceSection() {
  const requests = useLoad((signal) => getTenantMaintenance(signal));
  const occupancies = useLoad((signal) => getTenantOccupancies(signal));
  const [formError, setFormError] = useState("");
  const [detail, setDetail] = useState<MaintenanceRequest | null>(null);
  const active = (occupancies.data ?? []).filter((o) => o.status === "ACTIVE");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    const urls = String(values.get("attachmentUrls") ?? "").split(/\s+/).map((u) => u.trim()).filter(Boolean);
    setFormError("");
    try {
      await submitMaintenance({
        householdId: Number(values.get("householdId")), category: String(values.get("category")) as MaintenanceCategory,
        urgency: String(values.get("urgency")) as MaintenanceUrgency, title: String(values.get("title")),
        description: String(values.get("description")), attachmentUrls: urls,
      });
      form.reset();
      toast.success("Request sent to your landlord");
      requests.reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  async function open(id: number) {
    if (detail?.id === id) { setDetail(null); return; }
    try { setDetail(await getTenantMaintenanceDetail(id)); } catch (caught) { toast.error(errorMessage(caught)); }
  }

  return (
    <>
      <Card className="p-5">
        <h2 className="font-semibold">New maintenance request</h2>
        {occupancies.loading && !occupancies.data ? <p className="mt-2 text-sm text-muted-foreground">Loading…</p> : active.length === 0 ? (
          <p className="mt-2 text-sm text-muted-foreground">You need an active unit before you can submit a request. Connect to a unit in My housing.</p>
        ) : (
          <form onSubmit={submit} className="mt-3 grid gap-3 sm:grid-cols-3">
            <Field id="mm-house" title="Household / unit"><select id="mm-house" name="householdId" required className={selectClass}>{active.map((o) => <option key={o.id} value={o.householdId}>{o.householdName} · {o.propertyName} {o.unitLabel}</option>)}</select></Field>
            <Field id="mm-cat" title="Category"><select id="mm-cat" name="category" className={selectClass}>{maintenanceCategories.map((c) => <option key={c} value={c}>{label(c)}</option>)}</select></Field>
            <Field id="mm-urg" title="Urgency"><select id="mm-urg" name="urgency" defaultValue="MEDIUM" className={selectClass}>{maintenanceUrgencies.map((u) => <option key={u} value={u}>{label(u)}</option>)}</select></Field>
            <div className="sm:col-span-3"><Field id="mm-title" title="Title"><Input id="mm-title" name="title" required maxLength={120} /></Field></div>
            <div className="sm:col-span-3"><Field id="mm-desc" title="What is wrong?"><Textarea id="mm-desc" name="description" required maxLength={2000} /></Field></div>
            <div className="sm:col-span-3"><Field id="mm-photos" title="Photo links (https, up to 5, separated by spaces)"><Input id="mm-photos" name="attachmentUrls" placeholder="https://…" /></Field></div>
            {formError && <p role="alert" className="text-sm text-destructive sm:col-span-3">{formError}</p>}
            <Button className="sm:col-span-3">Submit request</Button>
          </form>
        )}
      </Card>
      <ErrorNotice message={requests.error} onRetry={requests.reload} />
      {requests.loading && !requests.data ? <Loading /> : requests.data && requests.data.length === 0 ? <Empty title="No requests yet" /> : (
        <div className="mt-5 space-y-3">
          {requests.data?.map((m) => (
            <Card key={m.id} className="gap-2 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">{m.title}</p>
                <div className="flex gap-2"><StatusBadge value={m.urgency} /><StatusBadge value={m.status} /></div>
              </div>
              <p className="text-sm text-muted-foreground">{m.propertyName}, {m.unitLabel} · {label(m.category)} · sent {new Date(m.createdAt).toLocaleDateString()}</p>
              <div><Button size="sm" variant="outline" onClick={() => void open(m.id)}>{detail?.id === m.id ? "Hide history" : "View history"}</Button></div>
              {detail?.id === m.id && (
                <ol className="mt-1 space-y-2 border-l pl-4 text-sm">
                  {detail.updates.map((u) => (
                    <li key={u.id}><StatusBadge value={u.status} /> <span className="text-muted-foreground">{u.actorName} · {new Date(u.createdAt).toLocaleString()}</span>{u.comment && <p className="mt-1">{u.comment}</p>}</li>
                  ))}
                </ol>
              )}
            </Card>
          ))}
        </div>
      )}
    </>
  );
}
