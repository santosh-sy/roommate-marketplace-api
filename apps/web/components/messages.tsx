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
import { DEMO_CONVERSATION_KEY, OPEN_CONVERSATION_KEY, getConversations, getMessages, sendMessage, type Conversation, type Message } from "@/lib/social";

const POLL_MS = 8000;

export function Messages({ currentUserId }: { currentUserId: number }) {
  const conversations = useLoad((signal) => getConversations(signal));
  const [demoTarget, setDemoTarget] = useState<{ userId: number; name: string } | null>(null);
  const [demoActive, setDemoActive] = useState(false);
  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (!active) return;
      try {
        const raw = sessionStorage.getItem(DEMO_CONVERSATION_KEY);
        const target = raw ? JSON.parse(raw) : null;
        if (target?.ownerId === currentUserId && Number.isInteger(target.userId) && typeof target.name === "string") {
          setDemoTarget(target);
          setDemoActive(true);
        }
      } catch { /* A malformed demo selection is ignored. */ }
    });
    return () => { active = false; };
  }, [currentUserId]);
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
      {conversations.loading && !conversations.data && !demoTarget ? <Loading /> : list.length === 0 && !demoTarget ? (
        <Empty title="No conversations yet" copy="Message a roommate or a listing owner to start a conversation." />
      ) : (
        <div className="grid gap-4 lg:grid-cols-[320px_minmax(0,1fr)]">
          <Card className="gap-1 p-2">
            {demoTarget && <button type="button" onClick={() => { setDemoActive(true); setSelectedId(null); }} className={`rounded-lg px-3 py-2 text-left ${demoActive ? "bg-primary text-primary-foreground" : "hover:bg-secondary"}`}><p className="truncate text-sm font-medium">{demoTarget.name}</p><p className="text-xs">Demo conversation</p></button>}
            {list.map((c) => (
              <button
                key={c.conversationId}
                type="button"
                onClick={() => { setDemoActive(false); setSelectedId(c.conversationId); }}
                className={`rounded-lg px-3 py-2 text-left transition ${selectedId === c.conversationId ? "bg-primary text-primary-foreground" : "hover:bg-secondary"}`}
              >
                <p className="truncate text-sm font-medium">{c.otherParticipant?.displayName ?? "Cribby member"}</p>
                <p className={`truncate text-xs ${selectedId === c.conversationId ? "text-primary-foreground/80" : "text-muted-foreground"}`}>{c.listing?.title ?? "Roommate conversation"}</p>
                {c.lastMessagePreview && <p className={`truncate text-xs ${selectedId === c.conversationId ? "text-primary-foreground/80" : "text-muted-foreground"}`}>{c.lastMessagePreview}</p>}
              </button>
            ))}
          </Card>
          {demoActive && demoTarget ? (
            <DemoThread key={`${currentUserId}-${demoTarget.userId}`} target={demoTarget} currentUserId={currentUserId} />
          ) : selected ? (
            <Thread key={selected.conversationId} conversation={selected} currentUserId={currentUserId} onSent={conversations.reload} />
          ) : (
            <Card className="items-center justify-center p-10 text-sm text-muted-foreground">Select a conversation.</Card>
          )}
        </div>
      )}
    </section>
  );
}

function DemoThread({ target, currentUserId }: { target: { userId: number; name: string }; currentUserId: number }) {
  const key = `cribby.demoMessages.${currentUserId}.${target.userId}`;
  const [messages, setMessages] = useState<string[]>(() => {
    try { const value = JSON.parse(sessionStorage.getItem(key) ?? "[]"); return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : []; } catch { return []; }
  });
  function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const content = String(new FormData(form).get("content") ?? "").trim();
    if (!content) return;
    const next = [...messages, content];
    try { sessionStorage.setItem(key, JSON.stringify(next)); } catch { toast.error("Unable to save the demo message in this tab."); return; }
    setMessages(next);
    form.reset();
  }
  return <Card className="gap-3 p-4"><div className="border-b pb-3"><p className="font-semibold">{target.name}</p><p className="mt-1 text-sm font-medium text-primary">Demo only: messages stay in this browser tab and are not delivered.</p></div><div className="flex min-h-[240px] max-h-[420px] flex-col gap-2 overflow-y-auto" aria-live="polite">{messages.length === 0 ? <p className="text-sm text-muted-foreground">Type a message to preview the conversation.</p> : messages.map((message, index) => <p key={index} className="max-w-[80%] self-end whitespace-pre-wrap break-words rounded-2xl bg-primary px-3 py-2 text-sm text-primary-foreground">{message}</p>)}</div><form onSubmit={add} className="flex gap-2"><Input name="content" aria-label="Demo message" maxLength={3000} placeholder="Write a demo message…" required /><Button aria-label="Add demo message"><Send /></Button></form></Card>;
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
