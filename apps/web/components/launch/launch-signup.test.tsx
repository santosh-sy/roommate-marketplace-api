import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { LaunchSignup } from "./launch-signup";

beforeEach(() => { localStorage.clear(); });
afterEach(() => { cleanup(); vi.unstubAllGlobals(); });

it("subscribes only when submitted and shows server success", async () => {
  const request = vi.fn().mockResolvedValue({ ok: true });
  vi.stubGlobal("fetch", request);
  render(<LaunchSignup />);
  fireEvent.click(screen.getByRole("button", { name: "Get launch updates" }));
  fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "student@example.com" } });
  expect(request).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole("button", { name: "Notify me" }));
  await waitFor(() => expect(screen.getByRole("status")).toHaveTextContent("on the list"));
  expect(request).toHaveBeenCalledWith(expect.stringContaining("/api/launch-updates/subscribe"), expect.objectContaining({ method: "POST", body: JSON.stringify({ email: "student@example.com" }) }));
});

it("shows an error if the server does not save the signup", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue({ ok: false }));
  render(<LaunchSignup />);
  fireEvent.click(screen.getByRole("button", { name: "Get launch updates" }));
  fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "student@example.com" } });
  fireEvent.click(screen.getByRole("button", { name: "Notify me" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("couldn’t save");
});
