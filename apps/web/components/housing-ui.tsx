"use client";

import { useEffect, useState } from "react";
import { LoaderCircle } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Card } from "@/components/ui/card";
import { Label } from "@/components/ui/label";
import { errorMessage, label } from "@/lib/housing";

/** Loads data on mount and whenever reload() is called. Errors are surfaced as a string. */
export function useLoad<T>(loader: (signal: AbortSignal) => Promise<T>) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [tick, setTick] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    loader(controller.signal)
      .then((result) => {
        if (controller.signal.aborted) return;
        setData(result);
        setError("");
      })
      .catch((caught) => {
        if (!controller.signal.aborted) setError(errorMessage(caught));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
    // The loader closes over props; reload is driven explicitly by `tick`.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tick]);

  return {
    data,
    error,
    loading,
    reload: () => {
      setLoading(true);
      setTick((value) => value + 1);
    },
  };
}

export function Loading({ text = "Loading…" }: { text?: string }) {
  return (
    <Card className="mt-6 flex-row items-center justify-center gap-2 p-8 text-sm text-muted-foreground">
      <LoaderCircle className="size-4 animate-spin" />{text}
    </Card>
  );
}

export function ErrorNotice({ message, onRetry }: { message: string; onRetry?: () => void }) {
  if (!message) return null;
  return (
    <Card role="alert" className="mt-4 flex-row items-center justify-between gap-3 border-destructive/30 p-4 text-sm text-destructive">
      <span>{message}</span>
      {onRetry && <button type="button" className="font-medium underline" onClick={onRetry}>Try again</button>}
    </Card>
  );
}

export function Empty({ title, copy }: { title: string; copy?: string }) {
  return (
    <Card className="mt-6 items-center p-8 text-center">
      <h2 className="font-semibold">{title}</h2>
      {copy && <p className="max-w-md text-sm text-muted-foreground">{copy}</p>}
    </Card>
  );
}

const statusTone: Record<string, string> = {
  PAID: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200",
  ACTIVE: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200",
  RESOLVED: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200",
  OVERDUE: "bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-200",
  EMERGENCY: "bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-200",
  HIGH: "bg-orange-100 text-orange-800 dark:bg-orange-950 dark:text-orange-200",
  PARTIALLY_PAID: "bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-200",
  PENDING: "bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-200",
  SUBMITTED: "bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-200",
  IN_PROGRESS: "bg-blue-100 text-blue-800 dark:bg-blue-950 dark:text-blue-200",
  ACKNOWLEDGED: "bg-blue-100 text-blue-800 dark:bg-blue-950 dark:text-blue-200",
};

export function StatusBadge({ value }: { value: string }) {
  return <Badge variant="outline" className={`border-transparent ${statusTone[value] ?? "bg-secondary text-secondary-foreground"}`}>{label(value)}</Badge>;
}

export function Stat({ title, value, hint }: { title: string; value: string | number; hint?: string }) {
  return (
    <Card className="gap-1 p-5">
      <p className="text-sm text-muted-foreground">{title}</p>
      <p className="text-3xl font-semibold tracking-tight">{value}</p>
      {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
    </Card>
  );
}

export function Field({ id, title, children }: { id: string; title: string; children: React.ReactNode }) {
  return <div className="space-y-1.5"><Label htmlFor={id}>{title}</Label>{children}</div>;
}

export const selectClass = "h-10 w-full rounded-md border border-input bg-background px-3 text-sm outline-none focus-visible:ring-2 focus-visible:ring-ring";

export function SectionTabs<T extends string>({ value, options, onChange, ariaLabel }: { value: T; options: readonly { value: T; label: string }[]; onChange: (value: T) => void; ariaLabel: string }) {
  return (
    <div className="mb-6 inline-flex flex-wrap gap-1 rounded-xl bg-secondary p-1" role="tablist" aria-label={ariaLabel}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="tab"
          aria-selected={value === option.value}
          onClick={() => onChange(option.value)}
          className={`h-9 rounded-lg px-3 text-sm font-medium transition ${value === option.value ? "bg-card text-foreground shadow-sm" : "text-muted-foreground hover:text-foreground"}`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
