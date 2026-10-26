# Cribby Phase A2.8.2 Frontend Stabilization Results

Completed: 2026-10-25  
Scope: A28-WEB-001 through A28-WEB-006 and A28-PROFILE-001  
Database activity: none

## Outcome

**PASS at the automated-test level.** The web now presents unsupported product
areas truthfully, no longer offers a client-only manager identity, preserves
listing browse state in the URL, distinguishes temporary authentication
failures from terminal failures, bounds HTTP requests, logs out locally without
waiting for the server, and allows users to remove an optional phone number.

No mobile file, database schema, PostgreSQL database, dependency, commit, or
remote branch was changed.

## Findings resolved

### A28-WEB-001 — false-success actions

- Roommate profiles are explicitly labeled as samples and connection controls
  are disabled as `Connections unavailable`.
- Messaging now renders an unavailable state with disabled compose/send
  controls. It no longer appends messages to component state.
- Presentation-only inquiry/tour code and success notifications were removed
  from the reachable application.
- Household setup is disabled instead of displaying a local-only success/info
  notification.
- Existing real authentication, profile, public listing, and owner listing
  operations remain active.

### A28-WEB-002 — unsupported manager identity

The presentation-only role switch and manager model-context command were
removed. Normal users can no longer select or render a manager workspace, and
the `Verified manager`/`Verified profile` promotional card was replaced with
neutral account-profile guidance. Owner listing management remains available
under Properties because backend authorization is based on authenticated
listing ownership, not a manager role.

No role, permission, or server authorization model was introduced.

### A28-WEB-003 — stale listing detail navigation

Central view navigation now removes the Homes-specific `listing` parameter.
Consequently, detail → Profile → Homes returns to browse rather than reopening
the stale detail. Each navigation still creates history, so browser Back can
replay the historical deep-link URL and restore the detail. Campaign and other
unrelated parameters remain intact.

Direct `?view=homes&listing=<positive integer>` links still work. Missing,
nonnumeric, zero, and negative IDs safely produce browse state without a detail
request.

### A28-WEB-004 — browse state lost on reload

The supported browse contract is now URL-backed:

- `keyword`, `city`, `universityName`, `minRent`, and `maxRent`;
- `roomType`, `genderPreference`, and `availableFrom`;
- `sort` and zero-based `page`.

Parsing uses allowlists and range/type checks. Invalid values fall back to the
documented defaults and are never sent to the API. Filter and pagination
changes push history entries; search typing uses `replaceState`, avoiding one
history entry per keystroke. Popstate restores controls and refetches the
corresponding query. Unrelated query parameters and hashes are preserved.

No new filter was introduced.

### A28-WEB-005 — temporary outage looked like logout

Session restoration now classifies network errors, HTTP 429, and HTTP
500/502/503/504 as recoverable. It retains the tab-scoped session and requested
URL and displays the existing retry screen. Terminal authentication rejection
continues to return the anonymous state and the existing refresh-token
rotation/invalidation behavior remains unchanged.

### A28-WEB-006 — unbounded requests and delayed logout

All requests using the shared transport now have a 10-second default timeout.
The transport composes the timeout with a caller-provided AbortSignal, clears
timers/listeners after completion, and returns a sanitized retryable network
error on timeout.

Logout still invalidates session storage and advances the session epoch before
any network work. The page clears authenticated React state immediately and
runs refresh-token revocation as best effort. Revocation and any refresh it
waits for are bounded by the shared timeout; epoch checks prevent late
responses from recreating a logged-out session.

### A28-PROFILE-001 — phone number could not be removed

The web now always sends the phone field during profile editing, including an
empty string when the user clears it. The backend accepts blank specifically
for this optional field and its existing trim-to-null service behavior stores
SQL null. Omission remains backward-compatible preservation behavior for other
clients. Names and other omitted fields are unchanged.

The H2 controller test sets a phone number, clears it through the real endpoint,
reloads the entity, and proves the phone is null while identity fields remain.
No schema change is required.

## Files changed for A2.8.2

Web implementation:

- `apps/web/app/page.tsx`
- `apps/web/components/public-listings.tsx`
- `apps/web/lib/auth.ts`
- `apps/web/lib/navigation.ts`
- `apps/web/lib/profile.ts`

Web regression tests:

- `apps/web/app/page.test.tsx`
- `apps/web/components/public-listings.test.tsx`
- `apps/web/lib/auth.test.ts`
- `apps/web/lib/navigation.test.ts`
- `apps/web/lib/profile.test.ts`

Minimal backend phone-clear contract and tests:

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/user/dto/UpdateProfileRequest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/user/service/UserServiceTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/api/CompletedEndpointIntegrationTest.java`

Documentation:

- `docs/audits/cribby-phase-a2-frontend-stabilization-results.md`

Other uncommitted work predates this phase and was preserved.

## Regression coverage added

- Disabled roommate and message actions and absence of manager claims.
- Detail → Profile → Homes parameter cleanup.
- Historical URL restoration and direct/invalid listing links.
- Valid and invalid browse-query parsing.
- Browse reload/direct-link state, unrelated-parameter preservation, search
  replacement, pagination/filter reset, and popstate restoration.
- Recoverable restoration for 429 and each targeted 5xx response.
- Hanging-request timeout and hanging-logout revocation.
- Existing logout-during-refresh protection.
- Explicit empty-phone web payload, service semantics, and H2 persistence.

## Verification results

| Check | Result |
| --- | --- |
| Full web tests: `npm test` | PASS — 7 files, 73 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Focused backend profile tests | PASS |
| Full backend H2 suite: `./gradlew clean test` | PASS — 189 tests, 0 failures/errors/skips |
| Repository whitespace: `git diff --check` | PASS |

The existing Vinext route-classification notice, Node `module.register()`
deprecation warning, and backend `Specification.where(...)`/`@MockBean`
deprecation warnings remain non-failing.

## Remaining risks and boundaries

- Roommate matching, connections, messaging, groups, inquiries, and tours are
  still not implemented. They are now presented as unavailable/sample content,
  not successful operations.
- The web remains a single-route client application; query parameters provide
  reliable state but canonical route segments remain future architecture work.
- The timeout is a client policy, not a server-side cancellation guarantee.
- Authentication tokens remain tab-scoped in `sessionStorage` as previously
  approved; this phase did not change authentication architecture.
- No real-browser accessibility/visual pass or live PostgreSQL integration was
  performed. Automated coverage uses jsdom/mocked web boundaries and isolated
  H2 backend persistence.
- Other stabilization findings, including external image privacy, gallery
  close-control accessibility, Swagger exposure, concurrency, and query
  performance, remain outside this phase.

## Recommendation

A28-WEB-001 through A28-WEB-006 and A28-PROFILE-001 can be marked resolved at
the automated-test level. Perform the separately planned real-browser
accessibility and history acceptance pass before release sign-off.
