import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
const api = vi.hoisted(() => ({ getConversations: vi.fn(), getMessages: vi.fn(), sendMessage: vi.fn() }));
vi.mock("@/lib/social", async () => ({ ...(await vi.importActual<typeof import("@/lib/social")>("@/lib/social")), ...api }));
vi.mock("@/components/report-form", () => ({ ReportForm: () => <button type="button">Report</button> }));
import { Messages } from "./messages";

describe("roommate demo messaging", () => {
  beforeEach(() => {
    sessionStorage.clear();
    sessionStorage.setItem("cribby.demoConversation", JSON.stringify({ userId: 2, name: "Jordan", ownerId: 1 }));
    api.getConversations.mockResolvedValue([]);
    api.getMessages.mockResolvedValue([]);
  });
  afterEach(() => { cleanup(); vi.clearAllMocks(); });
  it("labels messages clearly, saves locally and restores them in this tab", async () => {
    const view = render(<Messages currentUserId={1} />);
    expect(await screen.findByText(/Demo only: messages stay in this browser tab and are not delivered/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Demo message"), { target: { value: "Hi Jordan!" } });
    fireEvent.click(screen.getByRole("button", { name: "Add demo message" }));
    expect(screen.getByText("Hi Jordan!")).toBeInTheDocument();
    expect(screen.getByLabelText("Demo message")).toHaveValue("");
    expect(api.sendMessage).not.toHaveBeenCalled();
    view.unmount();
    render(<Messages currentUserId={1} />);
    expect(await screen.findByText("Hi Jordan!")).toBeInTheDocument();
  });
  it("does not expose another signed-in user's demo", async () => {
    render(<Messages currentUserId={3} />);
    expect(await screen.findByText("No conversations yet")).toBeInTheDocument();
    expect(screen.queryByText(/Demo only:/)).not.toBeInTheDocument();
  });
  it("switches between demo and a real conversation", async () => {
    api.getConversations.mockResolvedValue([{ conversationId: 7, listing: { title: "Maple home" }, otherParticipant: { id: 4, displayName: "Alex" }, lastMessagePreview: null }]);
    render(<Messages currentUserId={1} />);
    fireEvent.click(await screen.findByRole("button", { name: /Alex/ }));
    expect(await screen.findByText("About: Maple home")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Jordan/ }));
    expect(screen.getByText(/Demo only:/)).toBeInTheDocument();
  });
  it("sends a real message through the API when a real thread is selected", async () => {
    api.getConversations.mockResolvedValue([{ conversationId: 7, listing: null, otherParticipant: { id: 4, displayName: "Alex" }, lastMessagePreview: null }]);
    api.sendMessage.mockResolvedValue({ id: 101, conversationId: 7, senderId: 1, content: "Hello Alex", createdAt: "2026-12-02T12:00:00Z" });
    render(<Messages currentUserId={1} />);
    fireEvent.click(await screen.findByRole("button", { name: /Alex/ }));
    await screen.findByText("No messages yet. Say hello!");
    fireEvent.change(screen.getByLabelText("Message"), { target: { value: "Hello Alex" } });
    fireEvent.click(screen.getByRole("button", { name: "Send message" }));
    await waitFor(() => expect(api.sendMessage).toHaveBeenCalledWith(7, "Hello Alex"));
    expect(await screen.findByText("Hello Alex")).toBeInTheDocument();
  });
  it("keeps an unsent real message in the input if sending fails", async () => {
    api.getConversations.mockResolvedValue([{ conversationId: 7, listing: null, otherParticipant: { id: 4, displayName: "Alex" }, lastMessagePreview: null }]);
    api.sendMessage.mockRejectedValue(new Error("Send failed"));
    render(<Messages currentUserId={1} />);
    fireEvent.click(await screen.findByRole("button", { name: /Alex/ }));
    await screen.findByText("No messages yet. Say hello!");
    fireEvent.change(screen.getByLabelText("Message"), { target: { value: "Please keep this" } });
    fireEvent.click(screen.getByRole("button", { name: "Send message" }));
    await waitFor(() => expect(api.sendMessage).toHaveBeenCalledWith(7, "Please keep this"));
    expect(screen.getByLabelText("Message")).toHaveValue("Please keep this");
  });
  it("retries loading the inbox when Try again is clicked", async () => {
    api.getConversations.mockRejectedValueOnce(new Error("Inbox unavailable")).mockResolvedValue([]);
    render(<Messages currentUserId={1} />);
    const retry = await screen.findByRole("button", { name: "Try again" });
    fireEvent.click(retry);
    await waitFor(() => expect(api.getConversations).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
  });
  it("keeps demo usable when the inbox API fails", async () => {
    api.getConversations.mockRejectedValue(new Error("Inbox unavailable"));
    render(<Messages currentUserId={1} />);
    expect(await screen.findByText(/Demo only:/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Demo message"), { target: { value: "Preview" } });
    fireEvent.click(screen.getByRole("button", { name: "Add demo message" }));
    await waitFor(() => expect(screen.getByText("Preview")).toBeInTheDocument());
  });
});
