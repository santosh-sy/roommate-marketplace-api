"use client";

import { useState } from "react";
import { ShieldCheck } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { ReportForm } from "@/components/report-form";
import { errorMessage } from "@/lib/housing";
import { writeViewToHistory } from "@/lib/navigation";
import { OPEN_CONVERSATION_KEY, startConversation } from "@/lib/social";

/** Sidebar on the listing page: start a conversation with the lister, or report the listing. */
export function ContactPanel({ listingId }: { listingId: number }) {
  const [busy, setBusy] = useState(false);

  async function contact() {
    setBusy(true);
    try {
      const conversation = await startConversation(listingId);
      try { sessionStorage.setItem(OPEN_CONVERSATION_KEY, String(conversation.conversationId)); } catch { /* storage unavailable */ }
      writeViewToHistory("messages");
      window.dispatchEvent(new PopStateEvent("popstate"));
    } catch (caught) {
      toast.error(errorMessage(caught));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <ShieldCheck className="size-7 text-primary" />
      <div>
        <h2 className="text-xl font-semibold">Interested in this home?</h2>
        <p className="mt-2 text-sm leading-6 text-muted-foreground">Send the lister a message to ask questions. Cribby does not verify or grant permission to rent or sublet; confirm approval with the landlord.</p>
      </div>
      <Button disabled={busy} onClick={() => void contact()}>{busy ? "Opening chat…" : "Message the lister"}</Button>
      <ReportForm target={{ reportType: "LISTING", reportedListingId: listingId }} subject="this listing" />
    </>
  );
}
