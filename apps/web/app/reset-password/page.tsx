"use client";

import { FormEvent, Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { errorMessage, requestPasswordReset, resetPassword } from "@/lib/housing";

function ResetPasswordForm() {
  const token = useSearchParams().get("token");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);

  async function requestLink(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    const email = String(new FormData(event.currentTarget).get("email"));
    try {
      const response = await requestPasswordReset(email);
      setMessage(response.message);
      setDone(true);
    } catch (caught) {
      setError(errorMessage(caught));
    } finally {
      setSubmitting(false);
    }
  }

  async function choosePassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const password = String(data.get("password"));
    if (password.length < 12) { setError("Password must be at least 12 characters."); return; }
    if (password !== String(data.get("confirmPassword"))) { setError("Passwords do not match."); return; }
    setSubmitting(true);
    setError("");
    try {
      const response = await resetPassword(token ?? "", password);
      setMessage(response.message);
      setDone(true);
    } catch (caught) {
      setError(errorMessage(caught));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="grid min-h-screen place-items-center bg-background px-4 py-10">
      <Card className="w-full max-w-md gap-4 p-8">
        <h1 className="text-2xl font-semibold tracking-tight">{token ? "Choose a new password" : "Reset your password"}</h1>
        {done ? (
          <>
            <p role="status" className="text-sm text-muted-foreground">{message}</p>
            <Link href="/" className="text-sm font-medium text-primary hover:underline">Back to sign in</Link>
          </>
        ) : token ? (
          <form onSubmit={choosePassword} className="space-y-4">
            <div className="space-y-1.5"><Label htmlFor="password">New password</Label><Input id="password" name="password" type="password" autoComplete="new-password" minLength={12} required /></div>
            <div className="space-y-1.5"><Label htmlFor="confirmPassword">Confirm password</Label><Input id="confirmPassword" name="confirmPassword" type="password" autoComplete="new-password" minLength={12} required /></div>
            {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
            <Button className="w-full" disabled={submitting}>{submitting ? "Saving…" : "Set new password"}</Button>
          </form>
        ) : (
          <form onSubmit={requestLink} className="space-y-4">
            <p className="text-sm text-muted-foreground">Enter your account email and we will send a reset link if an account exists.</p>
            <div className="space-y-1.5"><Label htmlFor="email">Email address</Label><Input id="email" name="email" type="email" autoComplete="email" required /></div>
            {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
            <Button className="w-full" disabled={submitting}>{submitting ? "Sending…" : "Send reset link"}</Button>
            <Link href="/" className="block text-center text-sm text-muted-foreground hover:underline">Back to sign in</Link>
          </form>
        )}
      </Card>
    </main>
  );
}

export default function ResetPasswordPage() {
  return <Suspense fallback={null}><ResetPasswordForm /></Suspense>;
}
