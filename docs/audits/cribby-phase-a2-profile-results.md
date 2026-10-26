# Cribby Phase A2.1 Persistent Profile Integration Results

Completed: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: web current-profile loading, editing, persistence, and regression tests

## Outcome

**PASS at the automated-test level.**

The fake-success profile editor has been replaced with a real workflow backed
by `GET /api/users/me` and `PUT /api/users/me/profile`. Opening Profile shows
the current account snapshot and revalidates it with the API. The controlled
form edits only the approved fields, keeps values after failures, prevents
duplicate submission, and displays success only after the backend returns the
authoritative updated user.

The returned user replaces both visible application state and the user
snapshot in the existing tab-scoped session. Phase A1 bearer attachment,
single-flight refresh, token rotation, retry-once behavior, logout race
protection, network errors, and `sessionStorage` architecture remain intact.

No backend, database, mobile, listing, dependency, commit, or push change was
made. Live PostgreSQL and full-browser verification were not performed and are
not claimed.

## Implementation summary

### Shared authenticated transport

`apps/web/lib/auth.ts` now exports the existing `authenticatedRequest` rather
than duplicating it for profile calls. It also checks the session epoch after
response-body parsing, closing a narrow race in which logout could occur after
the first epoch check but before JSON parsing completed.

`synchronizeSessionUser` replaces only the user snapshot of an existing
session. It returns false rather than recreating a missing session, so a late
profile response cannot restore a logged-out browser session.

### Typed profile API

`apps/web/lib/profile.ts` implements:

- `getMyProfile()` -> `GET /api/users/me`
- `updateMyProfile(payload)` -> `PUT /api/users/me/profile`

The update payload contains only `firstName`, `lastName`, `phoneNumber`,
`universityName`, `bio`, and `gender`. It never sends a user ID, `userType`,
role, verification state, preferences, or token data. Both operations treat
the server response as authoritative and safely synchronize the session user.

### Profile loading and display

Opening Profile immediately displays the known account identity, revalidates
against the backend, and renders a scoped loading state. A network/API failure
keeps the user authenticated, leaves `?view=profile` unchanged, and provides a
retry action.

A monotonically increasing request identifier prevents an obsolete component
request from updating visible state after a newer request or unmount. Editing
is disabled while initial revalidation is pending or failed, so an older GET
cannot race a newer PUT.

The profile now renders university, phone, gender, bio, self-described account
type, and actual backend verification badges. The former “Authenticated
account” badge and local workspace-derived role label were removed because
they could imply identity or manager authorization. The inert verification
button and local-only notification switches are no longer exposed in Profile.

### Controlled profile form

The form is controlled and prepopulated from backend data. Client validation
matches the existing backend constraints:

- first and last name: required, 2–100 characters;
- phone: optional, backend-compatible 7–30 character pattern;
- university: optional, maximum 160;
- bio: optional, maximum 1000;
- gender: optional, maximum 40.

While saving, the submit button is disabled and labelled “Saving…”. Client
field errors and server/network errors preserve entered values and keep the
editor open. Only a successful response closes the editor, updates the page
and header, synchronizes the session snapshot, and shows “Profile updated.”

## API contracts reused

No backend contract change was necessary.

| Operation | Contract | Authentication | Response usage |
| --- | --- | --- | --- |
| Load profile | `GET /api/users/me` | Existing bearer JWT/refresh transport | Replaces current visible/session user |
| Save profile | `PUT /api/users/me/profile` | Existing bearer JWT/refresh transport | Returned `CurrentUserResponse` is authoritative |

The TypeScript `CribbyUser` now includes the backend's
`verificationBadges` field. Access and refresh tokens remain solely in the
existing `AuthResponse` stored in `sessionStorage`.

## Files changed

- `apps/web/lib/auth.ts`
- `apps/web/lib/auth.test.ts`
- `apps/web/lib/profile.ts`
- `apps/web/lib/profile.test.ts`
- `apps/web/app/page.tsx`
- `apps/web/app/page.test.tsx`
- `docs/audits/cribby-phase-a2-profile-results.md`

No file under `services/api` or `apps/mobile` was modified.

## Regression coverage

New and updated web tests cover:

- profile hydration and session-snapshot synchronization;
- exact PUT path, method, supported payload, and bearer header;
- authoritative server response rather than optimistic draft data;
- client validation and backend validation-error display;
- value preservation and editor retention after failure;
- access-token expiry, refresh rotation, and request retry;
- recoverable load failure and retry without URL reset;
- duplicate-submit prevention;
- no persistence-success path on rejected updates;
- response completion after logout not restoring session state;
- profile rendering from reload-style authenticated restoration;
- truthful verification presentation;
- existing Phase A1 authentication and URL-navigation suites.

## Verification results

| Check | Result |
| --- | --- |
| Web tests: `npm test` | PASS — 4 files, 39 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Backend: `./gradlew clean test` | PASS — 166 tests, 0 failures/errors/skips |
| Repository: `git diff --check` | PASS |

The existing Node `module.register()` deprecation warning, Vinext static route
classification notice, Spring `Specification.where(...)` warning, and Spring
test `@MockBean` warnings remain non-failing and unrelated.

Backend tests used the isolated H2 test profile. No PostgreSQL database was
accessed or modified.

## Known limitations

- Authentication remains intentionally tab-scoped through `sessionStorage`.
- The current backend validation does not support clearing an existing phone
  number with an empty string: bean validation rejects blank before the service
  can convert it to null. The form therefore omits an empty phone field and
  explicitly tells the user that phone clearing is unsupported.
- Empty university, bio, and gender values follow the existing backend's
  trim-to-null behavior. First and last names remain required.
- Profile-photo URL editing/upload, `userType` editing, roommate/lifestyle
  preferences, notification settings, and verification controls are outside
  this phase.
- Server 400 validation text is shown as a useful general form error; a
  structured per-field backend error contract does not exist.
- The Profile implementation remains inside the monolithic page component;
  broader component extraction was deliberately avoided.
- Automated full-browser E2E infrastructure is still not configured.

## Security considerations

- No client-supplied user ID is sent; the backend resolves the account from
  authenticated identity.
- Profile calls reuse Phase A1 refresh and logout concurrency protections.
- Session synchronization cannot recreate a session removed by logout.
- A post-logout response is rejected after body parsing by the session epoch
  check and is covered by an automated regression test.
- `userType` is labelled self-described and is not used as an authorization
  role. Only actual backend verification badges are rendered.
- No token, password, profile payload, or credential is logged.
- No token was moved to persistent shared browser storage.

## Manual browser acceptance checklist

Use the normal web application and Spring API with an explicitly approved,
isolated PostgreSQL database. Verify `current_database()` before creating test
data; never run destructive tests against `roommate_marketplace`.

1. Register or log in, navigate to `/?view=profile`, and confirm backend values
   appear after the brief refresh state.
2. Edit every supported field and save. Confirm the editor closes only after
   the API succeeds and the header/profile show returned values.
3. Refresh on `?view=profile`; confirm the same values and view return.
4. Log out, log back in, reopen Profile, and confirm persistence.
5. Try a one-character first/last name and invalid phone; confirm field errors,
   retained values, and no request/success message.
6. Trigger a backend 400; confirm the editor remains open with entered values
   and the server message.
7. Stop the API before opening Profile; confirm a retryable profile error and
   unchanged URL. Restart and retry.
8. Submit once during a slow response; confirm the button is disabled and only
   one update occurs.
9. Log out while a profile response is pending; confirm the response does not
   restore authenticated UI or session storage.
10. Confirm no manager/verified identity claim is derived from the workspace
    switch or self-described account type.

## Remaining A2.2 dependencies

Before persistent listing integration:

1. Define an owner-safe listing response/detail that can return exact address
   without exposing it publicly.
2. Define delete behavior for listings referenced by favorites,
   conversations, or reports.
3. Decide whether creation publishes immediately or requires a real draft
   status.
4. Keep listing ownership independent of the local manager presentation.
5. Decide whether external image URL metadata is sufficient; binary upload is
   not implemented by the current API.

Phase A2.1 is ready for manual isolated-PostgreSQL/browser acceptance. It
should be reviewed before any A2.2 implementation or commit.
