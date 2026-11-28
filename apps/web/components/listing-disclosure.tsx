"use client";

import { FormEvent, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { selectClass } from "@/components/housing-ui";
import {
  approvalLabels, listingTypeLabels, updateListingDisclosure,
  type LandlordApproval, type ListingType, type OwnerListing,
} from "@/lib/listings";

export function DisclosureButton({ listing, onSaved }: { listing: OwnerListing; onSaved: (listing: OwnerListing) => void }) {
  const [open, setOpen] = useState(false);
  const [listingType, setListingType] = useState<ListingType>(listing.listingType ?? "ROOM_AVAILABLE");
  const [approval, setApproval] = useState<LandlordApproval>(listing.landlordApproval ?? "NOT_DISCLOSED");
  const [notes, setNotes] = useState(listing.approvalNotes ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (listingType === "SUBLEASE" && approval === "NOT_DISCLOSED") {
      setError("A sublease must state whether landlord approval is required.");
      return;
    }
    setBusy(true); setError("");
    try {
      const saved = await updateListingDisclosure(listing.id, { listingType, landlordApproval: approval, approvalNotes: notes.trim() || null });
      onSaved(saved);
      setOpen(false);
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to save disclosure.");
    } finally { setBusy(false); }
  }

  return <>
    <Button variant="outline" onClick={() => setOpen(true)}>Sublease &amp; approval</Button>
    <Dialog open={open} onOpenChange={(next) => { if (!busy) setOpen(next); }}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Sublease and landlord approval</DialogTitle>
          <DialogDescription>Be upfront about whether this is a sublease and whether the landlord has approved it. Subleasing without required approval can breach a lease.</DialogDescription>
        </DialogHeader>
        <form onSubmit={(event) => void submit(event)} className="space-y-4">
          <div>
            <Label htmlFor={`type-${listing.id}`}>Listing type</Label>
            <select id={`type-${listing.id}`} className={selectClass} value={listingType} onChange={(e) => setListingType(e.target.value as ListingType)}>
              {(Object.keys(listingTypeLabels) as ListingType[]).map((key) => <option key={key} value={key}>{listingTypeLabels[key]}</option>)}
            </select>
          </div>
          <div>
            <Label htmlFor={`approval-${listing.id}`}>Landlord approval</Label>
            <select id={`approval-${listing.id}`} className={selectClass} value={approval} onChange={(e) => setApproval(e.target.value as LandlordApproval)}>
              {(Object.keys(approvalLabels) as LandlordApproval[]).map((key) => <option key={key} value={key}>{approvalLabels[key]}</option>)}
            </select>
          </div>
          <div>
            <Label htmlFor={`notes-${listing.id}`}>Notes (optional)</Label>
            <Textarea id={`notes-${listing.id}`} maxLength={500} value={notes} onChange={(e) => setNotes(e.target.value)} />
          </div>
          {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
          <DialogFooter>
            <Button type="button" variant="outline" disabled={busy} onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" disabled={busy}>{busy ? "Saving…" : "Save disclosure"}</Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  </>;
}

export function DisclosureNotice({ listing }: { listing: { listingType?: ListingType; landlordApproval?: LandlordApproval; approvalNotes?: string | null; legalNotice?: string | null } }) {
  if (listing.listingType !== "SUBLEASE" && (!listing.landlordApproval || listing.landlordApproval === "NOT_DISCLOSED")) return null;
  return <div className="rounded-lg border border-amber-500/40 bg-amber-500/10 p-4 text-sm" role="note">
    <p className="font-semibold">{listing.listingType ? listingTypeLabels[listing.listingType] : "Listing"}{listing.landlordApproval ? ` · ${approvalLabels[listing.landlordApproval]}` : ""}</p>
    {listing.approvalNotes && <p className="mt-1">{listing.approvalNotes}</p>}
    {listing.legalNotice && <p className="mt-2 text-xs text-muted-foreground">{listing.legalNotice}</p>}
  </div>;
}
