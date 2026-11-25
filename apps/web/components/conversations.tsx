"use client";

import { useEffect, useState, type FormEvent } from "react";
import { LoaderCircle, MessageCircle, RefreshCw, Send } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Textarea } from "@/components/ui/textarea";
import {
  getConversationMessages, getMyConversations, sendConversationMessage,
  type Conversation, type ConversationMessage,
} from "@/lib/conversations";

const errorText = (error: unknown) => error instanceof Error ? error.message : "The request could not be completed.";

export function ConversationsView({ userId, preferredConversationId }: { userId: number; preferredConversationId: number | null }) {
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(preferredConversationId);
  const [messages, setMessages] = useState<ConversationMessage[]>([]);
  const [draft, setDraft] = useState("");
  const [loadingList, setLoadingList] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(true);
  const [sending, setSending] = useState(false);
  const [listError, setListError] = useState("");
  const [messageError, setMessageError] = useState("");
  const [reloadList, setReloadList] = useState(0);
  const [reloadMessages, setReloadMessages] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const load = async () => {
      try {
        const items = await getMyConversations(controller.signal);
        if (controller.signal.aborted) return;
        setConversations(items);
        setSelectedId((current) => current !== null && items.some((item) => item.conversationId === current)
          ? current : items[0]?.conversationId ?? null);
        setListError("");
      } catch (error) {
        if (!controller.signal.aborted) setListError(errorText(error));
      } finally {
        if (!controller.signal.aborted) setLoadingList(false);
      }
    };
    void load();
    const interval = window.setInterval(() => void load(), 15_000);
    return () => { controller.abort(); window.clearInterval(interval); };
  }, [reloadList]);

  useEffect(() => {
    if (selectedId === null) return;
    const controller = new AbortController();
    const load = async () => {
      try {
        const items = await getConversationMessages(selectedId, controller.signal);
        if (!controller.signal.aborted) { setMessages(items); setMessageError(""); }
      } catch (error) {
        if (!controller.signal.aborted) setMessageError(errorText(error));
      } finally {
        if (!controller.signal.aborted) setLoadingMessages(false);
      }
    };
    void load();
    const interval = window.setInterval(() => void load(), 10_000);
    return () => { controller.abort(); window.clearInterval(interval); };
  }, [selectedId, reloadMessages]);

  const selected = conversations.find((item) => item.conversationId === selectedId) ?? null;

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const content = draft.trim();
    if (selectedId === null || !content || sending) return;
    setSending(true);
    setMessageError("");
    try {
      const saved = await sendConversationMessage(selectedId, content);
      setMessages((current) => current.some((item) => item.id === saved.id) ? current : [...current, saved]);
      setDraft("");
      setReloadList((value) => value + 1);
    } catch (error) {
      setMessageError(errorText(error));
    } finally {
      setSending(false);
    }
  }

  return <>
    <div className="flex flex-wrap items-end justify-between gap-4"><div><p className="text-sm font-medium text-primary">Your conversations</p><h1 className="mt-1 text-3xl font-semibold tracking-[-.04em]">Messages</h1><p className="mt-2 text-sm text-muted-foreground">Questions about a home stay between you and the other participant.</p></div><Button variant="outline" onClick={() => { setLoadingList(true); setReloadList((value) => value + 1); setReloadMessages((value) => value + 1); }}><RefreshCw />Refresh</Button></div>
    <div className="mt-7 grid min-h-[32rem] gap-4 lg:grid-cols-[minmax(15rem,.38fr)_minmax(0,.62fr)]">
      <Card className="gap-0 overflow-hidden p-0" aria-label="Conversations">
        {loadingList && conversations.length === 0 && <p className="flex items-center gap-2 p-5 text-sm text-muted-foreground" role="status"><LoaderCircle className="size-4 animate-spin" />Loading conversations…</p>}
        {listError && <div className="space-y-3 p-5" role="alert"><p className="text-sm text-destructive">{listError}</p><Button size="sm" variant="outline" onClick={() => { setLoadingList(true); setReloadList((value) => value + 1); }}>Try again</Button></div>}
        {!loadingList && !listError && conversations.length === 0 && <div className="space-y-3 p-6"><MessageCircle className="size-7 text-primary" /><h2 className="font-semibold">No conversations yet</h2><p className="text-sm leading-6 text-muted-foreground">Open a home listing and choose Contact owner to start a conversation. Replies will appear here.</p></div>}
        {conversations.map((conversation) => <button key={conversation.conversationId} type="button" onClick={() => { if (selectedId === conversation.conversationId) return; setSelectedId(conversation.conversationId); setMessages([]); setLoadingMessages(true); setMessageError(""); setDraft(""); }} aria-pressed={selectedId === conversation.conversationId} className={`w-full border-b p-4 text-left last:border-b-0 hover:bg-secondary/60 ${selectedId === conversation.conversationId ? "bg-primary/8" : ""}`}><span className="block truncate font-semibold">{conversation.otherParticipant.displayName || "Cribby member"}</span><span className="mt-1 block truncate text-xs text-primary">{conversation.listing.title}</span><span className="mt-2 block truncate text-sm text-muted-foreground">{conversation.lastMessagePreview || "Conversation started"}</span></button>)}
      </Card>
      <Card className="min-h-[32rem] gap-0 overflow-hidden p-0">
        {!selected && <div className="grid h-full place-items-center p-8 text-center text-sm text-muted-foreground">{loadingList ? "Loading messages…" : "Select a conversation to read and reply."}</div>}
        {selected && <><div className="border-b p-5"><h2 className="font-semibold">{selected.otherParticipant.displayName || "Cribby member"}</h2><p className="mt-1 text-sm text-muted-foreground">About {selected.listing.title} · {selected.listing.city}</p></div><div className="flex min-h-80 flex-1 flex-col gap-3 overflow-y-auto p-5" aria-label="Message history" aria-live="polite">{loadingMessages && messages.length === 0 && <p role="status" className="text-sm text-muted-foreground">Loading messages…</p>}{!loadingMessages && !messageError && messages.length === 0 && <p className="text-sm text-muted-foreground">No messages yet. Say hello below.</p>}{messages.map((message) => <div key={message.id} className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm ${message.senderId === userId ? "self-end bg-primary text-primary-foreground" : "self-start bg-secondary text-foreground"}`}><p className="whitespace-pre-wrap wrap-break-word">{message.content}</p><time className={`mt-1 block text-[11px] ${message.senderId === userId ? "text-primary-foreground/70" : "text-muted-foreground"}`} dateTime={message.createdAt}>{new Date(message.createdAt).toLocaleString()}</time></div>)}</div><form onSubmit={(event) => void submit(event)} className="border-t p-4"><label htmlFor="message-draft" className="mb-2 block text-sm font-medium">Your message</label><Textarea id="message-draft" value={draft} onChange={(event) => setDraft(event.target.value)} maxLength={3000} placeholder="Write a message…" className="min-h-20" />{messageError && <p className="mt-2 text-sm text-destructive" role="alert">{messageError}</p>}<div className="mt-3 flex justify-end"><Button type="submit" disabled={sending || !draft.trim()}>{sending ? <LoaderCircle className="animate-spin" /> : <Send />}{sending ? "Sending…" : "Send message"}</Button></div></form></>}
      </Card>
    </div>
  </>;
}
