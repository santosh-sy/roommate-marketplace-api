"use client";

import { FormEvent, useState } from "react";
import { Flag } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/housing";
import { createReport, type ReportType } from "@/lib/social";

type Target = { reportType: ReportType; reportedUserId?: number; reportedListingId?: number };

/** A small "Report" toggle that expands into a reason form. */
export function ReportForm({ target, subject }: { target: Target; subject: string }) {
  const [open, setOpen] = useState(false);
  const [error, setError] = useState("");
  const [sent, setSent] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const reason = String(new FormData(event.currentTarget).get("reason") ?? "").trim();
    if (reason.length < 10) { setError("Please describe the problem in at least 10 characters."); return; }
    setError("");
    try {
      await createReport({ ...target, reason });
      setSent(true);
      setOpen(false);
      toast.success("Report sent to the Cribby team");
    } catch (caught) {
      setError(errorMessage(caught));
    }
  }

  if (sent) return <p className="text-sm text-muted-foreground">Thanks, your report about {subject} was submitted.</p>;
  if (!open) {
    return <Button type="button" variant="ghost" size="sm" onClick={() => setOpen(true)}><Flag />Report {subject}</Button>;
  }
  return (
    <form onSubmit={submit} className="space-y-2 rounded-xl border p-3">
      <label htmlFor={`report-${target.reportType}`} className="text-sm font-medium">What is wrong with {subject}?</label>
      <Textarea id={`report-${target.reportType}`} name="reason" maxLength={1000} required />
      {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
      <div className="flex gap-2"><Button size="sm">Send report</Button><Button size="sm" type="button" variant="ghost" onClick={() => setOpen(false)}>Cancel</Button></div>
    </form>
  );
}
