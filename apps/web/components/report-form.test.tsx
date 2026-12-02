import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
const mock = vi.hoisted(() => ({ createReport: vi.fn() }));
vi.mock("@/lib/social", async () => ({ ...(await vi.importActual<typeof import("@/lib/social")>("@/lib/social")), ...mock }));
import { ReportForm } from "./report-form";

afterEach(() => { cleanup(); vi.clearAllMocks(); });
describe("conversation report controls", () => {
  it("opens and cancels a report without sending", () => {
    render(<ReportForm target={{ reportType: "USER", reportedUserId: 4 }} subject="this person" />);
    fireEvent.click(screen.getByRole("button", { name: "Report this person" }));
    fireEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(screen.getByRole("button", { name: "Report this person" })).toBeInTheDocument();
    expect(mock.createReport).not.toHaveBeenCalled();
  });
  it("submits a valid report and shows confirmation", async () => {
    mock.createReport.mockResolvedValue({});
    render(<ReportForm target={{ reportType: "USER", reportedUserId: 4 }} subject="this person" />);
    fireEvent.click(screen.getByRole("button", { name: "Report this person" }));
    fireEvent.change(screen.getByLabelText("What is wrong with this person?"), { target: { value: "Inappropriate messages" } });
    fireEvent.click(screen.getByRole("button", { name: "Send report" }));
    await waitFor(() => expect(mock.createReport).toHaveBeenCalledWith({ reportType: "USER", reportedUserId: 4, reason: "Inappropriate messages" }));
    expect(await screen.findByText(/your report about this person was submitted/)).toBeInTheDocument();
  });
  it("shows a failure instead of confirming an unsent report", async () => {
    mock.createReport.mockRejectedValue(new Error("Could not submit"));
    render(<ReportForm target={{ reportType: "USER", reportedUserId: 4 }} subject="this person" />);
    fireEvent.click(screen.getByRole("button", { name: "Report this person" }));
    fireEvent.change(screen.getByLabelText("What is wrong with this person?"), { target: { value: "Inappropriate messages" } });
    fireEvent.click(screen.getByRole("button", { name: "Send report" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Could not submit");
  });
});
