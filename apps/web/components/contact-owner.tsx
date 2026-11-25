"use client";

import { useState, type FormEvent } from "react";
import { LoaderCircle, Send } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { sendConversationMessage, startConversation } from "@/lib/conversations";

export function ContactOwner({ listingId, listingTitle, onSent }: { listingId: number; listingTitle: string; onSent: (conversationId: number) => void }) {
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const content = draft.trim();
    if (!content || sending) return;
    setSending(true);
    setError("");
    try {
      const conversation = await startConversation(listingId);
      await sendConversationMessage(conversation.conversationId, content);
      setDraft("");
      setOpen(false);
      onSent(conversation.conversationId);
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to send your inquiry.");
    } finally {
      setSending(false);
    }
  }

  return <Dialog open={open} onOpenChange={(next) => { if (!sending) { setOpen(next); if (!next) setError(""); } }}><DialogTrigger asChild><Button className="w-full"><Send />Contact owner</Button></DialogTrigger><DialogContent><form onSubmit={(event) => void submit(event)}><DialogHeader><DialogTitle>Ask about this home</DialogTitle><DialogDescription>Your message about {listingTitle} will be sent to the listing owner. You can continue the conversation in Messages.</DialogDescription></DialogHeader><div className="py-5"><Label htmlFor="inquiry-message">Your message</Label><Textarea id="inquiry-message" value={draft} onChange={(event) => setDraft(event.target.value)} required maxLength={3000} placeholder="Hi, is this home still available?" className="mt-2 min-h-28" />{error && <p role="alert" className="mt-2 text-sm text-destructive">{error}</p>}</div><DialogFooter><Button type="button" variant="outline" disabled={sending} onClick={() => setOpen(false)}>Cancel</Button><Button type="submit" disabled={sending || !draft.trim()}>{sending ? <LoaderCircle className="animate-spin" /> : <Send />}{sending ? "Sending…" : "Send inquiry"}</Button></DialogFooter></form></DialogContent></Dialog>;
}
