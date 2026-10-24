# Cribby Web MVP — Phase A1 Authentication Stabilization Results

Completed: 2026-10-24
Branch: `main`
Baseline commit: `168187a5041981586b53dfca874624ab8f25916b`
Scope: web authentication/session lifecycle and its automated tests only

## Outcome

Phase A1 is complete at the automated-test level. The web client now refreshes
expired access tokens, stores rotated access and refresh tokens, retries the
original authenticated request once, shares concurrent refresh work, and
prevents a late refresh from restoring a logged-out session. Session restoration
preserves recoverable local state during network/API outages and displays a
retryable error instead of silently signing the user out.

No backend behavior, marketplace feature, mobile code, production environment,
or existing database was changed.

## Root causes addressed

1. `apps/web/lib/auth.ts` used the refresh token only for logout. Every
   authenticated request used a fixed access token with no 401 recovery.
2. `restoreSession()` caught every failure identically, deleted session storage,
   and returned `null`; a network outage was therefore treated as revoked auth.
3. There was no coordination for simultaneous 401 responses. A direct refresh
   implementation would have risked multiple rotations of a single-use token.
4. There was no session-generation protection, so an asynchronous operation
   could potentially write auth state after logout.
5. API errors had no status-bearing type, preventing callers from separating
   authentication rejection from connectivity failures.
6. The web project had no test runner or authentication tests.

## Implementation summary

### Refresh and authenticated requests

- Added the real backend contract: `POST /api/auth/refresh` with
  `{ "refreshToken": "..." }` and the existing `AuthResponse` result.
- Authenticated requests now:
  1. send the current bearer access token;
  2. on the first 401, enter/reuse one refresh operation;
  3. persist both rotated tokens;
  4. retry the original request once;
  5. invalidate the session if the retry is also 401.
- Refresh itself uses the public request path and cannot recursively refresh.
- Only client/authentication 4xx refresh failures invalidate local auth.
  Connectivity failures preserve the session for retry.

### Concurrency and logout safety

- One module-level refresh operation is shared by requests from the same
  session generation.
- Login/registration, invalidation, and logout advance the session generation.
- A refresh completing after logout cannot write session storage.
- Logout clears local state immediately, then performs best-effort server
  revocation. If rotation was already in flight, logout waits for its result and
  attempts to revoke the newest refresh token.
- No access or refresh token is logged.

### Session restoration UX

- Restoration now returns one of three explicit results: authenticated,
  anonymous/terminally invalid, or recoverable error.
- A valid access token restores through `GET /api/users/me`.
- An expired token refreshes and retries automatically.
- A rejected/invalid refresh token clears the session.
- Network/backend failure retains session storage and shows a meaningful
  “Try again” state.
- Password changes continue to be followed by logout in the existing UI; the
  backend revokes all refresh sessions when the password changes.

### Registration validation

- Password matching and the 12-character minimum are now represented by a
  tested validation function used by the registration form.

## Files modified

- `apps/web/lib/auth.ts` — typed errors, session helpers, authenticated request,
  refresh rotation/single-flight, restoration result, logout race protection.
- `apps/web/app/page.tsx` — registration validator and recoverable restoration
  error/retry UI.
- `apps/web/package.json` — test scripts and minimal test dependencies.
- `apps/web/package-lock.json` — dependency lock updates; pre-existing lockfile
  metadata changes were preserved.
- `apps/web/vitest.config.ts` — jsdom test configuration and `@` alias.
- `apps/web/test/setup.ts` — jest-dom setup and storage isolation.
- `apps/web/lib/auth.test.ts` — authentication regression tests.
- `docs/audits/cribby-phase-a1-results.md` — this report.

No files under `apps/mobile` or `services/api` were modified.

## Dependencies added

Development-only dependencies, without upgrading application dependencies:

- `vitest` 5.0.5
- `jsdom` 30.1.3
- `@testing-library/react` 16.3.3
- `@testing-library/jest-dom` 7.0.1

Commands:

```bash
npm test
npm run test:watch
```

## Tests added

Fourteen mocked web tests cover:

- Registration minimum/matching validation.
- Registration response and session storage.
- Login success, API rejection, and network failure.
- Restoration with a valid access token (reload scenario).
- Expired access token, refresh request, rotation storage, and retry.
- Concurrent unauthorized requests sharing one refresh.
- Invalid/revoked refresh clearing the session.
- Network interruption preserving a recoverable session.
- Repeated 401 after refresh invalidating the session without another refresh.
- Logout local clearing and server revocation attempt.
- Logout during an in-flight refresh, including rotated-token revocation.
- Authenticated password change followed by logout/session invalidation.

All HTTP behavior in the web suite is mocked. These tests prove client control
flow and storage behavior, not live browser-to-Spring/PostgreSQL integration.

## Verification results

| Area | Command | Result |
| --- | --- | --- |
| Web authentication tests | `npm test` | PASS — 1 file, 14 tests |
| Web lint | `npm run lint` | PASS |
| Web TypeScript | `npx tsc --noEmit` | PASS |
| Web production build | `npm run build` | PASS |
| Backend regression | `./gradlew clean test` | PASS — 160 tests, 0 failures/errors/skips |

The build retains the existing Vinext informational warning that `/` could not
be statically classified. Vitest/Vinext also print Node's existing
`module.register()` deprecation warning. Neither failed a gate.

Backend compilation retains pre-existing deprecation warnings for
`Specification.where(...)` and test `@MockBean`.

## Authentication flows verified by automation

| Flow | Verification level |
| --- | --- |
| Register/login response persisted to session storage | Mocked web test |
| API login failure and network error surfaced | Mocked web test |
| Valid access token restores current user | Mocked web test + backend tests |
| Expired access token refreshes, rotates, and retries | Mocked web test + backend refresh tests |
| Concurrent 401 requests use one refresh | Mocked web test |
| Invalid refresh clears local session | Mocked web test + backend invalid-token behavior |
| Second 401 terminates without a loop | Mocked web test |
| Network interruption preserves retryable session | Mocked web test |
| Logout clears locally and attempts revocation | Mocked web test + backend revocation tests |
| Logout during refresh prevents stale restoration | Mocked web test |
| Password update followed by local logout | Mocked web test + backend revocation service test |

## Environment and database status

- Environment-variable inspection used names only; no secret values were
  printed.
- Development configuration points to PostgreSQL
  `localhost:5432/roommate_marketplace` and defaults Hibernate to
  `ddl-auto=update`.
- `pg_isready -h localhost -p 5432` returned no response.
- No disposable PostgreSQL database was available.
- The API was deliberately not started against the development configuration.
- Backend tests used the isolated in-memory H2 test profile with
  `ddl-auto=create-drop`.
- No database create, drop, reset, truncate, bootstrap, or migration command
  was run.

## Browser verification status

Browser E2E was not run. The available computer-use browser provider was
unavailable during the preceding audit, and there was no safe live
API/PostgreSQL test environment. No browser-level claim is made for visual
rendering, focus, reload, or real API behavior.

## Remaining limitations

- Tokens remain in `sessionStorage` per Phase A1 scope and are readable by
  same-origin JavaScript. A secure-cookie/BFF design remains the preferred
  production direction.
- Best-effort logout cannot guarantee server revocation during every network
  partition; local logout remains authoritative for the browser.
- Access JWTs remain valid server-side until their default 15-minute expiry.
- The new web tests use mocked fetch responses, not a generated/shared API
  contract.
- There is no disposable PostgreSQL/browser E2E harness yet.
- A recoverable restoration error intentionally holds the user at a retry
  screen so it does not misrepresent an outage as a signed-out state.
- Test dependencies were added, but broader component/E2E coverage remains for
  Phase C.

## Remaining Phase A tasks

Phase A1 stops here. The following audited work remains and requires separate
approval:

1. Prevent false-success profile editing and property/listing actions.
2. Remove, disable, or clearly label manager workspace role switching until it
   has a backend authorization model.
3. Make currently visible nonfunctional listing filters honest or functional.
4. Add tests while those existing behaviors are stabilized.

Listings, favorites, messaging, profiles, and new product domains were not
implemented in this phase.
