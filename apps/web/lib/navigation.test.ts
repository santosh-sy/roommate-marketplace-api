import { afterEach, describe, expect, it, vi } from "vitest";

import {
  buildViewUrl,
  parseView,
  readCurrentView,
  subscribeToHistoryViews,
  writeViewToHistory,
} from "./navigation";

afterEach(() => {
  window.history.replaceState({}, "", "/");
});

describe("view query parsing", () => {
  it.each(["overview", "homes", "properties", "roommates", "tenancy", "landlord", "admin", "messages", "profile", "settings"] as const)(
    "accepts the supported %s view",
    (view) => expect(parseView(`?view=${view}`)).toBe(view),
  );

  it("falls back to overview for missing, empty, manager-only, or unknown views", () => {
    expect(parseView("")).toBe("overview");
    expect(parseView("?view=")).toBe("overview");
    expect(parseView("?view=inquiries")).toBe("overview");
    expect(parseView("?view=not-a-view")).toBe("overview");
  });
});

describe("view URL history", () => {
  it("changes the view, clears listing detail, and preserves unrelated parameters and hashes", () => {
    expect(buildViewUrl("https://cribby.test/?campaign=fall&view=homes&listing=12#results", "messages"))
      .toBe("/?campaign=fall&view=messages#results");
  });

  it("clears stale detail when Profile then Homes is requested", () => {
    const profile = buildViewUrl("https://cribby.test/?view=homes&listing=12", "profile");
    expect(profile).toBe("/?view=profile");
    expect(buildViewUrl(profile, "homes")).toBe("/?view=homes");
  });

  it("synchronizes navigation with the current browser URL", () => {
    window.history.replaceState({}, "", "/?campaign=fall&view=overview#top");
    writeViewToHistory("homes");

    expect(window.location.pathname).toBe("/");
    expect(window.location.search).toBe("?campaign=fall&view=homes");
    expect(window.location.hash).toBe("#top");
    expect(readCurrentView()).toBe("homes");
  });

  it("reads the URL again after reload-style initialization", () => {
    window.history.replaceState({}, "", "/?view=messages");
    expect(readCurrentView()).toBe("messages");
    expect(readCurrentView()).toBe("messages");
  });

  it("updates subscribers on browser back/forward popstate events", () => {
    const listener = vi.fn();
    const unsubscribe = subscribeToHistoryViews(listener);

    window.history.replaceState({}, "", "/?view=homes");
    window.dispatchEvent(new PopStateEvent("popstate"));
    window.history.replaceState({}, "", "/?view=messages");
    window.dispatchEvent(new PopStateEvent("popstate"));

    expect(listener).toHaveBeenNthCalledWith(1, "homes");
    expect(listener).toHaveBeenNthCalledWith(2, "messages");
    unsubscribe();
  });
});
