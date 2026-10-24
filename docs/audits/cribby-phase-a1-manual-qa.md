# Cribby Phase A1.3 Manual Browser QA Findings

Reviewed: 2026-10-24
Branch: `main`
Scope: web navigation persistence and cross-tab authentication behavior
Method: source-level investigation informed by the supplied manual browser results

## Outcome

The two reported behaviors have separate causes:

1. **Current view lost on refresh — product defect/design gap.** The selected
   workspace view exists only in React component state and is not represented
   in the URL or another persistence mechanism. Every page mount initializes it
   to `overview`. Authentication restoration does not reset the view; it merely
   exposes the pre-existing default after the user is restored.
2. **New tab shows login — expected under the current session design, but a UX
   limitation.** The access and refresh tokens are stored in `sessionStorage`,
   which is scoped to a browser tab/top-level browsing context. There is no
   cross-tab authentication coordination.

No code, dependency, backend, mobile, or database change was made during this
investigation.

## Evidence from the implementation

The web application has one client-rendered route, `app/page.tsx`. Its
workspace navigation uses controlled Radix tabs:

- `activeTab` is initialized with `useState<AppTab>("overview")`;
- sidebar, mobile navigation, header actions, overview cards, and model-context
  actions call `setActiveTab(...)` directly;
- there is no router call, path parser, query parameter, history update, or
  `popstate` handler;
- the browser URL remains `/` for every workspace view;
- `role` is also component-local and initializes to `student` on every mount.

The authentication mount effect calls `restoreSession()`. On success it calls
only `setAuthUser(result.auth.user)`. It does not write `activeTab`, call a
router, or redirect. The auth gate renders a loading state while restoration is
pending, then renders either the login screen or the existing workspace state.

`lib/auth.ts` stores the entire `AuthResponse`, including both tokens, under
`cribby.auth` in `sessionStorage`. Login and registration save it, restoration
reads it, refresh replaces it, and logout removes it. No `BroadcastChannel`,
`storage` event, shared cookie, or other cross-tab mechanism exists. Language
and theme use `localStorage`, but authentication deliberately does not.

## Finding 1 — Current view is lost on refresh

### Exact cause

A browser reload destroys the current React tree. On the new mount,
`activeTab` is created as `overview`, regardless of the view that was visible
before reload. Because navigation never changes the URL, there is no durable
navigation input from which to reconstruct the prior view.

The session-restoration code is not resetting a previously restored view. It
successfully restores the authenticated user while `activeTab` independently
remains at its initial value. There is also no authentication-guard redirect;
the apparent return to the homepage is the controlled tabs' default state.

### Classification

**Defect/design gap.** Meaningful application pages such as homes, messages,
profile, and settings should be addressable, reloadable, linkable, and
compatible with browser back/forward navigation. The current component-only
tab model does not meet those expectations.

### Smallest reliable fix

Represent the selected view in the URL and derive the controlled tab value
from that URL. For the current single-page architecture, the smallest bounded
change is a validated query route such as:

```text
/?view=overview
/?view=homes
/?view=roommates
/?view=messages
/?view=profile
/?view=settings
```

All navigation entry points should call one navigation helper that updates the
URL rather than calling `setActiveTab` independently. The view parser should:

- accept only known `AppTab` values;
- fall back to `overview` for a missing or invalid value;
- preserve the requested URL while authentication is loading or temporarily
  unavailable;
- display the requested view after successful session restoration or login;
- support browser back/forward through router/history events;
- reject or map views that are not valid for the active workspace.

This is URL-based, survives reload, and avoids persisting navigation in storage.
It is less invasive than immediately splitting the monolithic page into route
segments. As marketplace integration proceeds, meaningful pages should move to
canonical App Router paths such as `/homes`, `/messages`, `/profile`, and
`/settings`; the query approach should be treated as a stabilization step, not
the final information architecture.

Storing only `activeTab` in `sessionStorage` would make reload appear fixed but
would not provide deep links, browser history, or predictable copied URLs and
is therefore not recommended.

The component-local manager/student switch requires a separate product and
authorization decision already identified by the MVP audit. The navigation fix
must not make manager mode appear authorized or expand into that domain.

### Recommended regression tests

- Unit-test URL parsing for every valid tab, missing values, invalid values,
  and role-incompatible values.
- Component-test that clicking every sidebar, mobile, header, and overview
  navigation entry updates both the visible content and URL.
- Browser-test authenticated navigation to a non-default view followed by
  reload; the same URL and view must remain active.
- Browser-test direct loading of a non-default URL with a restorable session.
- Browser-test back and forward navigation across two or more views.
- Browser-test that an expired token refresh and a recoverable backend outage
  do not rewrite the requested view.
- Browser-test signed-out direct navigation followed by login; the validated
  originally requested view should open instead of being silently replaced.

## Finding 2 — New browser tab shows login

### Exact cause

This is the normal behavior of the current storage choice. `sessionStorage` is
not a shared origin-wide credential store: each top-level browsing context has
its own session storage area. A newly opened independent tab therefore has no
`cribby.auth` entry, `restoreSession()` returns `anonymous`, and the auth gate
renders the login screen.

Some browser flows that create a tab with an opener can initially clone the
opener's session storage, so behavior can differ depending on exactly how the
tab was opened. That browser behavior is not a reliable cross-tab session
design and Cribby does not implement synchronization after the clone.

### Classification

**Intentional design limitation, not an authentication regression.** Phase A1
deliberately retained `sessionStorage`. The manual result confirms its
tab-scoped semantics. It may still be a product usability gap if cross-tab use
is an MVP requirement.

### Options and security implications

| Option | Cross-tab behavior | Security and operational implications | Recommendation |
| --- | --- | --- | --- |
| Keep `sessionStorage` | Each independent tab signs in separately | Tokens remain JavaScript-readable but disappear with the tab session; smallest attack persistence and no new contract | Acceptable short-term MVP default if tab-scoped login is documented |
| `BroadcastChannel` coordination | An authenticated tab could answer a new tab's session request and coordinate logout | Sending access/refresh tokens through JavaScript messages increases credential handling surfaces, works only while another tab is alive, introduces races, and remains exposed to same-origin XSS | Use only for non-secret events such as “session changed” or logout after a cookie design; do not broadcast refresh tokens |
| Shared persistent browser storage | `localStorage` would make tokens available to all tabs and browser restarts | Refresh tokens become long-lived, origin-wide, and readable by injected JavaScript; storage events help synchronization but do not mitigate theft | Not recommended; do not move refresh tokens to `localStorage` without explicit approval |
| Secure HttpOnly cookie session | All tabs automatically share the browser session | JavaScript cannot read the session/refresh credential; requires backend or BFF contract changes, `Secure`/`HttpOnly`/appropriate `SameSite`, CSRF protections, explicit CORS/credential configuration, rotation/revocation handling, and deployment review | Best cross-tab architecture and recommended target |

### Recommendation for the web MVP

Keep the present tab-scoped behavior for the immediate stabilization boundary
unless cross-tab sign-in is explicitly made an MVP acceptance criterion. Label
it as a known limitation and add a browser test so it remains intentional.

If cross-tab authentication is required, approve a separate session-architecture
change and use a secure HttpOnly cookie-based session (direct backend cookie or
a same-origin BFF). A practical design keeps short-lived access state in memory
and uses an opaque/rotating HttpOnly refresh or session cookie to bootstrap each
tab. `BroadcastChannel` may then notify other tabs to re-check their cookie-
backed session or sign out, without transmitting credentials.

Do not solve the finding by copying refresh tokens through
`BroadcastChannel` or moving them to `localStorage`. Those are smaller code
changes but weaker security designs. The cookie option is intentionally not
part of a minimal navigation patch because it changes the API/session threat
model and needs separate approval.

### Recommended regression tests

For the current design:

- Browser-test that an independently opened tab starts signed out while the
  original tab remains authenticated.
- Browser-test that logout clears the initiating tab and that reload remains
  signed out.
- Retain the existing tests for token rotation, logout during refresh, and
  recoverable restoration failures.

If cookie-based cross-tab sessions are approved:

- Browser-test that a second independent tab restores the same account without
  receiving tokens in JavaScript-accessible storage.
- Assert that neither access nor refresh/session credentials appear in
  `localStorage`, `sessionStorage`, page source, URLs, or application logs.
- Test cross-tab logout propagation and stale-tab behavior.
- Test CSRF rejection, cookie attributes, CORS/credential rules, rotation,
  reuse rejection, revocation, expiry, and concurrent refreshes across tabs.
- Test compromised/failed tab recovery without allowing an old response to
  recreate a logged-out session.

## Recommended implementation plan

### A1.3a — Navigation persistence

1. Add a small typed URL/view parser and one navigation function.
2. Replace direct user-navigation `setActiveTab` calls with URL navigation.
3. Derive/synchronize the controlled tab from the validated URL and handle
   back/forward navigation.
4. Preserve the requested view through loading, recoverable outage, token
   refresh, and login.
5. Add focused unit/component tests plus reload/direct-link/history browser
   coverage.

This is the recommended next implementation and can remain frontend-only.

### Separate approval — Cross-tab sessions

1. Decide whether cross-tab authentication is an MVP requirement.
2. If it is not, retain and document tab-scoped `sessionStorage` behavior.
3. If it is, design and threat-model an HttpOnly cookie/BFF session contract,
   including CSRF, CORS, rotation, logout, expiry, and migration behavior.
4. Implement cross-tab notifications only after the cookie is authoritative;
   do not transmit credentials between tabs.

## Final recommendation

Approve the narrow frontend URL-navigation work in A1.3a to correct view loss
on reload. Treat the new-tab login result as expected for Phase A1 rather than
a defect. For the Cribby MVP, retain tab-scoped authentication unless shared
tabs are a firm requirement; if they are, approve a separately scoped secure
HttpOnly cookie/BFF design instead of weakening token storage.
