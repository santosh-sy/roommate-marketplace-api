"use client";

import { FormEvent, useCallback, useEffect, useRef, useState } from "react";
import { Send } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Empty, ErrorNotice, Loading, useLoad } from "@/components/housing-ui";
import { ReportForm } from "@/components/report-form";
import { errorMessage } from "@/lib/housing";
import { OPEN_CONVERSATION_KEY, getConversations, getMessages, sendMessage, type Conversation, type Message } from "@/lib/social";

const POLL_MS = 8000;

export function Messages({ currentUserId }: { currentUserId: number }) {
  const conversations = useLoad((signal) => getConversations(signal));
  const [selectedId, setSelectedId] = useState<number | null>(() => {
    if (typeof window === "undefined") return null;
    try {
      const stored = sessionStorage.getItem(OPEN_CONVERSATION_KEY);
      if (stored) sessionStorage.removeItem(OPEN_CONVERSATION_KEY);
      return stored ? Number(stored) : null;
    } catch {
      return null;
    }
  });

  const list = conversations.data ?? [];
  const selected = list.find((c) => c.conversationId === selectedId) ?? null;

  return (
    <section aria-labelledby="messages-title">
      <p className="text-sm font-medium text-primary">Inbox</p>
      <h1 id="messages-title" className="mt-1 text-3xl font-semibold tracking-[-0.04em]">Messages</h1>
      <p className="mb-6 mt-2 text-muted-foreground">Conversations with roommates and listing owners. Be careful sharing personal details and never send money to someone you have not met.</p>
      <ErrorNotice message={conversations.error} onRetry={conversations.reload} />
      {conversations.loading && !conversations.data ? <Loading /> : list.length === 0 ? (
        <Empty title="No conversations yet" copy="Message a roommate or a listing owner to start a conversation." />
      ) : (
        <div className="grid gap-4 lg:grid-cols-[320px_minmax(0,1fr)]">
          <Card className="gap-1 p-2">
            {list.map((c) => (
              <button
                key={c.conversationId}
                type="button"
                onClick={() => setSelectedId(c.conversationId)}
                className={`rounded-lg px-3 py-2 text-left transition ${selectedId === c.conversationId ? "bg-primary text-primary-foreground" : "hover:bg-secondary"}`}
              >
                <p className="truncate text-sm font-medium">{c.otherParticipant?.displayName ?? "Cribby member"}</p>
                <p className={`truncate text-xs ${selectedId === c.conversationId ? "text-primary-foreground/80" : "text-muted-foreground"}`}>{c.listing?.title ?? "Roommate conversation"}</p>
                {c.lastMessagePreview && <p className={`truncate text-xs ${selectedId === c.conversationId ? "text-primary-foreground/80" : "text-muted-foreground"}`}>{c.lastMessagePreview}</p>}
              </button>
            ))}
          </Card>
          {selected ? (
            <Thread key={selected.conversationId} conversation={selected} currentUserId={currentUserId} onSent={conversations.reload} />
          ) : (
            <Card className="items-center justify-center p-10 text-sm text-muted-foreground">Select a conversation.</Card>
          )}
        </div>
      )}
    </section>
  );
}

function Thread({ conversation, currentUserId, onSent }: { conversation: Conversation; currentUserId: number; onSent: () => void }) {
  const [messages, setMessages] = useState<Message[]>([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const bottom = useRef<HTMLDivElement>(null);

  const load = useCallback(async (signal?: AbortSignal) => {
    try {
      const next = await getMessages(conversation.conversationId, signal);
      if (signal?.aborted) return;
      setMessages(next);
      setError("");
    } catch (caught) {
      if (!signal?.aborted) setError(errorMessage(caught));
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, [conversation.conversationId]);

  useEffect(() => {
    const controller = new AbortController();
    const first = window.setTimeout(() => void load(controller.signal), 0);
    const timer = window.setInterval(() => void load(controller.signal), POLL_MS);
    return () => { controller.abort(); window.clearTimeout(first); window.clearInterval(timer); };
  }, [load]);

  useEffect(() => { bottom.current?.scrollIntoView?.({ block: "end" }); }, [messages.length]);

  async function send(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const content = String(new FormData(form).get("content") ?? "").trim();
    if (!content) return;
    setSending(true);
    try {
      const created = await sendMessage(conversation.conversationId, content);
      setMessages((current) => [...current, created]);
      form.reset();
      onSent();
    } catch (caught) {
      toast.error(errorMessage(caught));
    } finally {
      setSending(false);
    }
  }

  const other = conversation.otherParticipant;
  return (
    <Card className="gap-3 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b pb-3">
        <div>
          <p className="font-semibold">{other?.displayName ?? "Cribby member"}</p>
          <p className="text-xs text-muted-foreground">{conversation.listing ? `About: ${conversation.listing.title}` : "Roommate conversation"}</p>
        </div>
        {other && <ReportForm target={{ reportType: "USER", reportedUserId: other.id }} subject="this person" />}
      </div>
      <ErrorNotice message={error} />
      <div className="flex max-h-[420px] min-h-[240px] flex-col gap-2 overflow-y-auto" aria-live="polite">
        {loading ? <p className="text-sm text-muted-foreground">Loading messages…</p> : messages.length === 0 ? <p className="text-sm text-muted-foreground">No messages yet. Say hello!</p> : messages.map((m) => {
          const mine = m.senderId === currentUserId;
          return (
            <div key={m.id} className={`max-w-[80%] rounded-2xl px-3 py-2 text-sm ${mine ? "self-end bg-primary text-primary-foreground" : "self-start bg-secondary"}`}>
              <p className="whitespace-pre-wrap break-words">{m.content}</p>
              <p className={`mt-1 text-[10px] ${mine ? "text-primary-foreground/70" : "text-muted-foreground"}`}>{new Date(m.createdAt).toLocaleString()}</p>
            </div>
          );
        })}
        <div ref={bottom} />
      </div>
      <form onSubmit={send} className="flex gap-2">
        <Input name="content" aria-label="Message" maxLength={3000} placeholder="Write a message…" autoComplete="off" required />
        <Button disabled={sending} aria-label="Send message"><Send /></Button>
      </form>
    </Card>
  );
}
