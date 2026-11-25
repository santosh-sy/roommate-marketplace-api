"use client";

import Image from "next/image";
import { useEffect, useState, type ReactNode } from "react";
import { ArrowRight, Building2, CircleCheck, Clock3, LoaderCircle, Plus, RefreshCw, UserRound } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { getMyListings, type OwnerListing } from "@/lib/listings";

type LandlordDestination = "properties" | "listings" | "messages" | "profile";

export function LandlordOverview({ firstName, onNavigate }: { firstName: string; onNavigate: (tab: LandlordDestination) => void }) {
  const [listings, setListings] = useState<OwnerListing[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    void getMyListings(controller.signal)
      .then((value) => {
        if (controller.signal.aborted) return;
        setListings(value);
        setError("");
      })
      .catch((caught) => {
        if (!controller.signal.aborted) setError(caught instanceof Error ? caught.message : "Unable to load your listings.");
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [reloadKey]);

  const available = listings.filter((listing) => listing.status === "AVAILABLE").length;
  const pending = listings.filter((listing) => listing.status === "PENDING").length;
  const occupied = listings.filter((listing) => listing.status === "OCCUPIED").length;
  const recent = [...listings].sort((left, right) => Date.parse(right.updatedAt) - Date.parse(left.updatedAt)).slice(0, 3);

  return <>
    <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <p className="text-sm font-medium text-primary">Your Cribby workspace</p>
        <h1 className="mt-1 text-3xl font-semibold tracking-[-0.045em] sm:text-4xl">Welcome, {firstName}.</h1>
        <p className="mt-3 max-w-2xl text-sm leading-6 text-muted-foreground">Keep your properties current so students can find a home that fits.</p>
      </div>
      <Button onClick={() => onNavigate("properties")} className="h-11 rounded-full px-5 shadow-sm"><Plus />Manage properties</Button>
    </div>

    <div className="mt-8 grid gap-4 xl:grid-cols-[minmax(0,1.45fr)_minmax(300px,.75fr)]">
      <Card className="relative min-h-[330px] overflow-hidden border-0 bg-zinc-950 p-0 text-white shadow-[0_28px_70px_rgba(15,23,42,.16)]">
        <Image src="/images/cribby-columbus-apartment.png" alt="Bright apartment living room" fill className="object-cover opacity-80" sizes="(max-width: 1280px) 100vw, 760px" />
        <div className="absolute inset-0 bg-[linear-gradient(90deg,rgba(5,12,25,.88),rgba(5,12,25,.28)_65%,rgba(5,12,25,.1))]" />
        <div className="relative flex h-full min-h-[330px] max-w-xl flex-col justify-between p-6 sm:p-8">
          <Badge className="w-fit border-white/20 bg-white/14 text-white backdrop-blur-md" variant="outline"><Building2 className="size-3" />Property workspace</Badge>
          <div><p className="text-sm font-medium text-blue-100">Your listings, in one place</p><h2 className="mt-2 text-3xl font-semibold tracking-[-0.045em] sm:text-4xl">Make every home feel ready.</h2><p className="mt-3 max-w-md text-sm leading-6 text-zinc-200">Publish accurate details, add photos, and update availability as your properties change.</p><Button onClick={() => onNavigate("listings")} className="mt-5 h-11 rounded-full bg-white px-5 text-zinc-950 hover:bg-zinc-100">Open my listings <ArrowRight /></Button></div>
        </div>
      </Card>
      <Card className="gap-5 border-border/70 bg-card/90 p-6 shadow-[0_18px_50px_rgba(15,23,42,.06)]">
        <div className="flex items-start justify-between"><div><p className="text-sm font-medium text-muted-foreground">Portfolio at a glance</p><p className="mt-1 text-2xl font-semibold tracking-[-0.04em]">{loading ? "Loading…" : error ? "Unavailable" : `${listings.length} ${listings.length === 1 ? "listing" : "listings"}`}</p></div><div className="grid size-11 place-items-center rounded-2xl bg-blue-50 text-primary dark:bg-blue-950/40"><Building2 className="size-5" /></div></div>
        {loading ? <p role="status" className="flex items-center gap-2 text-sm text-muted-foreground"><LoaderCircle className="size-4 animate-spin" />Loading your properties…</p> : error ? <div role="alert" className="space-y-3"><p className="text-sm text-destructive">{error}</p><Button variant="outline" onClick={() => { setLoading(true); setReloadKey((value) => value + 1); }}><RefreshCw />Try again</Button></div> : <div className="grid grid-cols-3 gap-2 text-center"><StatusCount label="Available" count={available} icon={<CircleCheck className="size-4" />} /><StatusCount label="Pending" count={pending} icon={<Clock3 className="size-4" />} /><StatusCount label="Occupied" count={occupied} icon={<Building2 className="size-4" />} /></div>}
        <p className="text-sm leading-6 text-muted-foreground">Only available listings appear in student housing searches. Update a listing when its availability changes.</p>
      </Card>
    </div>

    <div className="mt-10 flex flex-wrap items-end justify-between gap-4"><div><h2 className="text-2xl font-semibold tracking-[-0.035em]">Your recent listings</h2><p className="mt-1 text-sm text-muted-foreground">Review what students can currently find and what needs an update.</p></div><Button variant="ghost" onClick={() => onNavigate("listings")}>View all listings <ArrowRight /></Button></div>
    {!loading && !error && recent.length === 0 ? <Card className="mt-5 items-start gap-4 p-6"><Building2 className="size-6 text-primary" /><h3 className="font-semibold">Start with your first listing</h3><p className="text-sm text-muted-foreground">Add the location, price, availability, and photos students need to make a decision.</p><Button variant="outline" onClick={() => onNavigate("listings")}>Create a listing <ArrowRight /></Button></Card> : null}
    {!loading && !error && recent.length > 0 ? <div className="mt-5 grid gap-4 lg:grid-cols-3">{recent.map((listing) => <Card key={listing.id} className="gap-4 border-border/70 p-5"><div className="flex items-start justify-between gap-3"><span className="grid size-11 shrink-0 place-items-center rounded-2xl bg-secondary text-primary"><Building2 className="size-5" /></span><Badge variant={listing.status === "AVAILABLE" ? "default" : "secondary"}>{listing.status.toLowerCase()}</Badge></div><div className="min-w-0"><h3 className="truncate font-semibold">{listing.title}</h3><p className="mt-1 text-sm text-muted-foreground">{listing.city} · ${Number(listing.monthlyRent).toLocaleString()}/month</p></div><Button variant="outline" onClick={() => onNavigate("listings")}>Manage listing <ArrowRight /></Button></Card>)}</div> : null}

    <div className="mt-10 flex items-end justify-between"><div><h2 className="text-2xl font-semibold tracking-[-0.035em]">Your account</h2><p className="mt-1 text-sm text-muted-foreground">Keep your contact details up to date.</p></div></div>
    <Card className="mt-5 flex-row items-center justify-between gap-4 p-5"><div className="flex items-center gap-3"><span className="grid size-11 place-items-center rounded-2xl bg-secondary text-primary"><UserRound className="size-5" /></span><div><h3 className="font-semibold">Profile and security</h3><p className="text-sm text-muted-foreground">Edit your profile or change your password.</p></div></div><Button variant="outline" onClick={() => onNavigate("profile")}>Open profile</Button></Card>
  </>;
}

function StatusCount({ label, count, icon }: { label: string; count: number; icon: ReactNode }) {
  return <div className="rounded-xl bg-secondary/70 px-2 py-3"><span className="flex justify-center text-primary">{icon}</span><p className="mt-2 text-xl font-semibold">{count}</p><p className="text-xs text-muted-foreground">{label}</p></div>;
}
