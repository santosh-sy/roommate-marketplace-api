"use client";

import { useEffect, useState, type FormEvent } from "react";
import { Bell, X } from "lucide-react";
import { getApiBaseUrl } from "@/lib/auth";

const DISMISS_KEY = "cribby.launch-updates.dismissed";

export function LaunchSignup() {
  const [open, setOpen] = useState(false);
  const [email, setEmail] = useState("");
  const [status, setStatus] = useState<"idle" | "sending" | "success" | "error">("idle");
  useEffect(() => {
    try {
      if (!localStorage.getItem(DISMISS_KEY)) {
        const timer = window.setTimeout(() => setOpen(true), 3000);
        return () => window.clearTimeout(timer);
      }
    } catch { /* Still allow visitors to open the popup manually. */ }
  }, []);

  function dismiss() {
    setOpen(false);
    try { localStorage.setItem(DISMISS_KEY, "1"); } catch { /* Preferences are optional. */ }
  }
  async function subscribe(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setStatus("sending");
    try {
      const response = await fetch(`${getApiBaseUrl()}/api/launch-updates/subscribe`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: email.trim() }), signal: AbortSignal.timeout(10000),
      });
      if (!response.ok) throw new Error("Signup failed");
      setStatus("success");
      try { localStorage.setItem(DISMISS_KEY, "1"); } catch { /* Signup is already saved. */ }
    } catch { setStatus("error"); }
  }

  return <aside className="fixed bottom-4 right-4 z-50 w-[min(22rem,calc(100vw-2rem))]" aria-label="Cribby launch updates">
    {open ? <div className="rounded-2xl border border-border bg-card p-5 text-card-foreground shadow-2xl">
      <div className="flex items-start justify-between gap-3"><div className="flex items-center gap-2 text-primary"><Bell className="size-5" aria-hidden="true" /><h2 className="font-semibold text-foreground">Be first to hear from Cribby</h2></div><button type="button" onClick={dismiss} aria-label="Close launch updates" className="rounded-md p-1 text-muted-foreground hover:bg-secondary focus-visible:ring-2 focus-visible:ring-ring"><X className="size-4" /></button></div>
      {status === "success" ? <p role="status" className="mt-4 text-sm">You’re on the list! We’ll email you about the public beta and launch.</p> : <><p className="mt-3 text-sm leading-6 text-muted-foreground">Would you like an email when our public beta or launch is ready?</p><form onSubmit={subscribe} className="mt-4 space-y-3"><label htmlFor="launch-email" className="block text-sm font-medium">Email address</label><input id="launch-email" type="email" autoComplete="email" required maxLength={254} value={email} onChange={e => setEmail(e.target.value)} placeholder="you@example.com" className="h-11 w-full rounded-xl border border-input bg-background px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring" /><p className="text-xs leading-5 text-muted-foreground">By subscribing, you agree to receive Cribby beta and launch updates. You can unsubscribe from any email.</p>{status === "error" && <p role="alert" className="text-sm text-destructive">We couldn’t save your signup. Please try again.</p>}<button type="submit" disabled={status === "sending"} className="h-11 w-full rounded-xl bg-primary px-4 text-sm font-semibold text-primary-foreground disabled:opacity-60">{status === "sending" ? "Signing up…" : "Notify me"}</button></form></>}
    </div> : <button type="button" onClick={() => setOpen(true)} className="ml-auto flex items-center gap-2 rounded-full bg-primary px-4 py-3 text-sm font-semibold text-primary-foreground shadow-lg focus-visible:ring-2 focus-visible:ring-ring"><Bell className="size-4" /> Get launch updates</button>}
  </aside>;
}
