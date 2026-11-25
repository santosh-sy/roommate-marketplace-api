import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  getMyConversations: vi.fn(),
  getConversationMessages: vi.fn(),
  sendConversationMessage: vi.fn(),
}));
vi.mock("@/lib/conversations", () => mocks);

import { ConversationsView } from "./conversations";

const conversation = {
  conversationId: 42,
  listing: { id: 12, title: "Campus studio", city: "Columbus", universityName: "Ohio State" },
  otherParticipant: { id: 8, displayName: "Morgan L.", profilePhotoUrl: null },
  lastMessagePreview: "Is this available?",
  lastUpdatedAt: "2026-11-25T12:00:00",
};
const messages = [
  { id: 1, conversationId: 42, senderId: 7, content: "Is this available?", read: false, createdAt: "2026-11-25T12:00:00" },
  { id: 2, conversationId: 42, senderId: 8, content: "Yes, it is.", read: false, createdAt: "2026-11-25T12:01:00" },
];

beforeEach(() => {
  mocks.getMyConversations.mockReset().mockResolvedValue([conversation]);
  mocks.getConversationMessages.mockReset().mockResolvedValue(messages);
  mocks.sendConversationMessage.mockReset().mockResolvedValue({ id: 3, conversationId: 42, senderId: 7, content: "Thanks!", read: false, createdAt: "2026-11-25T12:02:00" });
});
afterEach(cleanup);

describe("conversation inbox", () => {
  it("loads a participant's thread and sends a persisted reply", async () => {
    render(<ConversationsView userId={7} preferredConversationId={42} />);
    expect(await screen.findByText("Yes, it is.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Morgan L./ })).toHaveAttribute("aria-pressed", "true");
    fireEvent.click(screen.getByRole("button", { name: /Morgan L./ }));
    expect(screen.getByText("Yes, it is.")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Your message"), { target: { value: "  Thanks!  " } });
    fireEvent.click(screen.getByRole("button", { name: "Send message" }));
    await waitFor(() => expect(mocks.sendConversationMessage).toHaveBeenCalledWith(42, "Thanks!"));
    expect(await screen.findByText("Thanks!")).toBeInTheDocument();
    expect(screen.getByLabelText("Your message")).toHaveValue("");
  });

  it("shows the same inbox to a landlord participant", async () => {
    mocks.getMyConversations.mockResolvedValue([{ ...conversation, otherParticipant: { id: 7, displayName: "Student D.", profilePhotoUrl: null } }]);
    render(<ConversationsView userId={8} preferredConversationId={42} />);
    expect(await within(await screen.findByLabelText("Message history")).findByText("Is this available?")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Student D./ })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByLabelText("Your message")).toBeEnabled();
  });

  it("shows an honest empty state", async () => {
    mocks.getMyConversations.mockResolvedValue([]);
    render(<ConversationsView userId={7} preferredConversationId={null} />);
    expect(await screen.findByText("No conversations yet")).toBeInTheDocument();
    expect(screen.queryByLabelText("Your message")).not.toBeInTheDocument();
  });
});
