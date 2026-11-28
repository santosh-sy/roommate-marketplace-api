export const urlViews = [
  "overview",
  "homes",
  "properties",
  "roommates",
  "tenancy",
  "landlord",
  "admin",
  "messages",
  "profile",
  "settings",
] as const;

export type UrlView = typeof urlViews[number];

const urlViewSet = new Set<string>(urlViews);

export function isUrlView(value: string): value is UrlView {
  return urlViewSet.has(value);
}

export function parseView(search: string | URLSearchParams): UrlView {
  const parameters = typeof search === "string" ? new URLSearchParams(search) : search;
  const candidate = parameters.get("view");
  return candidate && isUrlView(candidate) ? candidate : "overview";
}

export function readCurrentView(): UrlView {
  if (typeof window === "undefined") return "overview";
  return parseView(window.location.search);
}

export function buildViewUrl(currentUrl: string | URL, view: UrlView): string {
  const url = new URL(currentUrl, "http://localhost");
  url.searchParams.set("view", view);
  url.searchParams.delete("listing");
  return `${url.pathname}${url.search}${url.hash}`;
}

export function writeViewToHistory(view: UrlView, mode: "push" | "replace" = "push") {
  const nextUrl = buildViewUrl(window.location.href, view);
  const currentUrl = `${window.location.pathname}${window.location.search}${window.location.hash}`;
  if (nextUrl === currentUrl) return;
  window.history[mode === "replace" ? "replaceState" : "pushState"]({}, "", nextUrl);
}

export function subscribeToHistoryViews(onView: (view: UrlView) => void) {
  const handlePopState = () => onView(readCurrentView());
  window.addEventListener("popstate", handlePopState);
  return () => window.removeEventListener("popstate", handlePopState);
}
