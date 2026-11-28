"use client";

import { FormEvent, useState } from "react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Empty, ErrorNotice, Field, Loading, SectionTabs, StatusBadge, selectClass, useLoad } from "@/components/housing-ui";
import { errorMessage, label } from "@/lib/housing";
import {
  createUniversityDomain, getAdminReports, getUniversityDomains, setUniversityDomainActive, updateReportStatus,
  type ReportStatus,
} from "@/lib/social";

type Section = "reports" | "domains";
const sections = [
  { value: "reports", label: "Reports" },
  { value: "domains", label: "University domains" },
] as const;
const reportStatuses: ReportStatus[] = ["OPEN", "REVIEWED", "RESOLVED", "DISMISSED"];

export function AdminPanel() {
  const [section, setSection] = useState<Section>("reports");
  return (
    <section aria-labelledby="admin-title">
      <p className="text-sm font-medium text-primary">Administration</p>
      <h1 id="admin-title" className="mt-1 text-3xl font-semibold tracking-[-0.04em]">Admin</h1>
      <p className="mb-6 mt-2 text-muted-foreground">Review user reports and manage the university email domains tenants may sign up with.</p>
      <SectionTabs value={section} options={sections} onChange={setSection} ariaLabel="Admin sections" />
      {section === "reports" ? <ReportsSection /> : <DomainsSection />}
    </section>
  );
}

function ReportsSection() {
  const [filter, setFilter] = useState<ReportStatus | "">("OPEN");
  const { data, error, loading, reload } = useLoad((signal) => getAdminReports(filter || undefined, signal));

  const change = (id: number, status: ReportStatus) =>
    void updateReportStatus(id, status).then(() => { toast.success(`Marked ${label(status).toLowerCase()}`); reload(); }).catch((e) => toast.error(errorMessage(e)));

  return (
    <>
      <div className="flex items-center gap-2">
        <label htmlFor="rep-filter" className="text-sm font-medium">Status</label>
        <select id="rep-filter" className={`${selectClass} max-w-48`} value={filter} onChange={(e) => setFilter(e.target.value as ReportStatus | "")}>
          <option value="">All</option>
          {reportStatuses.map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
        <Button variant="ghost" size="sm" onClick={reload}>Apply</Button>
      </div>
      <ErrorNotice message={error} onRetry={reload} />
      {loading && !data ? <Loading /> : data && data.length === 0 ? <Empty title="No reports" /> : (
        <div className="mt-4 space-y-3">
          {data?.map((r) => (
            <Card key={r.id} className="gap-2 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-medium">{label(r.reportType)} report #{r.id}</p>
                <StatusBadge value={r.status} />
              </div>
              <p className="text-sm">{r.reason}</p>
              <p className="text-xs text-muted-foreground">
                From {r.reporter?.displayName ?? "unknown"} ({r.reporter?.email ?? "—"})
                {r.reportedUser ? ` · about ${r.reportedUser.displayName ?? "user"} (${r.reportedUser.email})` : ""}
                {r.reportedListing ? ` · listing “${r.reportedListing.title}”` : ""}
                {` · ${new Date(r.createdAt).toLocaleString()}`}
              </p>
              <div className="flex flex-wrap gap-2">
                {reportStatuses.filter((s) => s !== r.status).map((s) => <Button key={s} size="sm" variant="outline" onClick={() => change(r.id, s)}>Mark {label(s).toLowerCase()}</Button>)}
              </div>
            </Card>
          ))}
        </div>
      )}
    </>
  );
}

function DomainsSection() {
  const { data, error, loading, reload } = useLoad((signal) => getUniversityDomains(signal));
  const [formError, setFormError] = useState("");

  async function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = new FormData(form);
    setFormError("");
    try {
      await createUniversityDomain(String(values.get("domain")).trim(), String(values.get("universityName")).trim());
      form.reset();
      toast.success("Domain added");
      reload();
    } catch (caught) {
      setFormError(errorMessage(caught));
    }
  }

  return (
    <>
      <Card className="p-5">
        <form onSubmit={add} className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
          <Field id="d-domain" title="Email domain"><Input id="d-domain" name="domain" required placeholder="osu.edu" /></Field>
          <Field id="d-name" title="University name"><Input id="d-name" name="universityName" required maxLength={160} /></Field>
          <Button>Add domain</Button>
        </form>
        {formError && <p role="alert" className="mt-3 text-sm text-destructive">{formError}</p>}
      </Card>
      <ErrorNotice message={error} onRetry={reload} />
      {loading && !data ? <Loading /> : data && data.length === 0 ? <Empty title="No domains yet" /> : (
        <div className="mt-4 space-y-2">
          {data?.map((d) => (
            <Card key={d.id} className="flex-row flex-wrap items-center justify-between gap-3 p-4">
              <div><p className="font-medium">{d.domain}</p><p className="text-sm text-muted-foreground">{d.universityName}</p></div>
              <div className="flex items-center gap-2">
                <StatusBadge value={d.active ? "ACTIVE" : "INACTIVE"} />
                <Button size="sm" variant="outline" onClick={() => void setUniversityDomainActive(d.id, !d.active).then(reload).catch((e) => toast.error(errorMessage(e)))}>{d.active ? "Deactivate" : "Activate"}</Button>
              </div>
            </Card>
          ))}
        </div>
      )}
    </>
  );
}
